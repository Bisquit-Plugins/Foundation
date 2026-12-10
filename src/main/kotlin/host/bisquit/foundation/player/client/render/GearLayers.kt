package host.bisquit.foundation.player.client.render

import com.mojang.blaze3d.vertex.PoseStack
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.player.GearSlot
import host.bisquit.foundation.player.client.gearOf
import host.bisquit.foundation.space.celestialBody
import host.bisquit.foundation.world.travel.Parachutes
import net.minecraft.client.model.HumanoidModel
import net.minecraft.client.model.geom.EntityModelSet
import net.minecraft.client.model.geom.ModelPart
import net.minecraft.client.model.player.PlayerModel
import net.minecraft.client.player.AbstractClientPlayer
import net.minecraft.util.LightCoordsUtil
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.entity.RenderLayerParent
import net.minecraft.client.renderer.entity.layers.RenderLayer
import net.minecraft.client.renderer.entity.state.AvatarRenderState
import net.minecraft.client.renderer.rendertype.RenderTypes
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.resources.Identifier
import net.minecraft.util.ARGB
import net.minecraft.util.context.ContextKey
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import org.joml.Quaternionf
import kotlin.math.cos
import kotlin.math.sin

fun isParachuteDeployed(player: Player) = Parachutes.deployed(player)

/** What the gear layers draw for one player this frame, extracted onto its render state by [GearRenderers]. */
internal class GearState(val look: GearLook, val parachute: Boolean, val temperature: Float, val armor: Map<EquipmentSlot, ItemStack>) {
    companion object {
        val KEY = ContextKey<GearState>(Foundation.id("player_gear"))
        private val ARMOR_SLOTS = listOf(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)

        fun of(player: AbstractClientPlayer) = GearState(
            gearOf(player).look,
            isParachuteDeployed(player),
            player.level().celestialBody?.value()?.environment?.temperature ?: 0f,
            ARMOR_SLOTS.associateWith { player.getItemBySlot(it).copy() },
        )
    }
}

internal typealias PlayerLayerParent = RenderLayerParent<AvatarRenderState, PlayerModel>

/**
 * A layer drawn for visible players with gear state. Model parts are submitted now and drawn later, so their poses are
 * applied to the pose stack here rather than written into shared parts.
 */
internal abstract class GearLayer(renderer: PlayerLayerParent) : RenderLayer<AvatarRenderState, PlayerModel>(renderer) {
    final override fun submit(pose: PoseStack, collector: SubmitNodeCollector, lightCoords: Int, state: AvatarRenderState, yRot: Float, xRot: Float) {
        val gear = state.getRenderData(GearState.KEY) ?: return
        if (!state.isInvisible && !state.isSpectator) draw(pose, collector, lightCoords, state, gear)
    }

    protected abstract fun draw(pose: PoseStack, collector: SubmitNodeCollector, light: Int, state: AvatarRenderState, gear: GearState)

    protected fun SubmitNodeCollector.part(part: ModelPart, pose: PoseStack, texture: Identifier, light: Int) =
        submitModelPart(part, pose, RenderTypes.entityCutout(texture), light, OverlayTexture.NO_OVERLAY, null)
}

/** Applies [part]'s current transform, optionally at another position, to [pose]. */
internal fun PoseStack.place(part: ModelPart, x: Float = part.x, y: Float = part.y, z: Float = part.z) {
    translate(x / 16f, y / 16f, z / 16f)
    if (part.xRot != 0f || part.yRot != 0f || part.zRot != 0f) rotate(Quaternionf().rotationZYX(part.zRot, part.yRot, part.xRot))
}

internal class LayerOxygenMask(renderer: PlayerLayerParent, models: EntityModelSet) : GearLayer(renderer) {
    private val mask = models.bakeLayer(GearModels.MASK).getChild("mask")

