package host.bisquit.foundation.mob.client

import net.minecraft.client.model.HumanoidModel
import net.minecraft.client.model.VillagerModel
import net.minecraft.client.model.geom.PartPose
import net.minecraft.client.model.geom.builders.*

internal object MobGeometry {
    fun zombie(inflate: Float = 0f): LayerDefinition {
        val mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0f)
        val root = mesh.root
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO)
        root.addOrReplaceChild("leftOxygenTank",
            CubeListBuilder.create().texOffs(56, 20).addBox(-1.5f, 0f, -1.5f, 3f, 7f, 3f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(2f, 2f, 3.8f, 0f, 0f, 0f))
        root.addOrReplaceChild("rightOxygenTank",
            CubeListBuilder.create().texOffs(56, 20).addBox(-1.5f, 0f, -1.5f, 3f, 7f, 3f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-2f, 2f, 3.8f, 0f, 0f, 0f))
        root.addOrReplaceChild("tubeRight2",
            CubeListBuilder.create().texOffs(56, 30).addBox(-0.5f, -0.5f, -0.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-2f, 2f, 6.8f, 0f, 0f, 0f))
        root.addOrReplaceChild("tubeLeft1",
            CubeListBuilder.create().texOffs(56, 30).addBox(-0.5f, -0.5f, -0.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(2f, 3f, 5.8f, 0f, 0f, 0f))
        root.addOrReplaceChild("tubeRight3",
            CubeListBuilder.create().texOffs(56, 30).addBox(-0.5f, -0.5f, -0.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-2f, 1f, 6.8f, 0f, 0f, 0f))
        root.addOrReplaceChild("tubeRight4",
            CubeListBuilder.create().texOffs(56, 30).addBox(-0.5f, -0.5f, -0.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-2f, 0f, 6.8f, 0f, 0f, 0f))
        root.addOrReplaceChild("tubeRight5",
            CubeListBuilder.create().texOffs(56, 30).addBox(-0.5f, -0.5f, -0.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-2f, -1f, 6.8f, 0f, 0f, 0f))
        root.addOrReplaceChild("tubeLeft6",
            CubeListBuilder.create().texOffs(56, 30).addBox(-0.5f, -0.5f, -0.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(2f, -2f, 5.8f, 0f, 0f, 0f))
        root.addOrReplaceChild("tubeRight7",
            CubeListBuilder.create().texOffs(56, 30).addBox(-0.5f, -0.5f, -0.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-2f, -3f, 4.8f, 0f, 0f, 0f))
        root.addOrReplaceChild("tubeRight1",
            CubeListBuilder.create().texOffs(56, 30).addBox(-0.5f, -0.5f, -0.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-2f, 3f, 5.8f, 0f, 0f, 0f))
        root.addOrReplaceChild("tubeLeft2",
            CubeListBuilder.create().texOffs(56, 30).addBox(-0.5f, -0.5f, -0.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(2f, 2f, 6.8f, 0f, 0f, 0f))
        root.addOrReplaceChild("tubeLeft3",
            CubeListBuilder.create().texOffs(56, 30).addBox(-0.5f, -0.5f, -0.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(2f, 1f, 6.8f, 0f, 0f, 0f))
        root.addOrReplaceChild("tubeLeft4",
            CubeListBuilder.create().texOffs(56, 30).addBox(-0.5f, -0.5f, -0.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(2f, 0f, 6.8f, 0f, 0f, 0f))
        root.addOrReplaceChild("tubeLeft5",
            CubeListBuilder.create().texOffs(56, 30).addBox(-0.5f, -0.5f, -0.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(2f, -1f, 6.8f, 0f, 0f, 0f))
        root.addOrReplaceChild("tubeLeft7",
            CubeListBuilder.create().texOffs(56, 30).addBox(-0.5f, -0.5f, -0.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(2f, -3f, 4.8f, 0f, 0f, 0f))
        root.addOrReplaceChild("tubeRight6",
            CubeListBuilder.create().texOffs(56, 30).addBox(-0.5f, -0.5f, -0.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-2f, -2f, 5.8f, 0f, 0f, 0f))
        root.addOrReplaceChild("tubeLeft8",
            CubeListBuilder.create().texOffs(56, 30).addBox(0f, 0f, 0f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(0f, -5f, 0f, 0f, 0f, 0f))
        root.addOrReplaceChild("oxygenMask",
            CubeListBuilder.create().texOffs(56, 0).addBox(-5f, -9f, -5f, 10f, 10f, 10f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0f, 0f))
        root.addOrReplaceChild("head",
            CubeListBuilder.create().texOffs(0, 0).addBox(-4f, -8f, -4f, 8f, 8f, 8f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0f, 0f))
        root.addOrReplaceChild("body",
            CubeListBuilder.create().texOffs(16, 16).addBox(-4f, 0f, -2f, 8f, 12f, 4f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0f, 0f))
        root.addOrReplaceChild("right_arm",
            CubeListBuilder.create().texOffs(40, 16).addBox(-3f, -2f, -2f, 4f, 12f, 4f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-5f, 2f, 0f, 0f, 0f, 0f))
        root.addOrReplaceChild("left_arm",
            CubeListBuilder.create().texOffs(40, 16).mirror().addBox(-1f, -2f, -2f, 4f, 12f, 4f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(5f, 2f, 0f, 0f, 0f, 0f))
        root.addOrReplaceChild("right_leg",
            CubeListBuilder.create().texOffs(0, 16).addBox(-2f, 0f, -2f, 4f, 12f, 4f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-2f, 12f, 0f, 0f, 0f, 0f))
        root.addOrReplaceChild("left_leg",
            CubeListBuilder.create().texOffs(0, 16).mirror().addBox(-2f, 0f, -2f, 4f, 12f, 4f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(2f, 12f, 0f, 0f, 0f, 0f))
        return LayerDefinition.create(mesh, 128, 64)
    }

    fun skeleton(inflate: Float = 0f): LayerDefinition {
        val mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0f)
        val root = mesh.root
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO)
        root.addOrReplaceChild("leftOxygenTank",
            CubeListBuilder.create().texOffs(48, 20).addBox(-1.5f, 0f, -1.5f, 3f, 7f, 3f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(2f, 2f, 3.8f, 0f, 0f, 0f))
        root.addOrReplaceChild("rightOxygenTank",
            CubeListBuilder.create().texOffs(48, 20).addBox(-1.5f, 0f, -1.5f, 3f, 7f, 3f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-2f, 2f, 3.8f, 0f, 0f, 0f))
        root.addOrReplaceChild("tubeRight2",
            CubeListBuilder.create().texOffs(48, 30).addBox(-0.5f, -0.5f, -0.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-2f, 2f, 6.8f, 0f, 0f, 0f))
        root.addOrReplaceChild("tubeLeft1",
            CubeListBuilder.create().texOffs(48, 30).addBox(-0.5f, -0.5f, -0.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(2f, 3f, 5.8f, 0f, 0f, 0f))
        root.addOrReplaceChild("tubeRight3",
            CubeListBuilder.create().texOffs(48, 30).addBox(-0.5f, -0.5f, -0.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-2f, 1f, 6.8f, 0f, 0f, 0f))
        root.addOrReplaceChild("tubeRight4",
            CubeListBuilder.create().texOffs(48, 30).addBox(-0.5f, -0.5f, -0.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-2f, 0f, 6.8f, 0f, 0f, 0f))
        root.addOrReplaceChild("tubeRight5",
            CubeListBuilder.create().texOffs(48, 30).addBox(-0.5f, -0.5f, -0.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-2f, -1f, 6.8f, 0f, 0f, 0f))
        root.addOrReplaceChild("tubeLeft6",
            CubeListBuilder.create().texOffs(48, 30).addBox(-0.5f, -0.5f, -0.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(2f, -2f, 5.8f, 0f, 0f, 0f))
        root.addOrReplaceChild("tubeRight7",
            CubeListBuilder.create().texOffs(48, 30).addBox(-0.5f, -0.5f, -0.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-2f, -3f, 4.8f, 0f, 0f, 0f))
        root.addOrReplaceChild("tubeRight1",
            CubeListBuilder.create().texOffs(48, 30).addBox(-0.5f, -0.5f, -0.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-2f, 3f, 5.8f, 0f, 0f, 0f))
        root.addOrReplaceChild("tubeLeft2",
            CubeListBuilder.create().texOffs(48, 30).addBox(-0.5f, -0.5f, -0.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(2f, 2f, 6.8f, 0f, 0f, 0f))
        root.addOrReplaceChild("tubeLeft3",
            CubeListBuilder.create().texOffs(48, 30).addBox(-0.5f, -0.5f, -0.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(2f, 1f, 6.8f, 0f, 0f, 0f))
        root.addOrReplaceChild("tubeLeft4",
            CubeListBuilder.create().texOffs(48, 30).addBox(-0.5f, -0.5f, -0.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(2f, 0f, 6.8f, 0f, 0f, 0f))
        root.addOrReplaceChild("tubeLeft5",
            CubeListBuilder.create().texOffs(48, 30).addBox(-0.5f, -0.5f, -0.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(2f, -1f, 6.8f, 0f, 0f, 0f))
        root.addOrReplaceChild("tubeLeft7",
            CubeListBuilder.create().texOffs(48, 30).addBox(-0.5f, -0.5f, -0.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(2f, -3f, 4.8f, 0f, 0f, 0f))
        root.addOrReplaceChild("tubeRight6",
            CubeListBuilder.create().texOffs(48, 30).addBox(-0.5f, -0.5f, -0.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-2f, -2f, 5.8f, 0f, 0f, 0f))
        root.addOrReplaceChild("oxygenMask",
            CubeListBuilder.create().texOffs(48, 0).addBox(-5f, -9f, -5f, 10f, 10f, 10f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0f, 0f))
        root.addOrReplaceChild("head",
            CubeListBuilder.create().texOffs(0, 0).addBox(-4f, -8f, -4f, 8f, 8f, 8f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0f, 0f))
        root.addOrReplaceChild("body",
            CubeListBuilder.create().texOffs(16, 16).addBox(-4f, 0f, -2f, 8f, 12f, 4f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0f, 0f))
        root.addOrReplaceChild("right_arm",
            CubeListBuilder.create().texOffs(40, 16).addBox(-1f, -2f, -1f, 2f, 12f, 2f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-5f, 2f, 0f, 0f, 0f, 0f))
        root.addOrReplaceChild("left_arm",
            CubeListBuilder.create().texOffs(40, 16).mirror().addBox(-1f, -2f, -1f, 2f, 12f, 2f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(5f, 2f, 0f, 0f, 0f, 0f))
        root.addOrReplaceChild("right_leg",
            CubeListBuilder.create().texOffs(0, 16).addBox(-1f, 0f, -1f, 2f, 12f, 2f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-2f, 12f, 0f, 0f, 0f, 0f))
        root.addOrReplaceChild("left_leg",
            CubeListBuilder.create().texOffs(0, 16).mirror().addBox(-1f, 0f, -1f, 2f, 12f, 2f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(2f, 12f, 0f, 0f, 0f, 0f))
        return LayerDefinition.create(mesh, 128, 64)
    }

    fun creeper(inflate: Float = 0f): LayerDefinition {
        val mesh = MeshDefinition()
        val root = mesh.root
        root.addOrReplaceChild("leftOxygenTank",
            CubeListBuilder.create().texOffs(40, 20).addBox(-1.5f, 0f, -1.5f, 3f, 7f, 3f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(2f, 5f, 3.8f, 0f, 0f, 0f))
        root.addOrReplaceChild("rightOxygenTank",
            CubeListBuilder.create().texOffs(40, 20).addBox(-1.5f, 0f, -1.5f, 3f, 7f, 3f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-2f, 5f, 3.8f, 0f, 0f, 0f))
        root.addOrReplaceChild("tubeRight2",
            CubeListBuilder.create().texOffs(40, 30).addBox(-0.5f, -0.5f, -0.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-2f, 5f, 6.8f, 0f, 0f, 0f))
        root.addOrReplaceChild("tubeLeft1",
            CubeListBuilder.create().texOffs(40, 30).addBox(-0.5f, -0.5f, -0.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(2f, 6f, 5.8f, 0f, 0f, 0f))
        root.addOrReplaceChild("tubeRight3",
            CubeListBuilder.create().texOffs(40, 30).addBox(-0.5f, -0.5f, -0.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-2f, 4f, 6.8f, 0f, 0f, 0f))
        root.addOrReplaceChild("tubeRight4",
            CubeListBuilder.create().texOffs(40, 30).addBox(-0.5f, -0.5f, -0.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-2f, 3f, 6.8f, 0f, 0f, 0f))
        root.addOrReplaceChild("tubeRight5",
            CubeListBuilder.create().texOffs(40, 30).addBox(-0.5f, -0.5f, -0.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-2f, 2f, 6.8f, 0f, 0f, 0f))
        root.addOrReplaceChild("tubeLeft6",
            CubeListBuilder.create().texOffs(40, 30).addBox(-0.5f, -0.5f, -0.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(2f, 1f, 5.8f, 0f, 0f, 0f))
        root.addOrReplaceChild("tubeRight7",
            CubeListBuilder.create().texOffs(40, 30).addBox(-0.5f, -0.5f, -0.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-2f, 0f, 4.8f, 0f, 0f, 0f))
        root.addOrReplaceChild("tubeRight1",
            CubeListBuilder.create().texOffs(40, 30).addBox(-0.5f, -0.5f, -0.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-2f, 6f, 5.8f, 0f, 0f, 0f))
        root.addOrReplaceChild("tubeLeft2",
            CubeListBuilder.create().texOffs(40, 30).addBox(-0.5f, -0.5f, -0.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(2f, 5f, 6.8f, 0f, 0f, 0f))
        root.addOrReplaceChild("tubeLeft3",
            CubeListBuilder.create().texOffs(40, 30).addBox(-0.5f, -0.5f, -0.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(2f, 4f, 6.8f, 0f, 0f, 0f))
        root.addOrReplaceChild("tubeLeft4",
            CubeListBuilder.create().texOffs(40, 30).addBox(-0.5f, -0.5f, -0.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(2f, 3f, 6.8f, 0f, 0f, 0f))
        root.addOrReplaceChild("tubeLeft5",
            CubeListBuilder.create().texOffs(40, 30).addBox(-0.5f, -0.5f, -0.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(2f, 2f, 6.8f, 0f, 0f, 0f))
        root.addOrReplaceChild("tubeLeft7",
            CubeListBuilder.create().texOffs(40, 30).addBox(-0.5f, -0.5f, -0.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(2f, 0f, 4.8f, 0f, 0f, 0f))
        root.addOrReplaceChild("tubeRight6",
            CubeListBuilder.create().texOffs(40, 30).addBox(-0.5f, -0.5f, -0.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-2f, 1f, 5.8f, 0f, 0f, 0f))
        root.addOrReplaceChild("tubeLeft8",
            CubeListBuilder.create().texOffs(40, 30).addBox(0f, 0f, 0f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(0f, -2f, 0f, 0f, 0f, 0f))
        root.addOrReplaceChild("oxygenMask",
            CubeListBuilder.create().texOffs(40, 0).addBox(-5f, -9f, -5f, 10f, 10f, 10f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(0f, 4f, 0f, 0f, 0f, 0f))
        root.addOrReplaceChild("head",
            CubeListBuilder.create().texOffs(0, 0).addBox(-4f, -8f, -4f, 8f, 8f, 8f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(0f, 4f, 0f, 0f, 0f, 0f))
        root.addOrReplaceChild("field_78133_b",
            CubeListBuilder.create().texOffs(32, 0).addBox(-4f, -8f, -4f, 8f, 8f, 8f, CubeDeformation(inflate + 0.5f)),
            PartPose.offsetAndRotation(0f, 4f, 0f, 0f, 0f, 0f))
        root.addOrReplaceChild("body",
            CubeListBuilder.create().texOffs(16, 16).addBox(-4f, 0f, -2f, 8f, 12f, 4f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(0f, 4f, 0f, 0f, 0f, 0f))
        root.addOrReplaceChild("leg1",
            CubeListBuilder.create().texOffs(0, 16).addBox(-2f, 0f, -2f, 4f, 6f, 4f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-2f, 16f, 4f, 0f, 0f, 0f))
        root.addOrReplaceChild("leg2",
            CubeListBuilder.create().texOffs(0, 16).addBox(-2f, 0f, -2f, 4f, 6f, 4f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(2f, 16f, 4f, 0f, 0f, 0f))
        root.addOrReplaceChild("leg3",
            CubeListBuilder.create().texOffs(0, 16).addBox(-2f, 0f, -2f, 4f, 6f, 4f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-2f, 16f, -4f, 0f, 0f, 0f))
        root.addOrReplaceChild("leg4",
            CubeListBuilder.create().texOffs(0, 16).addBox(-2f, 0f, -2f, 4f, 6f, 4f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(2f, 16f, -4f, 0f, 0f, 0f))
        return LayerDefinition.create(mesh, 128, 64)
    }

    fun spider(inflate: Float = 0f): LayerDefinition {
        val mesh = MeshDefinition()
        val root = mesh.root
        root.addOrReplaceChild("body",
            CubeListBuilder.create().texOffs(0, 0).addBox(-3f, -3f, -3f, 6f, 6f, 6f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(0f, 15f, 0f, 0f, 0f, 0f))
        root.addOrReplaceChild("rearEnd",
            CubeListBuilder.create().texOffs(0, 12).addBox(-5f, -4f, -6f, 10f, 8f, 12f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(0f, 15f, 9f, 0f, 0f, 0f))
        root.addOrReplaceChild("leg8",
            CubeListBuilder.create().texOffs(18, 0).addBox(-1f, -1f, -1f, 16f, 2f, 2f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(4f, 15f, -1f, 0f, 0.5759587f, 0.1919862f))
        root.addOrReplaceChild("leg6",
            CubeListBuilder.create().texOffs(18, 0).addBox(-1f, -1f, -1f, 16f, 2f, 2f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(4f, 15f, 0f, 0f, 0.2792527f, 0.1919862f))
        root.addOrReplaceChild("leg4",
            CubeListBuilder.create().texOffs(18, 0).addBox(-1f, -1f, -1f, 16f, 2f, 2f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(4f, 15f, 1f, 0f, -0.2792527f, 0.1919862f))
        root.addOrReplaceChild("leg2",
            CubeListBuilder.create().texOffs(18, 0).addBox(-1f, -1f, -1f, 16f, 2f, 2f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(4f, 15f, 2f, 0f, -0.5759587f, 0.1919862f))
        root.addOrReplaceChild("leg7",
            CubeListBuilder.create().texOffs(18, 0).addBox(-15f, -1f, -1f, 16f, 2f, 2f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-4f, 15f, -1f, 0f, -0.5759587f, -0.1919862f))
        root.addOrReplaceChild("leg5",
            CubeListBuilder.create().texOffs(18, 0).addBox(-15f, -1f, -1f, 16f, 2f, 2f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-4f, 15f, 0f, 0f, -0.2792527f, -0.1919862f))
        root.addOrReplaceChild("leg3",
            CubeListBuilder.create().texOffs(18, 0).addBox(-15f, -1f, -1f, 16f, 2f, 2f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-4f, 15f, 1f, 0f, 0.2792527f, -0.1919862f))
        root.addOrReplaceChild("leg1",
            CubeListBuilder.create().texOffs(18, 0).addBox(-15f, -1f, -1f, 16f, 2f, 2f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-4f, 15f, 2f, 0f, 0.5759587f, -0.1919862f))
        root.addOrReplaceChild("head",
            CubeListBuilder.create().texOffs(32, 4).addBox(-4f, -4f, -8f, 8f, 8f, 8f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(0f, 15f, -3f, 0f, 0f, 0f))
        root.addOrReplaceChild("oxygenMask",
            CubeListBuilder.create().texOffs(0, 32).addBox(-5f, -5f, -9f, 10f, 10f, 10f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(0f, 15f, -3f, 0f, 0f, 0f))
        root.addOrReplaceChild("tank1",
            CubeListBuilder.create().texOffs(40, 34).addBox(1f, -3f, 0f, 3f, 3f, 7f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(0f, 11f, 4f, 0f, 0f, 0f))
        root.addOrReplaceChild("tank2",
            CubeListBuilder.create().texOffs(40, 34).addBox(-4f, -3f, 0f, 3f, 3f, 7f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(0f, 11f, 4f, 0f, 0f, 0f))
        root.addOrReplaceChild("tube1",
            CubeListBuilder.create().texOffs(40, 32).addBox(2f, 0f, -6.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(0f, 11f, 4f, 0f, 0f, 0f))
        root.addOrReplaceChild("tube2",
            CubeListBuilder.create().texOffs(40, 32).addBox(2f, -1f, -5.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(0f, 11f, 4f, 0f, 0f, 0f))
        root.addOrReplaceChild("tube3",
            CubeListBuilder.create().texOffs(40, 32).addBox(2f, -1f, -4.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(0f, 11f, 4f, 0f, 0f, 0f))
        root.addOrReplaceChild("tube4",
            CubeListBuilder.create().texOffs(40, 32).addBox(2f, -2f, -3.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(0f, 11f, 4f, 0f, 0f, 0f))
        root.addOrReplaceChild("tube5",
            CubeListBuilder.create().texOffs(40, 32).addBox(2f, -3f, -2.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(0f, 11f, 4f, 0f, 0f, 0f))
        root.addOrReplaceChild("tube6",
            CubeListBuilder.create().texOffs(40, 32).addBox(2f, -4f, -2.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(0f, 11f, 4f, 0f, 0f, 0f))
        root.addOrReplaceChild("tube7",
            CubeListBuilder.create().texOffs(40, 32).addBox(2f, -5f, -1.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(0f, 11f, 4f, 0f, 0f, 0f))
        root.addOrReplaceChild("tube8",
            CubeListBuilder.create().texOffs(40, 32).addBox(2f, -5f, -0.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(0f, 11f, 4f, 0f, 0f, 0f))
        root.addOrReplaceChild("tube9",
            CubeListBuilder.create().texOffs(40, 32).addBox(2f, -4f, 0.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(0f, 11f, 4f, 0f, 0f, 0f))
        root.addOrReplaceChild("tube10",
            CubeListBuilder.create().texOffs(40, 32).addBox(-3f, 0f, -6.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(0f, 11f, 4f, 0f, 0f, 0f))
        root.addOrReplaceChild("tube11",
            CubeListBuilder.create().texOffs(40, 32).addBox(-3f, -1f, -5.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(0f, 11f, 4f, 0f, 0f, 0f))
        root.addOrReplaceChild("tube12",
            CubeListBuilder.create().texOffs(40, 32).addBox(-3f, -1f, -4.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(0f, 11f, 4f, 0f, 0f, 0f))
        root.addOrReplaceChild("tube13",
            CubeListBuilder.create().texOffs(40, 32).addBox(-3f, -2f, -3.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(0f, 11f, 4f, 0f, 0f, 0f))
        root.addOrReplaceChild("tube15",
            CubeListBuilder.create().texOffs(40, 32).addBox(-3f, -4f, -2.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(0f, 11f, 4f, 0f, 0f, 0f))
        root.addOrReplaceChild("tube14",
            CubeListBuilder.create().texOffs(40, 32).addBox(-3f, -3f, -2.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(0f, 11f, 4f, 0f, 0f, 0f))
        root.addOrReplaceChild("tube16",
            CubeListBuilder.create().texOffs(40, 32).addBox(-3f, -5f, -1.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(0f, 11f, 4f, 0f, 0f, 0f))
        root.addOrReplaceChild("tube17",
            CubeListBuilder.create().texOffs(40, 32).addBox(-3f, -5f, -0.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(0f, 11f, 4f, 0f, 0f, 0f))
        root.addOrReplaceChild("tube18",
            CubeListBuilder.create().texOffs(40, 32).addBox(-3f, -4f, 0.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(0f, 11f, 4f, 0f, 0f, 0f))
        return LayerDefinition.create(mesh, 128, 64)
    }

    fun enderman(inflate: Float = 0f): LayerDefinition {
        val mesh = HumanoidModel.createMesh(CubeDeformation.NONE, -14f)
        val root = mesh.root
        root.addOrReplaceChild("hat",
            CubeListBuilder.create().texOffs(0, 16).addBox(-4f, -8f, -4f, 8f, 8f, 8f, CubeDeformation(inflate - 0.5f)),
            PartPose.offsetAndRotation(0f, -14f, 0f, 0f, 0f, 0f))
        root.addOrReplaceChild("body",
            CubeListBuilder.create().texOffs(32, 16).addBox(-4f, 0f, -2f, 8f, 12f, 4f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(0f, -14f, 0f, 0f, 0f, 0f))
        root.addOrReplaceChild("right_arm",
            CubeListBuilder.create().texOffs(56, 0).addBox(-1f, -2f, -1f, 2f, 30f, 2f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-3f, -12f, 0f, 0f, 0f, 0f))
        root.addOrReplaceChild("left_arm",
            CubeListBuilder.create().texOffs(56, 0).mirror().addBox(-1f, -2f, -1f, 2f, 30f, 2f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(5f, -12f, 0f, 0f, 0f, 0f))
        root.addOrReplaceChild("right_leg",
            CubeListBuilder.create().texOffs(56, 0).addBox(-1f, 0f, -1f, 2f, 30f, 2f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-2f, -2f, 0f, 0f, 0f, 0f))
        root.addOrReplaceChild("left_leg",
            CubeListBuilder.create().texOffs(56, 0).mirror().addBox(-1f, 0f, -1f, 2f, 30f, 2f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(2f, -2f, 0f, 0f, 0f, 0f))
        root.addOrReplaceChild("oxygenMask",
            CubeListBuilder.create().texOffs(0, 44).addBox(-5f, -9f, -5f, 10f, 10f, 10f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(0f, -14f, 0f, 0f, 0f, 0f))
        root.addOrReplaceChild("tank1",
            CubeListBuilder.create().texOffs(52, 54).addBox(0f, 0f, 0f, 3f, 7f, 3f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(0f, -11f, 2f, 0f, 0f, 0f))
        root.addOrReplaceChild("tank2",
            CubeListBuilder.create().texOffs(52, 54).addBox(0f, 0f, 0f, 3f, 7f, 3f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-3f, -11f, 2f, 0f, 0f, 0f))
        root.addOrReplaceChild("tube1",
            CubeListBuilder.create().texOffs(44, 62).addBox(0f, 0f, 0f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-2f, -10.5f, 5f, 0f, 0f, 0f))
        root.addOrReplaceChild("tube2",
            CubeListBuilder.create().texOffs(44, 62).addBox(0f, 0f, 0f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-2f, -11f, 6f, 0f, 0f, 0f))
        root.addOrReplaceChild("tube3",
            CubeListBuilder.create().texOffs(44, 62).addBox(0f, 0f, 0f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-2f, -12f, 7f, 0f, 0f, 0f))
        root.addOrReplaceChild("tube4",
            CubeListBuilder.create().texOffs(44, 62).addBox(0f, 0f, 0f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-2f, -13f, 7f, 0f, 0f, 0f))
        root.addOrReplaceChild("tube5",
            CubeListBuilder.create().texOffs(44, 62).addBox(0f, 0f, 0f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-2f, -14f, 7f, 0f, 0f, 0f))
        root.addOrReplaceChild("tube6",
            CubeListBuilder.create().texOffs(44, 62).addBox(0f, 0f, 0f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-2f, -15f, 6f, 0f, 0f, 0f))
        root.addOrReplaceChild("tube7",
            CubeListBuilder.create().texOffs(44, 62).addBox(0f, 0f, 0f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-2f, -16f, 5f, 0f, 0f, 0f))
        root.addOrReplaceChild("tube8",
            CubeListBuilder.create().texOffs(44, 62).addBox(0f, 0f, 0f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(1f, -10.5f, 5f, 0f, 0f, 0f))
        root.addOrReplaceChild("tube9",
            CubeListBuilder.create().texOffs(44, 62).addBox(0f, 0f, 0f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(1f, -11f, 6f, 0f, 0f, 0f))
        root.addOrReplaceChild("tube10",
            CubeListBuilder.create().texOffs(44, 62).addBox(0f, 0f, 0f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(1f, -12f, 7f, 0f, 0f, 0f))
        root.addOrReplaceChild("tube11",
            CubeListBuilder.create().texOffs(44, 62).addBox(0f, 0f, 0f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(1f, -13f, 7f, 0f, 0f, 0f))
        root.addOrReplaceChild("tube12",
            CubeListBuilder.create().texOffs(44, 62).addBox(0f, 0f, 0f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(1f, -14f, 7f, 0f, 0f, 0f))
        root.addOrReplaceChild("tube13",
            CubeListBuilder.create().texOffs(44, 62).addBox(0f, 0f, 0f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(1f, -15f, 6f, 0f, 0f, 0f))
        root.addOrReplaceChild("tube14",
            CubeListBuilder.create().texOffs(44, 62).addBox(0f, 0f, 0f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(1f, -16f, 5f, 0f, 0f, 0f))
        return LayerDefinition.create(mesh, 64, 64)
    }

    fun witch(inflate: Float = 0f): LayerDefinition {
        val mesh = witchMesh()
        val root = mesh.root
        root.addOrReplaceChild("tank1",
            CubeListBuilder.create().texOffs(52, 66).addBox(0f, 0f, 0f, 3f, 7f, 3f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(0f, 4f, 3f, 0f, 0f, 0f))
        root.addOrReplaceChild("tank2",
            CubeListBuilder.create().texOffs(52, 66).addBox(0f, 0f, 0f, 3f, 7f, 3f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-3f, 4f, 3f, 0f, 0f, 0f))
        root.addOrReplaceChild("oxygenMask",
            CubeListBuilder.create().texOffs(24, 90).addBox(-5f, -9f, -5f, 10f, 10f, 10f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(0f, 1f, 0f, 0f, 0f, 0f))
        root.addOrReplaceChild("tube1",
            CubeListBuilder.create().texOffs(60, 76).addBox(0f, 0f, 0f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(1f, 4.5f, 6f, 0f, 0f, 0f))
        root.addOrReplaceChild("tube2",
            CubeListBuilder.create().texOffs(60, 76).addBox(0f, 0f, 0f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(1f, 3.5f, 7f, 0f, 0f, 0f))
        root.addOrReplaceChild("tube3",
            CubeListBuilder.create().texOffs(60, 76).addBox(0f, 0f, 0f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(1f, 2.5f, 7.5f, 0f, 0f, 0f))
        root.addOrReplaceChild("tube4",
            CubeListBuilder.create().texOffs(60, 76).addBox(0f, 0f, 0f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(1f, 1.5f, 7.5f, 0f, 0f, 0f))
        root.addOrReplaceChild("tube5",
            CubeListBuilder.create().texOffs(60, 76).addBox(0f, 0f, 0f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(1f, 0.5f, 7.5f, 0f, 0f, 0f))
        root.addOrReplaceChild("tube6",
            CubeListBuilder.create().texOffs(60, 76).addBox(0f, 0f, 0f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(1f, -0.5f, 7f, 0f, 0f, 0f))
        root.addOrReplaceChild("tube7",
            CubeListBuilder.create().texOffs(60, 76).addBox(0f, 0f, 0f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(1f, -1.5f, 6f, 0f, 0f, 0f))
        root.addOrReplaceChild("tube8",
            CubeListBuilder.create().texOffs(60, 76).addBox(0f, 0f, 0f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(1f, -2.5f, 5f, 0f, 0f, 0f))
        root.addOrReplaceChild("tube9",
            CubeListBuilder.create().texOffs(60, 76).addBox(0f, 0f, 0f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(1f, -3f, 4f, 0f, 0f, 0f))
        root.addOrReplaceChild("tube10",
            CubeListBuilder.create().texOffs(60, 76).addBox(0f, 0f, 0f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-2f, 4.5f, 6f, 0f, 0f, 0f))
        root.addOrReplaceChild("tube11",
            CubeListBuilder.create().texOffs(60, 76).addBox(0f, 0f, 0f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-2f, 3.5f, 7f, 0f, 0f, 0f))
        root.addOrReplaceChild("tube12",
            CubeListBuilder.create().texOffs(60, 76).addBox(0f, 0f, 0f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-2f, 2.5f, 7.5f, 0f, 0f, 0f))
        root.addOrReplaceChild("tube13",
            CubeListBuilder.create().texOffs(60, 76).addBox(0f, 0f, 0f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-2f, 1.5f, 7.5f, 0f, 0f, 0f))
        root.addOrReplaceChild("tube14",
            CubeListBuilder.create().texOffs(60, 76).addBox(0f, 0f, 0f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-2f, 0.5f, 7.5f, 0f, 0f, 0f))
        root.addOrReplaceChild("tube15",
            CubeListBuilder.create().texOffs(60, 76).addBox(0f, 0f, 0f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-2f, -0.5f, 7f, 0f, 0f, 0f))
        root.addOrReplaceChild("tube16",
            CubeListBuilder.create().texOffs(60, 76).addBox(0f, 0f, 0f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-2f, -1.5f, 6f, 0f, 0f, 0f))
        root.addOrReplaceChild("tube17",
            CubeListBuilder.create().texOffs(60, 76).addBox(0f, 0f, 0f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-2f, -2.5f, 5f, 0f, 0f, 0f))
        root.addOrReplaceChild("tube18",
            CubeListBuilder.create().texOffs(60, 76).addBox(0f, 0f, 0f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-2f, -3f, 4f, 0f, 0f, 0f))
        return LayerDefinition.create(mesh, 64, 128)
    }

    fun sludgeling(inflate: Float = 0f): LayerDefinition {
        val mesh = MeshDefinition()
        val root = mesh.root
        root.addOrReplaceChild("tail4",
            CubeListBuilder.create().texOffs(0, 0).addBox(-0.5f, 0.3f, 4.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(0f, 23.5f, -2f, 0f, 0f, 0f))
        root.addOrReplaceChild("body",
            CubeListBuilder.create().texOffs(4, 0).addBox(-1f, -0.5f, -1.5f, 2f, 1f, 3f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(0f, 23.5f, -2f, 0f, 0f, 0f))
        root.addOrReplaceChild("tail1",
            CubeListBuilder.create().texOffs(0, 0).addBox(-0.5f, -0.3f, 1.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(0f, 23.5f, -2f, 0f, 0f, 0f))
        root.addOrReplaceChild("tail2",
            CubeListBuilder.create().texOffs(0, 0).addBox(-0.5f, -0.1f, 2.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(0f, 23.5f, -2f, 0f, 0f, 0f))
        root.addOrReplaceChild("tail3",
            CubeListBuilder.create().texOffs(0, 0).addBox(-0.5f, 0.1f, 3.5f, 1f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(0f, 23.5f, -2f, 0f, 0f, 0f))
        return LayerDefinition.create(mesh, 64, 32)
    }

    fun juicer(inflate: Float = 0f): LayerDefinition {
        val mesh = MeshDefinition()
        val root = mesh.root
        root.addOrReplaceChild("body1",
            CubeListBuilder.create().texOffs(24, 22).addBox(-3f, -1f, -4f, 6f, 2f, 8f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0f, 0f))
        root.addOrReplaceChild("body2",
            CubeListBuilder.create().texOffs(0, 22).addBox(-2.5f, -1.5f, -3.5f, 5f, 3f, 7f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0f, 0f))
        root.addOrReplaceChild("head",
            CubeListBuilder.create().texOffs(52, 0).addBox(-1.5f, -1.5f, -1.5f, 3f, 3f, 3f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(0f, -1f, -4f, -0.3717861f, 0f, 0f))
        val legRightFront1 = root.addOrReplaceChild("legRightFront1",
            CubeListBuilder.create().texOffs(44, 0).addBox(0f, -0.5f, -0.5f, 3f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-2.5f, 0f, -3f, 0f, 2.453788f, 1.115358f))
        legRightFront1.addOrReplaceChild("legRightFront2",
            CubeListBuilder.create().texOffs(30, 0).addBox(0f, -0.5f, -0.5f, 6f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-1f, -3f, -1f, 0f, 0.371786f, -1.9704661f))
        val legLeftFront1 = root.addOrReplaceChild("legLeftFront1",
            CubeListBuilder.create().texOffs(44, 0).addBox(0f, -0.5f, -0.5f, 3f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(2.5f, 0f, -3f, 0f, 0.7807508f, -1.115358f))
        legLeftFront1.addOrReplaceChild("legLeftFront2",
            CubeListBuilder.create().texOffs(30, 0).addBox(0f, -0.5f, -0.5f, 6f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(1f, -3f, -1f, 0f, -0.0743572f, 1.9704661f))
        val legRightMidFront1 = root.addOrReplaceChild("legRightMidFront1",
            CubeListBuilder.create().texOffs(44, 0).addBox(0f, -0.5f, -0.5f, 3f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-2.5f, 0f, -1f, 0f, 2.93711f, 1.115358f))
        legRightMidFront1.addOrReplaceChild("legRightMidFront2",
            CubeListBuilder.create().texOffs(30, 0).addBox(0f, -0.5f, -0.5f, 6f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-1f, -3f, 0f, 0f, 0.074357f, -1.9704661f))
        val legLeftMidFront1 = root.addOrReplaceChild("legLeftMidFront1",
            CubeListBuilder.create().texOffs(44, 0).addBox(0f, -0.5f, -0.5f, 3f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(2.5f, 0f, -1f, 0f, 0.1858931f, -1.115358f))
        legLeftMidFront1.addOrReplaceChild("legLeftMidFront2",
            CubeListBuilder.create().texOffs(30, 0).addBox(0f, -0.5f, -0.5f, 6f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(1f, -3f, 0f, 0f, 0.1487144f, 1.9704661f))
        val legRightMidBack1 = root.addOrReplaceChild("legRightMidBack1",
            CubeListBuilder.create().texOffs(44, 0).addBox(0f, -0.5f, -0.5f, 3f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-2.5f, 0f, 1f, 0f, -3.030057f, 1.115358f))
        legRightMidBack1.addOrReplaceChild("legRightMidBack2",
            CubeListBuilder.create().texOffs(30, 0).addBox(0f, -0.5f, -0.5f, 6f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-1f, -3f, 0f, 0f, 0.055768f, -1.9704661f))
        val legLeftMidBack1 = root.addOrReplaceChild("legLeftMidBack1",
            CubeListBuilder.create().texOffs(44, 0).addBox(0f, -0.5f, -0.5f, 3f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(2.5f, 0f, 1f, 0f, -0.0371786f, -1.115358f))
        legLeftMidBack1.addOrReplaceChild("legLeftMidBack2",
            CubeListBuilder.create().texOffs(30, 0).addBox(0f, -0.5f, -0.5f, 6f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(1f, -3f, 0f, 0f, -0.1115358f, 1.9704661f))
        val legRightBack1 = root.addOrReplaceChild("legRightBack1",
            CubeListBuilder.create().texOffs(44, 0).addBox(0f, -0.5f, -0.5f, 3f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-2.5f, 0f, 3f, 0f, -2.658271f, 1.115358f))
        legRightBack1.addOrReplaceChild("legRightBack2",
            CubeListBuilder.create().texOffs(30, 0).addBox(0f, -0.5f, -0.5f, 6f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(-1f, -3f, 1f, 0f, -0.130125f, -1.9704661f))
        val legLeftBack1 = root.addOrReplaceChild("legLeftBack1",
            CubeListBuilder.create().texOffs(44, 0).addBox(0f, -0.5f, -0.5f, 3f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(2.5f, 0f, 3f, 0f, -0.3346075f, -1.115358f))
        legLeftBack1.addOrReplaceChild("legLeftBack2",
            CubeListBuilder.create().texOffs(30, 0).addBox(0f, -0.5f, -0.5f, 6f, 1f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(1f, -3f, 0f, 0f, -0.1858931f, 1.9704661f))
        root.addOrReplaceChild("back",
            CubeListBuilder.create().texOffs(0, 16).addBox(-1.5f, -0.5f, -2.5f, 3f, 1f, 5f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(0f, -1.5f, 0f, 0f, 0f, 0f))
        val tail0 = root.addOrReplaceChild("tail0",
            CubeListBuilder.create().texOffs(42, 17).addBox(-0.5f, -0.5f, 0f, 1f, 1f, 4f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(0f, -2f, 0f, 0.5205006f, 0f, 0f))
        val tail1 = tail0.addOrReplaceChild("tail1",
            CubeListBuilder.create().texOffs(42, 12).addBox(-0.5f, 0f, 0f, 1f, 1f, 4f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(0f, -1f, 3f, 2.1389064f, 0f, 0f))
        tail1.addOrReplaceChild("stinger",
            CubeListBuilder.create().texOffs(48, 9).addBox(-0.5f, -1f, -0.5f, 1f, 2f, 1f, CubeDeformation(inflate)),
            PartPose.offsetAndRotation(0f, -2.2f, -4.133333f, -1.172263f, 0f, 0f))
        return LayerDefinition.create(mesh, 64, 32)
    }

    private fun witchMesh(): MeshDefinition {
        val mesh = VillagerModel.createBodyModel()
        val head = mesh.root.addOrReplaceChild("head",
            CubeListBuilder.create().texOffs(0, 0).addBox(-4f, -10f, -4f, 8f, 10f, 8f), PartPose.ZERO)
        val hat = head.addOrReplaceChild("hat",
            CubeListBuilder.create().texOffs(0, 64).addBox(0f, 0f, 0f, 10f, 2f, 10f), PartPose.offset(-5f, -10.03125f, -5f))
        hat.addOrReplaceChild("hat_rim", CubeListBuilder.create(), PartPose.ZERO)
        val hat2 = hat.addOrReplaceChild("hat2",
            CubeListBuilder.create().texOffs(0, 76).addBox(0f, 0f, 0f, 7f, 4f, 7f), PartPose.offsetAndRotation(1.75f, -4f, 2f, -0.05235988f, 0f, 0.02617994f))
        val hat3 = hat2.addOrReplaceChild("hat3",
            CubeListBuilder.create().texOffs(0, 87).addBox(0f, 0f, 0f, 4f, 4f, 4f), PartPose.offsetAndRotation(1.75f, -4f, 2f, -0.10471976f, 0f, 0.05235988f))
        hat3.addOrReplaceChild("hat4",
            CubeListBuilder.create().texOffs(0, 95).addBox(0f, 0f, 0f, 1f, 2f, 1f, CubeDeformation(0.25f)), PartPose.offsetAndRotation(1.75f, -2f, 2f,
                -0.20943952f, 0f, 0.10471976f))
        head.getChild("nose").addOrReplaceChild("mole",
            CubeListBuilder.create().texOffs(0, 0).addBox(0f, 3f, -6.75f, 1f, 1f, 1f, CubeDeformation(-0.25f)), PartPose.offset(0f, -2f, 0f))
        return mesh
    }
}
