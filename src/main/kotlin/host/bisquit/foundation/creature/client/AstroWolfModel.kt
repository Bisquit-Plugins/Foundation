package host.bisquit.foundation.creature.client

import net.minecraft.client.model.BabyModelTransform
import net.minecraft.client.model.EntityModel
import net.minecraft.client.model.animal.wolf.AdultWolfModel
import net.minecraft.client.model.geom.ModelPart
import net.minecraft.client.model.geom.PartPose
import net.minecraft.client.model.geom.builders.CubeDeformation
import net.minecraft.client.model.geom.builders.CubeListBuilder
import net.minecraft.client.model.geom.builders.LayerDefinition
import net.minecraft.client.model.geom.builders.MeshDefinition
import net.minecraft.client.renderer.entity.state.WolfRenderState
import net.minecraft.util.Mth

internal class AstroWolfRenderState : WolfRenderState() {
    var tame = false
    var hasMask = false
    var hasThermalSuit = false
    var hasTank = false
}

internal object AstroWolfModel {
    fun layer(): LayerDefinition = LayerDefinition.create(AdultWolfModel.createBodyLayer(CubeDeformation.NONE), 128, 64)

    /** 1.12 drew pups with the adult model: half size, the head lifted and pushed forward. */
    fun babyLayer(): LayerDefinition = layer().apply(BabyModelTransform(setOf("head")))
}

internal class AstroWolfGearModel(root: ModelPart) : EntityModel<AstroWolfRenderState>(root) {
    private val helmet = root.getChild("helmet")
    private val tank = root.getChild("tank")
    private val tubes = TUBES.map(root::getChild)

    override fun setupAnim(state: AstroWolfRenderState) {
        super.setupAnim(state)
        helmet.visible = state.hasMask
        helmet.xRot = state.xRot * Mth.DEG_TO_RAD
        helmet.yRot = state.yRot * Mth.DEG_TO_RAD
        helmet.zRot = state.headRollAngle + state.getBodyRollAngle(0f)
        tank.visible = state.hasTank
        tank.xRot = if (state.isSitting) 14.95f else 0f
        tank.yRot = if (state.isSitting) 0f else 3.15f
        tank.x = if (state.isSitting) -1f else 1.08f
        tank.y = if (state.isSitting) 17.8f else 9f
        tank.z = if (state.isSitting) 4f else 6.4f
        tubes.forEachIndexed { index, tube ->
            tube.visible = state.hasMask
            val base = when (index) { 0 -> 9f; 1 -> 9.3f; 2 -> 10.1f; else -> 9f }
            tube.y = base + if (state.isSitting) SITTING_TUBE_OFFSETS[index] else 0f
            tube.z = when (index) { 0 -> -6f; 1 -> if (state.isSitting) -0.02f else -0.5f; 2 -> 0.5f; else -> index - 8f }
        }
        root.y = if (state.isBaby) 12f else 0f
        root.xScale = if (state.isBaby) 0.5f else 1f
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
