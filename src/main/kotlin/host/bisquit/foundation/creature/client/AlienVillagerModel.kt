package host.bisquit.foundation.creature.client

import net.minecraft.client.model.EntityModel
import net.minecraft.client.model.geom.ModelPart
import net.minecraft.client.model.geom.PartPose
import net.minecraft.client.model.geom.builders.CubeDeformation
import net.minecraft.client.model.geom.builders.CubeListBuilder
import net.minecraft.client.model.geom.builders.LayerDefinition
import net.minecraft.client.model.geom.builders.MeshDefinition
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState
import net.minecraft.util.Mth
import kotlin.math.cos
import kotlin.math.sin

internal class AlienVillagerModel(root: ModelPart) : EntityModel<LivingEntityRenderState>(root) {
    private val head = root.getChild("head")
    private val rightLeg = root.getChild("right_leg")
    private val leftLeg = root.getChild("left_leg")

    override fun setupAnim(state: LivingEntityRenderState) {
        super.setupAnim(state)
        head.yRot = state.yRot * Mth.DEG_TO_RAD
        head.xRot = state.xRot * Mth.DEG_TO_RAD
        rightLeg.xRot = cos(state.walkAnimationPos * 0.6662f) * 1.4f * state.walkAnimationSpeed * 0.5f
        leftLeg.xRot = cos(state.walkAnimationPos * 0.6662f + Mth.PI) * 1.4f * state.walkAnimationSpeed * 0.5f
    }

    companion object {
        fun layer(): LayerDefinition {
            val mesh = MeshDefinition()
            val root = mesh.root
            val head = root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0)
                .addBox(-4f, -10f, -4f, 8f, 10f, 8f, CubeDeformation(0.001f)), PartPose.ZERO)
            head.addOrReplaceChild("nose", CubeListBuilder.create().texOffs(24, 0)
                .addBox(-1f, -1f, -6f, 2f, 4f, 2f, CubeDeformation(0.002f)), PartPose.offset(0f, -2f, 0f))
            head.addOrReplaceChild("brain", CubeListBuilder.create().texOffs(32, 0)
                .addBox(-4f, -16f, -4f, 8f, 8f, 8f, CubeDeformation(0.5f)), PartPose.ZERO)
            root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(16, 20)
                .addBox(-4f, 0f, -3f, 8f, 12f, 6f, CubeDeformation(0.003f)).texOffs(0, 38)
                .addBox(-4f, 0f, -3f, 8f, 18f, 6f, CubeDeformation(0.504f)), PartPose.ZERO)
            root.addOrReplaceChild("arms", CubeListBuilder.create().texOffs(44, 22)
                .addBox(-8f, -2f, -2f, 4f, 8f, 4f, CubeDeformation(0.005f)).texOffs(44, 22)
                .addBox(4f, -2f, -2f, 4f, 8f, 4f, CubeDeformation(0.0001f)).texOffs(40, 38)
                .addBox(-4f, 2f, -2f, 8f, 4f, 4f, CubeDeformation(0.0004f)),
                PartPose.offsetAndRotation(0f, 3f, -1f, -0.75f, 0f, 0f))
            root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(0, 22)
                .addBox(-2f, 0f, -2f, 4f, 12f, 4f, CubeDeformation(0.0006f)), PartPose.offset(-2f, 12f, 0f))
            root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(0, 22).mirror()
                .addBox(-2f, 0f, -2f, 4f, 12f, 4f, CubeDeformation(0.0002f)), PartPose.offset(2f, 12f, 0f))
            return LayerDefinition.create(mesh, 64, 64)
        }
    }
}
