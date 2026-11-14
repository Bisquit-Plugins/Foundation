package host.bisquit.foundation.display.client

import host.bisquit.foundation.display.DisplayBlockEntity
import host.bisquit.foundation.display.DisplayFeature
import host.bisquit.foundation.display.DisplayMap
import host.bisquit.foundation.display.DisplayMapPayload
import host.bisquit.foundation.display.RequestDisplayMap
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.texture.DynamicTexture
import net.minecraft.resources.ResourceLocation
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.ClientTickEvent
import net.neoforged.neoforge.client.event.EntityRenderersEvent
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.network.PacketDistributor

internal object DisplayClient {
    private class CachedMap(val width: Int, val height: Int, var texture: ResourceLocation? = null, var image: DynamicTexture? = null,
        var requested: Long? = null)
    private val maps = mutableMapOf<DisplayBlockEntity, CachedMap>()

    fun register(bus: IEventBus) {
        bus.addListener { event: EntityRenderersEvent.RegisterRenderers ->
            event.registerBlockEntityRenderer(DisplayFeature.SCREEN.get()) { DisplayRenderer() }
        }
        NeoForge.EVENT_BUS.addListener { _: ClientTickEvent.Post ->
            val world = Minecraft.getInstance().level
            maps.keys.toList().filter { it.level !== world || it.isRemoved || !it.isCorner || maps[it]?.width != it.width
                || maps[it]?.height != it.height }.forEach(::release)
            TelemetryPreview.removeUnloaded(world)
        }
        TelemetryPreview.register()
    }

    fun map(screen: DisplayBlockEntity): ResourceLocation? {
        val cached = maps.getOrPut(screen) { CachedMap(screen.width, screen.height) }
        val now = screen.level?.gameTime ?: return null
        if (cached.texture == null && (cached.requested == null || now - (cached.requested ?: now) >= DisplayBlockEntity.MAP_INTERVAL)) {
            cached.requested = now
            PacketDistributor.sendToServer(RequestDisplayMap(screen.blockPos))
        }
        return cached.texture
    }

    fun receive(payload: DisplayMapPayload) {
        val client = Minecraft.getInstance()
        val world = client.level ?: return
        if (world.dimension().location() != payload.dimension || !payload.valid) return
        val screen = world.getBlockEntity(payload.pos) as? DisplayBlockEntity ?: return
        if (!screen.isCorner || screen.channel != 1 || screen.width != payload.width || screen.height != payload.height) return
        val cached = maps[screen]?.takeIf { it.width == screen.width && it.height == screen.height }
        val existing = cached?.image
        val full = payload.region == DisplayMap.FULL
        if (existing == null && !full) return
        val texture = existing ?: DynamicTexture(DisplayMap.SIZE, DisplayMap.SIZE, false)
        val image = texture.pixels ?: return
        DisplayMap.decode(payload.rgb, payload.region) { x, y, color ->
            image.setPixelRGBA(x, y, (color and -0x1000000) or ((color and 255) shl 16) or (color and 0xFF00) or (color shr 16 and 255))
        }
        if (existing == null) {
            texture.upload()
            release(screen)
            maps[screen] = CachedMap(screen.width, screen.height, client.textureManager.register("foundation_display", texture), texture)
        } else {
            texture.bind()
            val region = payload.region
            image.upload(0, region.x, region.y, region.x, region.y, region.width, region.height, false, false)
        }
    }

    fun release(screen: DisplayBlockEntity) {
        maps.remove(screen)?.texture?.let { Minecraft.getInstance().textureManager.release(it) }
        TelemetryPreview.release(screen)
    }
}