    override fun draw(pose: PoseStack, collector: SubmitNodeCollector, light: Int, state: AvatarRenderState, gear: GearState) {
        val texture = gear.look.mask ?: return
        pose.pushPose()
        pose.place(parentModel.head)
        pose.scale(0.525f, 0.525f, 0.525f)
        collector.part(mask, pose, texture, light)
        pose.popPose()
    }
}

internal class LayerOxygenGear(renderer: PlayerLayerParent, models: EntityModelSet) : GearLayer(renderer) {
    private val tubes = models.bakeLayer(GearModels.TUBES)

    override fun draw(pose: PoseStack, collector: SubmitNodeCollector, light: Int, state: AvatarRenderState, gear: GearState) {
        val texture = gear.look.gear ?: return
        if (state.isCrouching) return
        for (side in 0..1) for (i in 0..6) {
            val bend = (i * 2 - 1).toFloat()
            pose.pushPose()
            pose.translate(0.175 * (side * 2 - 1), 0.2 - 0.0325 * bend, 0.2 - 0.0325 * bend * bend * 0.05)
            pose.place(parentModel.body)
            collector.part(tubes.getChild("tube_${side}_$i"), pose, texture, light)
            pose.popPose()
        }
    }
}

internal class LayerOxygenTanks(renderer: PlayerLayerParent, models: EntityModelSet) : TankLayer(renderer, models, false)
internal class LayerGalaxyOxygenTank(renderer: PlayerLayerParent, models: EntityModelSet) : TankLayer(renderer, models, true)

internal abstract class TankLayer(renderer: PlayerLayerParent, models: EntityModelSet, private val galaxy: Boolean) : GearLayer(renderer) {
    private val tanks = models.bakeLayer(if (galaxy) GearModels.GALAXY_TANKS else GearModels.TANKS)

    override fun draw(pose: PoseStack, collector: SubmitNodeCollector, light: Int, state: AvatarRenderState, gear: GearState) {
        gear.look.tanks.forEachIndexed { side, appearance ->
            if (appearance == null || appearance.galaxySpace != galaxy) return@forEachIndexed
            pose.pushPose()
            pose.translate(if (side == 0) 0.175 else -0.175, if (galaxy) 0.19 else 0.2, 0.2)
            if (galaxy) {
                pose.scale(1.01f, 1.03f, 1.01f)
                if (state.isCrouching) {
                    pose.rotate(Quaternionf().rotationX(radians(29f)))
                    pose.translate(0.0, 0.031, -0.076)
                }
            }
            val body = parentModel.body
            pose.place(body, y = if (state.isCrouching) 2f else 0.5f, z = if (state.isCrouching) 1.6f else 0.5f)
            collector.part(tanks.getChild("tank_${side}_${appearance.textureU}"), pose, appearance.texture, light)
            pose.popPose()
        }
    }
}

internal class LayerOxygenParachute(renderer: PlayerLayerParent, models: EntityModelSet) : GearLayer(renderer) {
    private val parachute = models.bakeLayer(GearModels.PARACHUTE)

    override fun draw(pose: PoseStack, collector: SubmitNodeCollector, light: Int, state: AvatarRenderState, gear: GearState) {
        if (!gear.parachute) return
        collector.part(parachute, pose, gear.look.parachute ?: return, light)
    }
}

internal class LayerFrequencyModule(renderer: PlayerLayerParent) : GearLayer(renderer) {
    override fun draw(pose: PoseStack, collector: SubmitNodeCollector, light: Int, state: AvatarRenderState, gear: GearState) {
        if (!gear.look.frequencyModule) return
        val mask = gear.look.mask != null
        val head = parentModel.head
        pose.pushPose()
        pose.rotate(Quaternionf().rotationX(Math.PI.toFloat()))
        pose.rotate(Quaternionf().rotationY(-head.yRot))
        pose.rotate(Quaternionf().rotationX(head.xRot))
        pose.scale(0.3f, 0.3f, 0.3f)
        pose.translate(if (mask) -1.1 else -0.9,
            if (state.isCrouching) { if (mask) 0.35 else 0.1 } else { if (mask) 1.2 else 0.9 }, 0.0)
        GearObjModels.draw("frequency_module", "Main", pose, collector, light)
        pose.translate(0.0, 1.3, 0.0)
        pose.rotate(Quaternionf().rotationX(radians((sin(state.ageInTicks * 0.05) * 50).toFloat())))
        pose.rotate(Quaternionf().rotationY(radians((cos(state.ageInTicks * 0.1) * 50).toFloat())))
        GearObjModels.draw("frequency_module", "Radar", pose, collector, light)
        pose.popPose()
    }
}

