package host.bisquit.foundation.player.client.render

import com.mojang.blaze3d.vertex.PoseStack
import host.bisquit.foundation.Foundation
import net.minecraft.client.model.geom.EntityModelSet
import net.minecraft.client.model.geom.ModelPart
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.entity.state.AvatarRenderState
import net.minecraft.client.renderer.rendertype.RenderTypes
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.core.component.DataComponents
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.item.component.DyedItemColor
import org.joml.Quaternionf

internal class SpaceSuitLayer(renderer: PlayerLayerParent, models: EntityModelSet) : GearLayer(renderer) {
    private val lightSuit = mapOf(
        EquipmentSlot.HEAD to humanoid(models.bakeLayer(GearModels.ARMOR)) { listOf(it.head) },
        EquipmentSlot.CHEST to humanoid(models.bakeLayer(GearModels.ARMOR)) { listOf(it.body, it.leftArm, it.rightArm) },
        EquipmentSlot.LEGS to humanoid(models.bakeLayer(GearModels.LEGGINGS)) { listOf(it.body, it.leftLeg, it.rightLeg) },
        EquipmentSlot.FEET to humanoid(models.bakeLayer(GearModels.ARMOR)) { listOf(it.leftLeg, it.rightLeg) },
    )

    override fun draw(pose: PoseStack, collector: SubmitNodeCollector, light: Int, state: AvatarRenderState, gear: GearState) {
        val equipment = mapOf(EquipmentSlot.HEAD to state.headEquipment, EquipmentSlot.CHEST to state.chestEquipment,
            EquipmentSlot.LEGS to state.legsEquipment, EquipmentSlot.FEET to state.feetEquipment)
        for ((slot, stack) in equipment) {
            when (suitAppearance(stack)) {
                SuitAppearance.LIGHT_SUIT -> {
                    val texture = Foundation.id("textures/model/armor/spacesuit_light_${if (slot == EquipmentSlot.LEGS) 2 else 1}.png")
                    collector.submitModel(lightSuit.getValue(slot), state, pose, RenderTypes.entityCutout(texture), light,
                        OverlayTexture.NO_OVERLAY, state.outlineColor)
                }
                SuitAppearance.JETPACK -> {
                    if (slot == EquipmentSlot.CHEST) attached(parentModel.body, pose) {
                        pose.translate(0.0, -0.3, -0.7)
                        jetpack(pose, collector, light)
                    }
                }
                SuitAppearance.SPACE_SUIT -> {
                    val color = stack.get(DataComponents.DYED_COLOR)?.let { DyedItemColor.getOrDefault(stack, 0xFFFFFF) or (0xFF shl 24) } ?: -1
                    when (slot) {
                        EquipmentSlot.HEAD -> attached(parentModel.head, pose) {
                            pose.translate(0.0, -1.9, 0.0)
                            pose.rotate(Quaternionf().rotationY(Math.PI.toFloat()))
                            pose.scale(0.75f, 0.78f, 0.75f)
                            GearObjModels.draw("spacesuit", "G", pose, collector, light, color)
                        }
                        EquipmentSlot.CHEST -> {
                            attached(parentModel.body, pose) {
                                pose.translate(0.0, -1.75, 0.0)
                                pose.rotate(Quaternionf().rotationY(Math.PI.toFloat()))
                                pose.scale(0.75f, 0.75f, 0.75f)
                                GearObjModels.draw("spacesuit", "Gru", pose, collector, light, color)
                            }
                            limb(parentModel.rightArm, "P2", 0.375, -1.6, pose, collector, light, color)
                            limb(parentModel.leftArm, "L2", -0.375, -1.6, pose, collector, light, color)
                        }
                        EquipmentSlot.LEGS -> {
                            limb(parentModel.rightLeg, "P3", 0.125, -0.75, pose, collector, light, color)
                            limb(parentModel.leftLeg, "L3", -0.125, -0.75, pose, collector, light, color)
                        }
                        else -> Unit
                    }
                }
                null -> Unit
            }
        }
    }

    private fun limb(part: ModelPart, group: String, x: Double, y: Double, pose: PoseStack, collector: SubmitNodeCollector, light: Int, color: Int) {
        attached(part, pose) {
            pose.translate(x, y, 0.0)
            pose.rotate(Quaternionf().rotationY(Math.PI.toFloat()))
            pose.scale(0.75f, 0.75f, 0.75f)
            GearObjModels.draw("spacesuit", group, pose, collector, light, color)
        }
    }

    private fun jetpack(pose: PoseStack, collector: SubmitNodeCollector, light: Int) {
        GearObjModels.draw("jetpack", "corp", pose, collector, light)
        GearObjModels.draw("jetpack", "wing2", pose, collector, light)
        pose.rotate(Quaternionf().rotationZ(radians(10f)))
        GearObjModels.draw("jetpack", "wing1", pose, collector, light)
    }

    private inline fun attached(part: ModelPart, pose: PoseStack, draw: () -> Unit) {
        pose.pushPose()
        pose.place(part)
        pose.rotate(Quaternionf().rotationX(Math.PI.toFloat()))
        draw()
        pose.popPose()
    }
}
