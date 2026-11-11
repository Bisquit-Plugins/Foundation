package host.bisquit.space.player.client.render

import com.mojang.blaze3d.vertex.DefaultVertexFormat
import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.VertexFormat
import host.bisquit.space.player.GearSlot
import host.bisquit.space.player.client.gearOf
import host.bisquit.space.space.celestialBody
import net.minecraft.client.model.HumanoidModel
import net.minecraft.client.model.PlayerModel
import net.minecraft.client.model.geom.EntityModelSet
import net.minecraft.client.player.AbstractClientPlayer
import net.minecraft.client.renderer.LightTexture
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.RenderStateShard
import net.minecraft.client.renderer.RenderType
import net.minecraft.client.renderer.entity.layers.RenderLayer
import net.minecraft.client.renderer.entity.player.PlayerRenderer
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.resources.ResourceLocation
import net.minecraft.util.FastColor
import net.minecraft.world.entity.player.Player
import kotlin.math.cos
import kotlin.math.sin

fun isParachuteDeployed(player: Player) = parachuteColor(gearOf(player)[GearSlot.PARACHUTE]) != null &&
    !player.onGround() && player.deltaMovement.y < 0 && !player.abilities.flying &&
    !player.isFallFlying && !player.isPassenger

internal abstract class GearLayer(renderer: PlayerRenderer) : RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>>(renderer) {
    final override fun render(
        pose: PoseStack, buffers: MultiBufferSource, light: Int, player: AbstractClientPlayer,
        limbSwing: Float, limbAmount: Float, partialTick: Float, age: Float, headYaw: Float, headPitch: Float,
    ) {
        if (!player.isInvisible && !player.isSpectator) draw(pose, buffers, light, player, partialTick)
    }

    protected abstract fun draw(pose: PoseStack, buffers: MultiBufferSource, light: Int, player: AbstractClientPlayer, partialTick: Float)
}

internal class LayerOxygenMask(renderer: PlayerRenderer, models: EntityModelSet) : GearLayer(renderer) {
    private val mask = models.bakeLayer(GearModels.MASK).getChild("mask")

    override fun draw(pose: PoseStack, buffers: MultiBufferSource, light: Int, player: AbstractClientPlayer, partialTick: Float) {
        val texture = gearTexture(GearSlot.MASK, gearOf(player)[GearSlot.MASK]) ?: return
        pose.pushPose()
        parentModel.head.translateAndRotate(pose)
        pose.scale(0.525f, 0.525f, 0.525f)
        mask.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(texture)), light, OverlayTexture.NO_OVERLAY)
        pose.popPose()
    }
}

internal class LayerOxygenGear(renderer: PlayerRenderer, models: EntityModelSet) : GearLayer(renderer) {
    private val tubes = models.bakeLayer(GearModels.TUBES)

    override fun draw(pose: PoseStack, buffers: MultiBufferSource, light: Int, player: AbstractClientPlayer, partialTick: Float) {
        val texture = gearTexture(GearSlot.GEAR, gearOf(player)[GearSlot.GEAR]) ?: return
        if (parentModel.crouching) return
        val buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(texture))
        for (side in 0..1) for (i in 0..6) {
            val tube = tubes.getChild("tube_${side}_$i")
            tube.copyFrom(parentModel.body)
            val bend = (i * 2 - 1).toFloat()
            pose.pushPose()
            pose.translate(0.175 * (side * 2 - 1), 0.2 - 0.0325 * bend, 0.2 - 0.0325 * bend * bend * 0.05)
            tube.render(pose, buffer, light, OverlayTexture.NO_OVERLAY)
            pose.popPose()
        }
    }
}

internal class LayerOxygenTanks(renderer: PlayerRenderer, models: EntityModelSet) : TankLayer(renderer, models, false)
internal class LayerGalaxyOxygenTank(renderer: PlayerRenderer, models: EntityModelSet) : TankLayer(renderer, models, true)

internal abstract class TankLayer(renderer: PlayerRenderer, models: EntityModelSet, private val galaxy: Boolean) : GearLayer(renderer) {
    private val tanks = models.bakeLayer(if (galaxy) GearModels.GALAXY_TANKS else GearModels.TANKS)

    override fun draw(pose: PoseStack, buffers: MultiBufferSource, light: Int, player: AbstractClientPlayer, partialTick: Float) {
        val gear = gearOf(player)
        for ((side, slot) in listOf(GearSlot.LEFT_TANK, GearSlot.RIGHT_TANK).withIndex()) {
            val appearance = tankAppearance(gear[slot]) ?: continue
            if (appearance.galaxySpace != galaxy) continue
            val tank = tanks.getChild("tank_${side}_${appearance.textureU}")
            tank.copyFrom(parentModel.body)
            tank.y = if (parentModel.crouching) 2f else 0.5f
            tank.z = if (parentModel.crouching) 1.6f else 0.5f
            pose.pushPose()
            pose.translate(if (side == 0) 0.175 else -0.175, if (galaxy) 0.19 else 0.2, 0.2)
            if (galaxy) {
                pose.scale(1.01f, 1.03f, 1.01f)
                if (parentModel.crouching) {
                    pose.mulPose(org.joml.Quaternionf().rotationX(radians(29f)))
                    pose.translate(0.0, 0.031, -0.076)
                }
            }
            tank.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(appearance.texture)), light, OverlayTexture.NO_OVERLAY)
            pose.popPose()
        }
    }
}

internal class LayerOxygenParachute(renderer: PlayerRenderer, models: EntityModelSet) : GearLayer(renderer) {
    private val parachute = models.bakeLayer(GearModels.PARACHUTE)

