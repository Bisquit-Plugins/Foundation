package host.bisquit.foundation.display.client

import com.mojang.authlib.GameProfile
import com.mojang.math.Axis
import host.bisquit.foundation.display.DisplayBlockEntity
import host.bisquit.foundation.display.TelemetryPortrait
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.player.RemotePlayer
import net.minecraft.client.renderer.entity.state.EntityRenderState
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.util.LightCoordsUtil
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EntitySpawnReason
import net.minecraft.world.entity.EntityTypes
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.Mob
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** The linked entity of a telemetry screen, kept as a detached client copy per screen and drawn without name tag or shadow. */
internal object TelemetryPreview {
    private data class Cached(val source: TelemetryPortrait, val entity: Entity)
    private val entities = mutableMapOf<DisplayBlockEntity, Cached>()

    fun release(screen: DisplayBlockEntity) { entities.remove(screen) }

    fun removeUnloaded(world: ClientLevel?) {
        entities.keys.removeAll { it.level !== world || it.isRemoved || !it.isCorner || it.channel != 4 }
    }

    fun extract(screen: DisplayBlockEntity, partialTick: Float): EntityRenderState? {
        val source = screen.portrait ?: run { release(screen); return null }
        val client = Minecraft.getInstance()
        val world = client.level ?: return null
        val cached = entities[screen]
        val entity = if (cached != null && cached.source.type == source.type && cached.source.id == source.id
            && cached.source.baby == source.baby) cached.entity
        else {
            val type = BuiltInRegistries.ENTITY_TYPE.getValue(source.type)
            val created = if (type === EntityTypes.PLAYER) RemotePlayer(world, GameProfile(source.id, screen.telemetry.name))
                else type.create(world, EntitySpawnReason.LOAD) ?: return null
            if (created is Mob) created.setBaby(source.baby)
            entities[screen] = Cached(source, created)
            created
        }
        entity.xRot = source.pitch
        entity.xRotO = source.pitch
        if (entity is LivingEntity) entity.hurtTime = screen.telemetry.hurtTime.coerceAtLeast(0)
        return client.entityRenderDispatcher.extractEntity(entity, partialTick).apply {
            lightCoords = LightCoordsUtil.FULL_BRIGHT
            nameTag = null
            scoreText = null
            displayFireAnimation = false
            shadowPieces.clear()
        }
    }

    fun submit(canvas: ScreenCanvas, state: EntityRenderState) {
        val scaleText = min((canvas.width - ScreenCanvas.BORDER * 2 - 0.05f * min(canvas.width, canvas.height)) / 155,
            (canvas.height - ScreenCanvas.BORDER * 2 - 0.05f * min(canvas.width, canvas.height)) / 60)
        val scale = 38f * scaleText / max(state.boundingBoxHeight, state.boundingBoxWidth).pow(0.65f)
        canvas.pose.pushPose()
        canvas.pose.translate(canvas.width / 4, canvas.height / 2 + state.boundingBoxHeight * scale / 2, 0.0005f)
        canvas.pose.scale(scale, -scale, 0.0015f)
        canvas.pose.rotateDegrees(Axis.YP, 180f)
        canvas.entity(state)
        canvas.pose.popPose()
    }
}