/** A humanoid model showing only the limbs [visible] picks; it follows the player's pose through the render state. */
internal fun humanoid(part: ModelPart, visible: (HumanoidModel<AvatarRenderState>) -> List<ModelPart>) =
    HumanoidModel<AvatarRenderState>(part).apply {
        val shown = visible(this)
        listOf(head, body, rightArm, leftArm, rightLeg, leftLeg).forEach { it.visible = it in shown }
    }

internal class LayerThermalPadding(renderer: PlayerLayerParent, models: EntityModelSet, private val galaxy: Boolean) : GearLayer(renderer) {
    private val models = mapOf(
        GearSlot.THERMAL_HELMET to humanoid(models.bakeLayer(GearModels.PADDING_HEAD)) { listOf(it.head) },
        GearSlot.THERMAL_CHESTPLATE to humanoid(models.bakeLayer(GearModels.PADDING)) { listOf(it.body, it.leftArm, it.rightArm) },
        GearSlot.THERMAL_LEGGINGS to humanoid(models.bakeLayer(GearModels.PADDING)) { listOf(it.leftLeg, it.rightLeg) },
        GearSlot.THERMAL_BOOTS to humanoid(models.bakeLayer(GearModels.PADDING)) { listOf(it.leftLeg, it.rightLeg) },
    )

    override fun draw(pose: PoseStack, collector: SubmitNodeCollector, light: Int, state: AvatarRenderState, gear: GearState) {
        for ((slot, texture, galaxySpace) in gear.look.thermal) {
            if (galaxySpace != galaxy) continue
            val model = models.getValue(slot)
            collector.submitModel(model, state, pose, RenderTypes.entityCutout(texture), light, OverlayTexture.NO_OVERLAY, state.outlineColor)
            val pulse = sin(state.ageInTicks / 10f) * 0.5f + 0.5f
            val color = when {
                gear.temperature > 0 -> ARGB.colorFromFloat(0.4f * pulse, 0.2f * pulse, 0.2f * pulse, pulse)
                gear.temperature < 0 -> ARGB.colorFromFloat(0.4f * pulse, pulse, 0.2f * pulse, 0.2f * pulse)
                else -> ARGB.colorFromFloat(0.4f * pulse, 0.2f * pulse, pulse, 0.2f * pulse)
            }
            collector.submitModel(model, state, pose, RenderTypes.entityTranslucentEmissive(thermalGlowTexture),
                LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, color, null, state.outlineColor)
        }
    }
}

internal class LayerShield(renderer: PlayerLayerParent, models: EntityModelSet) : GearLayer(renderer) {
    private val shield = HumanoidModel<AvatarRenderState>(models.bakeLayer(GearModels.SHIELD))

    override fun draw(pose: PoseStack, collector: SubmitNodeCollector, light: Int, state: AvatarRenderState, gear: GearState) {
        if (!gear.look.shield) return
        val pulse = (1f - sin(state.ageInTicks / 10f)) * 0.1f
        val type = RenderTypes.energySwirl(shieldTexture, 0f, sin(state.ageInTicks / 20f) * 0.05f)
        collector.submitModel(shield, state, pose, type, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
            ARGB.colorFromFloat(0.2f, 0.9f * pulse, 0.2f * pulse, 0.9f * pulse), null, state.outlineColor)
    }
}
