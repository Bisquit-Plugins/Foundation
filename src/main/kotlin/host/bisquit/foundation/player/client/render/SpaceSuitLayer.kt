package host.bisquit.foundation.player.client.render

import com.mojang.blaze3d.vertex.PoseStack
import host.bisquit.foundation.Foundation
import net.minecraft.client.model.HumanoidModel
import net.minecraft.client.model.geom.EntityModelSet
import net.minecraft.client.model.geom.ModelPart
import net.minecraft.client.player.AbstractClientPlayer
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.RenderType
import net.minecraft.client.renderer.entity.player.PlayerRenderer
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.core.component.DataComponents
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.item.component.DyedItemColor
import org.joml.Quaternionf

internal class SpaceSuitLayer(renderer: PlayerRenderer, models: EntityModelSet) : GearLayer(renderer) {
    private val armor = HumanoidModel<AbstractClientPlayer>(models.bakeLayer(GearModels.ARMOR))
    private val leggings = HumanoidModel<AbstractClientPlayer>(models.bakeLayer(GearModels.LEGGINGS))

    override fun draw(pose: PoseStack, buffers: MultiBufferSource, light: Int, player: AbstractClientPlayer, partialTick: Float) {
        for (slot in listOf(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) {
            val stack = player.getItemBySlot(slot)
            when (suitAppearance(stack)) {
                SuitAppearance.LIGHT_SUIT -> drawLightSuit(slot, pose, buffers, light)
                SuitAppearance.JETPACK -> {
                    if (slot == EquipmentSlot.CHEST) attached(parentModel.body, pose) {
                        pose.translate(0.0, -0.3, -0.7)
                        jetpack(pose, buffers, light)
                    }
                }
                SuitAppearance.SPACE_SUIT -> {
                    val color = stack.get(DataComponents.DYED_COLOR)?.let { DyedItemColor.getOrDefault(stack, 0xFFFFFF) or (0xFF shl 24) } ?: -1
                    when (slot) {
                        EquipmentSlot.HEAD -> attached(parentModel.head, pose) {
                            pose.translate(0.0, -1.9, 0.0)
                            pose.mulPose(Quaternionf().rotationY(Math.PI.toFloat()))
                            pose.scale(0.75f, 0.78f, 0.75f)
                            GearObjModels.draw("spacesuit", "G", pose, buffers, light, color)
                        }
                        EquipmentSlot.CHEST -> {
                            attached(parentModel.body, pose) {
                                pose.translate(0.0, -1.75, 0.0)
                                pose.mulPose(Quaternionf().rotationY(Math.PI.toFloat()))
                                pose.scale(0.75f, 0.75f, 0.75f)
                                GearObjModels.draw("spacesuit", "Gru", pose, buffers, light, color)
                            }
                            limb(parentModel.rightArm, "P2", 0.375, -1.6, pose, buffers, light, color)
                            limb(parentModel.leftArm, "L2", -0.375, -1.6, pose, buffers, light, color)
                        }
                        EquipmentSlot.LEGS -> {
                            limb(parentModel.rightLeg, "P3", 0.125, -0.75, pose, buffers, light, color)
                            limb(parentModel.leftLeg, "L3", -0.125, -0.75, pose, buffers, light, color)
                        }
                        else -> Unit
                    }
                }
                null -> Unit
            }
        }
    }

    private fun drawLightSuit(slot: EquipmentSlot, pose: PoseStack, buffers: MultiBufferSource, light: Int) {
        val model = if (slot == EquipmentSlot.LEGS) leggings else armor
        parentModel.copyPropertiesTo(model)
        model.setAllVisible(false)
        when (slot) {
            EquipmentSlot.HEAD -> model.head.visible = true
            EquipmentSlot.CHEST -> { model.body.visible = true; model.leftArm.visible = true; model.rightArm.visible = true }
            EquipmentSlot.LEGS -> { model.body.visible = true; model.leftLeg.visible = true; model.rightLeg.visible = true }
            EquipmentSlot.FEET -> { model.leftLeg.visible = true; model.rightLeg.visible = true }
            else -> Unit
        }
        val texture = Foundation.id("textures/model/armor/spacesuit_light_${if (slot == EquipmentSlot.LEGS) 2 else 1}.png")
        model.renderToBuffer(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(texture)), light, OverlayTexture.NO_OVERLAY)
    }

    private fun limb(part: ModelPart, group: String, x: Double, y: Double, pose: PoseStack, buffers: MultiBufferSource, light: Int, color: Int) {
        attached(part, pose) {
            pose.translate(x, y, 0.0)
            pose.mulPose(Quaternionf().rotationY(Math.PI.toFloat()))
            pose.scale(0.75f, 0.75f, 0.75f)
            GearObjModels.draw("spacesuit", group, pose, buffers, light, color)
        }
    }

    private fun jetpack(pose: PoseStack, buffers: MultiBufferSource, light: Int) {
        GearObjModels.draw("jetpack", "corp", pose, buffers, light)
        GearObjModels.draw("jetpack", "wing2", pose, buffers, light)
        pose.mulPose(Quaternionf().rotationZ(radians(10f)))
        GearObjModels.draw("jetpack", "wing1", pose, buffers, light)
    }

    private inline fun attached(part: ModelPart, pose: PoseStack, draw: () -> Unit) {
        pose.pushPose()
        part.translateAndRotate(pose)
        pose.mulPose(Quaternionf().rotationX(Math.PI.toFloat()))
        draw()
        pose.popPose()
    }
}
