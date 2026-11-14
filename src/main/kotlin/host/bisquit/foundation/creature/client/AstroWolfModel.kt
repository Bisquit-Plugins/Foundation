package host.bisquit.foundation.creature.client

import host.bisquit.foundation.creature.AstroWolf
import net.minecraft.client.model.HierarchicalModel
import net.minecraft.client.model.WolfModel
import net.minecraft.client.model.geom.ModelPart
import net.minecraft.client.model.geom.PartPose
import net.minecraft.client.model.geom.builders.CubeDeformation
import net.minecraft.client.model.geom.builders.CubeListBuilder
import net.minecraft.client.model.geom.builders.LayerDefinition
import net.minecraft.client.model.geom.builders.MeshDefinition
import net.minecraft.util.Mth

internal class AstroWolfModel(root: ModelPart) : WolfModel<AstroWolf>(root) {
    companion object {
        fun layer() = LayerDefinition.create(createMeshDefinition(CubeDeformation.NONE), 128, 64)
    }
}

internal class AstroWolfGearModel(private val root: ModelPart) : HierarchicalModel<AstroWolf>() {
    override fun root() = root
    override fun setupAnim(entity: AstroWolf, swing: Float, amount: Float, age: Float, yaw: Float, pitch: Float) {
        val helmet = root.getChild("helmet")
        helmet.visible = !entity.mask.isEmpty
        helmet.xRot = pitch * Mth.DEG_TO_RAD
        helmet.yRot = yaw * Mth.DEG_TO_RAD
        helmet.zRot = entity.getHeadRollAngle(0f) + entity.getBodyRollAngle(0f, 0f)
        val tank = root.getChild("tank")
        tank.visible = !entity.tank.isEmpty
        tank.xRot = if (entity.isInSittingPose) 14.95f else 0f
        tank.yRot = if (entity.isInSittingPose) 0f else 3.15f
        tank.x = if (entity.isInSittingPose) -1f else 1.08f
        tank.y = if (entity.isInSittingPose) 17.8f else 9f
        tank.z = if (entity.isInSittingPose) 4f else 6.4f
        TUBES.forEachIndexed { index, name ->
            val tube = root.getChild(name)
            tube.visible = !entity.mask.isEmpty
            val base = when (index) { 0 -> 9f; 1 -> 9.3f; 2 -> 10.1f; else -> 9f }
            tube.y = base + if (entity.isInSittingPose) SITTING_TUBE_OFFSETS[index] else 0f
            tube.z = when (index) { 0 -> -6f; 1 -> if (entity.isInSittingPose) -0.02f else -0.5f; 2 -> 0.5f; else -> index - 8f }
        }
        root.y = if (entity.isBaby) 12f else 0f
        root.xScale = if (entity.isBaby) 0.5f else 1f
        root.yScale = root.xScale
        root.zScale = root.xScale
    }

    companion object {
        private val TUBES = listOf("tube1", "tube2", "tube3", "tube1_1", "tube1_2", "tube1_3", "tube1_4", "tube1_5")
        private val SITTING_TUBE_OFFSETS = floatArrayOf(0f, 2.88f, 3.52f, 0.8f, 1.28f, 1.6f, 2.08f, 2.4f)
        fun layer(): LayerDefinition {
            val mesh = MeshDefinition()
            mesh.root.addOrReplaceChild("helmet", CubeListBuilder.create().texOffs(51, 0)
                .addBox(-5f, -5f, -5f, 10f, 10f, 10f, CubeDeformation(-0.6f)),
                PartPose.offsetAndRotation(0f, 12.6f, -9.2f, 0f, 0f, 0.0008726646f))
            TUBES.forEachIndexed { index, name ->
                val y = when (index) { 1 -> 9.3f; 2 -> 10.1f; else -> 9f }
                val z = when (index) { 0 -> -6f; 1 -> -0.5f; 2 -> 0.5f; else -> index - 8f }
                mesh.root.addOrReplaceChild(name, CubeListBuilder.create().texOffs(51, 20)
                    .addBox(0f, 0f, 0f, 1f, 1f, 1f), PartPose.offset(-0.5f, y, z))
            }
            mesh.root.addOrReplaceChild("tank", CubeListBuilder.create().texOffs(51, 20)
                .addBox(0f, 0f, 0f, 2f, 2f, 5f), PartPose.offset(-1f, 9f, 0f))
            return LayerDefinition.create(mesh, 128, 64)
        }
    }
}
