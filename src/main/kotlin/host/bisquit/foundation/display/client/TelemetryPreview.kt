package host.bisquit.foundation.display.client

import com.mojang.authlib.GameProfile
import com.mojang.math.Axis
import host.bisquit.foundation.display.DisplayBlockEntity
import host.bisquit.foundation.display.TelemetryPortrait
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.player.RemotePlayer
import net.minecraft.client.renderer.LightTexture
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.Mob
import net.neoforged.neoforge.client.event.RenderNameTagEvent
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.common.util.TriState
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

internal object TelemetryPreview {
    private data class Cached(val source: TelemetryPortrait, val entity: Entity)
    private val entities = mutableMapOf<DisplayBlockEntity, Cached>()
    private var drawing = false

    fun register() {
        NeoForge.EVENT_BUS.addListener { event: RenderNameTagEvent -> if (drawing) event.setCanRender(TriState.FALSE) }
    }

    fun release(screen: DisplayBlockEntity) { entities.remove(screen) }

    fun removeUnloaded(world: ClientLevel?) {
        entities.keys.removeAll { it.level !== world || it.isRemoved || !it.isCorner || it.channel != 4 }
    }

    fun draw(canvas: ScreenCanvas, screen: DisplayBlockEntity, partialTick: Float): Boolean {
        val source = screen.portrait ?: run { release(screen); return false }
        val client = Minecraft.getInstance()
        val world = client.level ?: return false
        val cached = entities[screen]
        val entity = if (cached != null && cached.source.type == source.type && cached.source.id == source.id
            && cached.source.baby == source.baby) cached.entity
        else {
            val type = BuiltInRegistries.ENTITY_TYPE.getValue(source.type)
            val created = if (type === EntityType.PLAYER) RemotePlayer(world, GameProfile(source.id, screen.telemetry.name)) else type.create(world)
                ?: return false
            if (created is Mob) created.setBaby(source.baby)
            entities[screen] = Cached(source, created)
            created
        }
        entity.xRot = source.pitch
        entity.xRotO = source.pitch
        if (entity is LivingEntity) entity.hurtTime = screen.telemetry.hurtTime.coerceAtLeast(0)
        val scaleText = min((canvas.width - ScreenCanvas.BORDER * 2 - 0.05f * min(canvas.width, canvas.height)) / 155,
            (canvas.height - ScreenCanvas.BORDER * 2 - 0.05f * min(canvas.width, canvas.height)) / 60)
        val scale = 38f * scaleText / max(entity.bbHeight, entity.bbWidth).pow(0.65f)
        canvas.pose.pushPose()
        canvas.pose.translate(canvas.width / 4, canvas.height / 2 + entity.bbHeight * scale / 2, 0.0005f)
        canvas.pose.scale(scale, -scale, 0.0015f)
        canvas.pose.mulPose(Axis.YP.rotationDegrees(180f))
        drawing = true
        try {
            client.entityRenderDispatcher.getRenderer(entity).render(entity, 0f, partialTick, canvas.pose, canvas.buffers, LightTexture.FULL_BRIGHT)
        } finally {
            drawing = false
            canvas.pose.popPose()
        }
        return true
    }
}
