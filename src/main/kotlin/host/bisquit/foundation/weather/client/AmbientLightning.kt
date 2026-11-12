package host.bisquit.foundation.weather.client

import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.weather.weatherProfile
import net.minecraft.client.Minecraft
import net.minecraft.core.BlockPos
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.LightningBolt
import net.neoforged.neoforge.client.event.ClientTickEvent
import net.neoforged.neoforge.client.event.RenderLevelStageEvent
import net.neoforged.neoforge.common.NeoForge
import kotlin.math.cos
import kotlin.math.sin

/**
 * Venus' background storm: now and then a bolt that only this client sees strikes 180 blocks away at y 70, with distant
 * thunder, and lasts a second. Rain makes them rarer.
 */
internal object AmbientLightning {
    private val bolts = mutableMapOf<BlockPos, Int>()

    fun register() {
        NeoForge.EVENT_BUS.addListener(::tick)
        NeoForge.EVENT_BUS.addListener(::render)
    }

    private fun tick(event: ClientTickEvent.Post) {
        val minecraft = Minecraft.getInstance()
        val level = minecraft.level
        val player = minecraft.player
        if (level == null || player == null || minecraft.isPaused || weatherProfile(level)?.ambientLightning != true ||
            AdminConfig.disableAmbientLightning.get()) return bolts.clear()
        bolts.entries.removeIf { it.setValue(it.value - 1) <= 1 }
        if (player.random.nextInt(300 + (800f * level.getRainLevel(1f)).toInt()) == 0) strike(player.random.nextDouble() * Math.PI * 2)
    }

    /** A bolt in the direction [angle] (radians from +x toward +z) from the player. */
    fun strike(angle: Double) {
        val minecraft = Minecraft.getInstance()
        val player = minecraft.player ?: return
        val x = player.x + 180 * cos(angle)
        val z = player.z + 180 * sin(angle)
        player.level().playLocalSound(x, 70.0, z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.WEATHER,
            500f + player.random.nextFloat() * 500f, 1f + player.random.nextFloat() * .2f, false)
        bolts[BlockPos.containing(x, 70.0, z)] = 20
    }

    private fun render(event: RenderLevelStageEvent) {
        if (AdminConfig.disableAmbientLightning.get()) return
        if (event.stage != RenderLevelStageEvent.Stage.AFTER_WEATHER || bolts.isEmpty()) return
        val minecraft = Minecraft.getInstance()
        val bolt = LightningBolt(EntityType.LIGHTNING_BOLT, minecraft.level ?: return)
        val renderer = minecraft.entityRenderDispatcher.getRenderer(bolt)
        val buffers = minecraft.renderBuffers().bufferSource()
        val camera = event.camera.position
        val pose = event.poseStack
        for ((pos, age) in bolts) {
            bolt.seed = (age / 10 + pos.x + pos.z).toLong()
            pose.pushPose()
            pose.translate(pos.x + .5 - camera.x, pos.y - camera.y, pos.z + .5 - camera.z)
            renderer.render(bolt, 0f, event.partialTick.getGameTimeDeltaPartialTick(false), pose, buffers, 0xF000F0)
            pose.popPose()
        }
        buffers.endLastBatch()
    }
}
