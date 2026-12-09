package host.bisquit.foundation.dungeon.client

import net.minecraft.client.model.Model
import net.minecraft.client.model.geom.ModelPart
import net.minecraft.client.model.geom.PartPose
import net.minecraft.client.model.geom.builders.CubeListBuilder
import net.minecraft.client.model.geom.builders.LayerDefinition
import net.minecraft.client.model.geom.builders.MeshDefinition
import net.minecraft.client.renderer.rendertype.RenderTypes
import kotlin.math.PI

class TreasureChestModel(root: ModelPart) : Model<TreasureChestRenderState>(root, RenderTypes::entityCutout) {
    private val lid = root.getChild("lid")
    private val lock = root.getChild("lock")
    private val keyhole = root.getChild("keyhole")
    private val key = List(5) { root.getChild("key$it") }

    override fun setupAnim(state: TreasureChestRenderState) {
        super.setupAnim(state)
        val closed = 1f - state.openness
        val angle = -(1f - closed * closed * closed) * PI.toFloat() / 4f
        lid.xRot = angle
        lock.xRot = angle
        lock.visible = state.locked
        keyhole.visible = state.locked
        key.forEach { it.xRot = -angle; it.visible = !state.locked }
    }

    companion object {
        fun layer(large: Boolean): LayerDefinition {
            val mesh = MeshDefinition()
            val root = mesh.root
            val width = if (large) 30f else 14f
            val center = if (large) 16f else 8f
            root.addOrReplaceChild("bottom", CubeListBuilder.create().texOffs(0, 19)
                .addBox(0f, 0f, 0f, width, 10f, 14f), PartPose.offset(1f, 6f, 1f))
            root.addOrReplaceChild("lid", CubeListBuilder.create().texOffs(0, 0)
                .addBox(0f, -5f, -14f, width, 5f, 14f), PartPose.offset(1f, 7f, 15f))
            root.addOrReplaceChild("lock", CubeListBuilder.create().texOffs(0, 0)
                .addBox(-1f, -2f, -15f, 2f, 4f, 1f), PartPose.offset(center, 7f, 15f))
            root.addOrReplaceChild("keyhole", CubeListBuilder.create().texOffs(0, 0)
                .addBox(-2f, -2.05f, -15.1f, 4f, 4f, 1f), PartPose.offset(center, 7f, 15f))
            val keyPose = PartPose.offsetAndRotation(center, 7f, -2f, 0f, 3 * PI.toFloat() / 2f, 0f)
            root.addOrReplaceChild("key0", CubeListBuilder.create().texOffs(0, 43).mirror()
                .addBox(-4.5f, -1f, -0.5f, 3f, 3f, 1f), keyPose)
            root.addOrReplaceChild("key1", CubeListBuilder.create().texOffs(9, 43).mirror()
                .addBox(-1.5f, -0.5f, -0.5f, 1f, 2f, 1f), keyPose)
            root.addOrReplaceChild("key2", CubeListBuilder.create().texOffs(14, 43).mirror()
                .addBox(-0.5f, 0f, -0.5f, 11f, 1f, 1f), keyPose)
            root.addOrReplaceChild("key3", CubeListBuilder.create().texOffs(39, 43).mirror()
                .addBox(6f, 1f, -0.5f, 4f, 1f, 1f), keyPose)
            root.addOrReplaceChild("key4", CubeListBuilder.create().texOffs(50, 43).mirror()
                .addBox(7f, 2f, -0.5f, 3f, 1f, 1f), keyPose)
            return LayerDefinition.create(mesh, if (large) 128 else 64, 64)
        }
    }
}
