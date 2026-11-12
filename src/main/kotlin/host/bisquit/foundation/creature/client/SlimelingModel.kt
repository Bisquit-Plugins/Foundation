package host.bisquit.foundation.creature.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.VertexConsumer
import host.bisquit.foundation.creature.Slimeling
import net.minecraft.client.model.HierarchicalModel
import net.minecraft.client.model.geom.ModelPart
import net.minecraft.client.model.geom.PartPose
import net.minecraft.client.model.geom.builders.CubeListBuilder
import net.minecraft.client.model.geom.builders.LayerDefinition
import net.minecraft.client.model.geom.builders.MeshDefinition
import net.minecraft.util.FastColor
import net.minecraft.util.Mth

internal class SlimelingModel(private val root: ModelPart) : HierarchicalModel<Slimeling>() {
    private val body = root.getChild("body")
    private val neck = body.getChild("neck")
    private val head = neck.getChild("head")
    private val tail1 = body.getChild("tail1")
    private val tail2 = tail1.getChild("tail2")
    private val tail3 = tail2.getChild("tail3")
    private var tint = -1
    override fun root() = root

    override fun setupAnim(entity: Slimeling, swing: Float, amount: Float, age: Float, yaw: Float, pitch: Float) {
        tint = -0x1000000 or entity.color
        for (tail in listOf(tail1, tail2, tail3)) {
            tail.yRot = Mth.cos(swing * 0.6662f) * 0.2f * amount
            tail.z = Mth.cos(0.5f * swing * 0.6662f) * 3.2f * amount
        }
        neck.z = -Mth.cos(0.5f * swing * 0.6662f) * 1.6f * amount
        head.z = neck.z
    }

    override fun renderToBuffer(pose: PoseStack, buffer: VertexConsumer, light: Int, overlay: Int, color: Int) {
        super.renderToBuffer(pose, buffer, light, overlay, FastColor.ARGB32.multiply(color, tint))
    }

    companion object {
        fun layer(): LayerDefinition {
            val mesh = MeshDefinition()
            val body = mesh.root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(82, 0).mirror()
                .addBox(-5f, -5f, -5f, 10f, 10f, 10f), PartPose.ZERO)
            val neck = body.addOrReplaceChild("neck", CubeListBuilder.create().texOffs(122, 0).mirror()
                .addBox(-4.5f, -9.5f, -2f, 9f, 9f, 8f), PartPose.ZERO)
            neck.addOrReplaceChild("head", CubeListBuilder.create().texOffs(156, 0).mirror()
                .addBox(-3.5f, -14.7f, 1.5f, 7f, 7f, 7f), PartPose.ZERO)
            val tail1 = body.addOrReplaceChild("tail1", CubeListBuilder.create().texOffs(48, 0).mirror()
                .addBox(-4.5f, -2f, -10f, 9f, 7f, 8f), PartPose.ZERO)
            val tail2 = tail1.addOrReplaceChild("tail2", CubeListBuilder.create().texOffs(20, 0).mirror()
                .addBox(-3.5f, 0f, -14f, 7f, 5f, 7f), PartPose.ZERO)
            tail2.addOrReplaceChild("tail3", CubeListBuilder.create().texOffs(0, 0).mirror()
                .addBox(-2.5f, 2f, -16f, 5f, 3f, 5f), PartPose.ZERO)
            return LayerDefinition.create(mesh, 256, 128)
        }
    }
}
