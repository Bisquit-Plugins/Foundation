package host.bisquit.foundation.display.client

import com.mojang.blaze3d.platform.NativeImage
import com.mojang.blaze3d.systems.RenderSystem
import host.bisquit.foundation.core.client.ClientRegistration
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.display.DisplayBlockEntity
import host.bisquit.foundation.display.DisplayFeature
import host.bisquit.foundation.display.DisplayMap
import host.bisquit.foundation.display.DisplayMapPayload
import host.bisquit.foundation.display.RequestDisplayMap
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.texture.ExternalTextureProvider
import net.minecraft.client.renderer.texture.TextureResources
import net.minecraft.resources.Identifier
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.ClientTickEvent
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.client.network.ClientPacketDistributor

internal object DisplayClient {
    /** A map's pixels on the CPU and the GPU texture they are copied to whenever a region arrives. */
    private class MapImage(val pixels: NativeImage, val texture: TextureResources) {
        fun close() {
            pixels.close()
            texture.close()
        }
    }

    private class CachedMap(val width: Int, val height: Int, var texture: Identifier? = null, var image: MapImage? = null,
        var requested: Long? = null)
    private val maps = mutableMapOf<DisplayBlockEntity, CachedMap>()
    /** Released locations are reused so the memoized render types stay bounded by the number of maps shown at once. */
    private val free = ArrayDeque<Identifier>()
    private var created = 0

    fun register(bus: IEventBus) {
        ClientRegistration.renderers(bus) { event ->
            event.registerBlockEntityRenderer(DisplayFeature.SCREEN.get()) { DisplayRenderer() }
        }
        NeoForge.EVENT_BUS.addListener { _: ClientTickEvent.Post ->
            val world = Minecraft.getInstance().level
            maps.keys.toList().filter { it.level !== world || it.isRemoved || !it.isCorner || maps[it]?.width != it.width
                || maps[it]?.height != it.height }.forEach(::release)
            TelemetryPreview.removeUnloaded(world)
        }
    }

    fun map(screen: DisplayBlockEntity): Identifier? {
        val cached = maps.getOrPut(screen) { CachedMap(screen.width, screen.height) }
        val now = screen.level?.gameTime ?: return null
        if (cached.texture == null && (cached.requested == null || now - (cached.requested ?: now) >= DisplayBlockEntity.MAP_INTERVAL)) {
            cached.requested = now
            ClientPacketDistributor.sendToServer(RequestDisplayMap(screen.blockPos))
        }
        return cached.texture
    }

    fun receive(payload: DisplayMapPayload) {
        val client = Minecraft.getInstance()
        val world = client.level ?: return
        if (world.dimension().identifier() != payload.dimension || !payload.valid) return
        val screen = world.getBlockEntity(payload.pos) as? DisplayBlockEntity ?: return
        if (!screen.isCorner || screen.channel != 1 || screen.width != payload.width || screen.height != payload.height) return
        val cached = maps[screen]?.takeIf { it.width == screen.width && it.height == screen.height }
        val existing = cached?.image
        val full = payload.region == DisplayMap.FULL
        if (existing == null && !full) return
        val image = existing ?: NativeImage(DisplayMap.SIZE, DisplayMap.SIZE, false).let { MapImage(it, TextureResources.from2dImage({ "foundation_display" }, it)) }
        DisplayMap.decode(payload.rgb, payload.region) { x, y, color -> image.pixels.setPixel(x, y, color) }
        image.pixels.writeToGpuTexture(RenderSystem.getDevice().createCommandEncoder(), image.texture.texture())
        if (existing == null) {
            release(screen)
            val location = free.removeLastOrNull() ?: Foundation.id("dynamic/display_${created++}")
            client.textureManager.registerProvider(location, ExternalTextureProvider(image.texture))
            maps[screen] = CachedMap(screen.width, screen.height, location, image)
        }
    }

    fun release(screen: DisplayBlockEntity) {
        val cached = maps.remove(screen)
        cached?.texture?.let {
            Minecraft.getInstance().textureManager.release(it)
            free += it
        }
        cached?.image?.close()
        TelemetryPreview.release(screen)
    }
}