    override fun draw(pose: PoseStack, buffers: MultiBufferSource, light: Int, player: AbstractClientPlayer, partialTick: Float) {
        if (!isParachuteDeployed(player)) return
        val texture = parachuteTexture(gearOf(player)[GearSlot.PARACHUTE]) ?: return
        parachute.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(texture)), light, OverlayTexture.NO_OVERLAY)
    }
}

internal class LayerFrequencyModule(renderer: PlayerRenderer) : GearLayer(renderer) {
    override fun draw(pose: PoseStack, buffers: MultiBufferSource, light: Int, player: AbstractClientPlayer, partialTick: Float) {
        val gear = gearOf(player)
        if (gearTexture(GearSlot.FREQUENCY_MODULE, gear[GearSlot.FREQUENCY_MODULE]) == null) return
        val mask = gearTexture(GearSlot.MASK, gear[GearSlot.MASK]) != null
        pose.pushPose()
        pose.mulPose(org.joml.Quaternionf().rotationX(Math.PI.toFloat()))
        pose.mulPose(org.joml.Quaternionf().rotationY(-parentModel.head.yRot))
        pose.mulPose(org.joml.Quaternionf().rotationX(parentModel.head.xRot))
        pose.scale(0.3f, 0.3f, 0.3f)
        pose.translate(if (mask) -1.1 else -0.9,
            if (parentModel.crouching) { if (mask) 0.35 else 0.1 } else { if (mask) 1.2 else 0.9 }, 0.0)
        GearObjModels.draw("frequency_module", "Main", pose, buffers, light)
        pose.translate(0.0, 1.3, 0.0)
        pose.mulPose(org.joml.Quaternionf().rotationX(radians((sin(player.tickCount * 0.05) * 50).toFloat())))
        pose.mulPose(org.joml.Quaternionf().rotationY(radians((cos(player.tickCount * 0.1) * 50).toFloat())))
        GearObjModels.draw("frequency_module", "Radar", pose, buffers, light)
        pose.popPose()
    }
}

internal class LayerThermalPadding(renderer: PlayerRenderer, models: EntityModelSet, private val galaxy: Boolean) : GearLayer(renderer) {
    private val padding = HumanoidModel<AbstractClientPlayer>(models.bakeLayer(GearModels.PADDING))
    private val helmet = HumanoidModel<AbstractClientPlayer>(models.bakeLayer(GearModels.PADDING_HEAD))

    override fun draw(pose: PoseStack, buffers: MultiBufferSource, light: Int, player: AbstractClientPlayer, partialTick: Float) {
        val gear = gearOf(player)
        for (slot in thermalSlots) {
            val texture = thermalTexture(gear[slot]) ?: continue
            if (texture.path.startsWith("textures/model/armor/") != galaxy) continue
            val model = if (slot == GearSlot.THERMAL_HELMET) helmet else padding
            parentModel.copyPropertiesTo(model)
            model.setAllVisible(false)
            when (slot) {
                GearSlot.THERMAL_HELMET -> { model.head.visible = true; model.hat.visible = true }
                GearSlot.THERMAL_CHESTPLATE -> { model.body.visible = true; model.leftArm.visible = true; model.rightArm.visible = true }
                else -> { model.leftLeg.visible = true; model.rightLeg.visible = true }
            }
            model.renderToBuffer(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(texture)), light, OverlayTexture.NO_OVERLAY)
            val pulse = sin(player.tickCount / 10f) * 0.5f + 0.5f
            val temperature = player.level().celestialBody?.value()?.environment?.temperature ?: 0f
            val color = when {
                temperature > 0 -> FastColor.ARGB32.colorFromFloat(0.4f * pulse, 0.2f * pulse, 0.2f * pulse, pulse)
                temperature < 0 -> FastColor.ARGB32.colorFromFloat(0.4f * pulse, pulse, 0.2f * pulse, 0.2f * pulse)
                else -> FastColor.ARGB32.colorFromFloat(0.4f * pulse, 0.2f * pulse, pulse, 0.2f * pulse)
            }
            model.renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucentEmissive(thermalGlowTexture)),
                LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, color)
        }
    }
}

internal val thermalSlots = listOf(GearSlot.THERMAL_HELMET, GearSlot.THERMAL_CHESTPLATE, GearSlot.THERMAL_LEGGINGS, GearSlot.THERMAL_BOOTS)

internal class LayerShield(renderer: PlayerRenderer, models: EntityModelSet) : GearLayer(renderer) {
    private val shield = HumanoidModel<AbstractClientPlayer>(models.bakeLayer(GearModels.SHIELD))

    override fun draw(pose: PoseStack, buffers: MultiBufferSource, light: Int, player: AbstractClientPlayer, partialTick: Float) {
        val texture = gearTexture(GearSlot.SHIELD_CONTROLLER, gearOf(player)[GearSlot.SHIELD_CONTROLLER]) ?: return
        parentModel.copyPropertiesTo(shield)
        shield.setAllVisible(true)
        val time = player.tickCount + partialTick
        val pulse = (1f - sin(time / 10f)) * 0.1f
        val type: RenderType = RenderType.create("bisquitspace_shield", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536, false, false,
            RenderType.CompositeState.builder()
                .setShaderState(RenderStateShard.RENDERTYPE_EYES_SHADER)
                .setTextureState(RenderStateShard.TextureStateShard(texture, false, false))
                .setTransparencyState(RenderStateShard.ADDITIVE_TRANSPARENCY)
                .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                .setTexturingState(RenderStateShard.OffsetTexturingStateShard(0f, sin(time / 20f) * 0.05f))
                .createCompositeState(false))
        shield.renderToBuffer(pose, buffers.getBuffer(type), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
            FastColor.ARGB32.colorFromFloat(0.2f, 0.9f * pulse, 0.2f * pulse, 0.9f * pulse))
    }
}
