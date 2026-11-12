package host.bisquit.foundation.rocket.client

import host.bisquit.foundation.Foundation
import net.minecraft.client.model.geom.ModelLayerLocation
import net.minecraft.client.model.geom.PartPose
import net.minecraft.client.model.geom.builders.CubeListBuilder
import net.minecraft.client.model.geom.builders.LayerDefinition
import net.minecraft.client.model.geom.builders.MeshDefinition

/** The 1.12 tier 1 rocket entity's box model (ModelRocketTier1); its OBJ model was only the item's. */
internal object Tier1RocketModel {
    val LAYER = ModelLayerLocation(Foundation.id("rocket_t1"), "main")
    val TEXTURE = Foundation.id("textures/model/rocket_t1.png")

    fun create(): LayerDefinition {
        val mesh = MeshDefinition()
        mesh.root.apply {
            addOrReplaceChild("insideRoof", CubeListBuilder.create().texOffs(0, 59).addBox(-9f, -45f, -9f, 18f, 1f, 18f), PartPose.offset(0f, 23f, 0f))
            addOrReplaceChild("rocketBase1", CubeListBuilder.create().texOffs(0, 0).addBox(-7f, -1f, -7f, 14f, 1f, 14f), PartPose.offset(0f, 24f, 0f))
            addOrReplaceChild("rocketBase2", CubeListBuilder.create().texOffs(0, 15).addBox(-6f, -2f, -6f, 12f, 1f, 12f), PartPose.offset(0f, 24f, 0f))
            addOrReplaceChild("tip", CubeListBuilder.create().texOffs(248, 144).addBox(-1f, -76f, -1f, 2f, 18f, 2f), PartPose.offset(0f, 24f, 0f))
            addOrReplaceChild("wing4d", CubeListBuilder.create().texOffs(66, 0).addBox(11f, -14f, -1f, 2f, 8f, 2f), PartPose.offset(0f, 24f, 0f))
            addOrReplaceChild("wing4c", CubeListBuilder.create().texOffs(66, 0).addBox(13f, -12f, -1f, 2f, 8f, 2f), PartPose.offset(0f, 24f, 0f))
            addOrReplaceChild("wing4e", CubeListBuilder.create().texOffs(66, 0).addBox(9.1f, -15f, -1f, 2f, 8f, 2f), PartPose.offset(0f, 24f, 0f))
            addOrReplaceChild("wing4b", CubeListBuilder.create().texOffs(66, 0).addBox(15f, -9f, -1f, 2f, 8f, 2f), PartPose.offset(0f, 24f, 0f))
            addOrReplaceChild("wing4a", CubeListBuilder.create().texOffs(74, 0).addBox(17f, -14f, -1f, 1f, 15f, 2f), PartPose.offset(0f, 24f, 0f))
            addOrReplaceChild("wing1a", CubeListBuilder.create().texOffs(60, 0).addBox(-1f, -14f, -18f, 2f, 15f, 1f), PartPose.offset(0f, 24f, 0f))
            addOrReplaceChild("wing1b", CubeListBuilder.create().texOffs(66, 0).addBox(-1f, -9f, -17f, 2f, 8f, 2f), PartPose.offset(0f, 24f, 0f))
            addOrReplaceChild("wing1c", CubeListBuilder.create().texOffs(66, 0).addBox(-1f, -12f, -15f, 2f, 8f, 2f), PartPose.offset(0f, 24f, 0f))
            addOrReplaceChild("wing1e", CubeListBuilder.create().texOffs(66, 0).addBox(-1f, -15f, -11.1f, 2f, 8f, 2f), PartPose.offset(0f, 24f, 0f))
            addOrReplaceChild("wing1d", CubeListBuilder.create().texOffs(66, 0).addBox(-1f, -14f, -13f, 2f, 8f, 2f), PartPose.offset(0f, 24f, 0f))
            addOrReplaceChild("wing2e", CubeListBuilder.create().texOffs(66, 0).addBox(-11.1f, -15f, -1f, 2f, 8f, 2f), PartPose.offset(0f, 24f, 0f))
            addOrReplaceChild("wing2d", CubeListBuilder.create().texOffs(66, 0).addBox(-13f, -14f, -1f, 2f, 8f, 2f), PartPose.offset(0f, 24f, 0f))
            addOrReplaceChild("wing2c", CubeListBuilder.create().texOffs(66, 0).addBox(-15f, -12f, -1f, 2f, 8f, 2f), PartPose.offset(0f, 24f, 0f))
            addOrReplaceChild("wing2b", CubeListBuilder.create().texOffs(66, 0).addBox(-17f, -9f, -1f, 2f, 8f, 2f), PartPose.offset(0f, 24f, 0f))
            addOrReplaceChild("wing2a", CubeListBuilder.create().texOffs(74, 0).addBox(-18f, -14f, -1f, 1f, 15f, 2f), PartPose.offset(0f, 24f, 0f))
            addOrReplaceChild("wing3e", CubeListBuilder.create().texOffs(66, 0).addBox(-1f, -15f, 9.1f, 2f, 8f, 2f), PartPose.offset(0f, 24f, 0f))
            addOrReplaceChild("wing3d", CubeListBuilder.create().texOffs(66, 0).addBox(-1f, -14f, 11f, 2f, 8f, 2f), PartPose.offset(0f, 24f, 0f))
            addOrReplaceChild("wing3c", CubeListBuilder.create().texOffs(66, 0).addBox(-1f, -12f, 13f, 2f, 8f, 2f), PartPose.offset(0f, 24f, 0f))
            addOrReplaceChild("wing3b", CubeListBuilder.create().texOffs(66, 0).addBox(-1f, -9f, 15f, 2f, 8f, 2f), PartPose.offset(0f, 24f, 0f))
            addOrReplaceChild("wing3a", CubeListBuilder.create().texOffs(60, 0).addBox(-1f, -14f, 17f, 2f, 15f, 1f), PartPose.offset(0f, 24f, 0f))
            addOrReplaceChild("top1", CubeListBuilder.create().texOffs(192, 60).addBox(-8f, -48f, -8f, 16f, 2f, 16f), PartPose.offset(0f, 24f, 0f))
            addOrReplaceChild("top2", CubeListBuilder.create().texOffs(200, 78).addBox(-7f, -50f, -7f, 14f, 2f, 14f), PartPose.offset(0f, 24f, 0f))
            addOrReplaceChild("top3", CubeListBuilder.create().texOffs(208, 94).addBox(-6f, -52f, -6f, 12f, 2f, 12f), PartPose.offset(0f, 24f, 0f))
            addOrReplaceChild("top4", CubeListBuilder.create().texOffs(216, 108).addBox(-5f, -54f, -5f, 10f, 2f, 10f), PartPose.offset(0f, 24f, 0f))
            addOrReplaceChild("top5", CubeListBuilder.create().texOffs(224, 120).addBox(-4f, -56f, -4f, 8f, 2f, 8f), PartPose.offset(0f, 24f, 0f))
            addOrReplaceChild("top6", CubeListBuilder.create().texOffs(232, 130).addBox(-3f, -58f, -3f, 6f, 2f, 6f), PartPose.offset(0f, 24f, 0f))
            addOrReplaceChild("top7", CubeListBuilder.create().texOffs(240, 138).addBox(-2f, -60f, -2f, 4f, 2f, 4f), PartPose.offset(0f, 24f, 0f))
            addOrReplaceChild("insideBottom", CubeListBuilder.create().texOffs(85, 18).addBox(-3.9f, -22f, -8.9f, 8f, 17f, 1f), PartPose.offset(0f, 24f, 0f))
            addOrReplaceChild("insideLeft", CubeListBuilder.create().texOffs(103, 0).addBox(3.9f, -46f, -8.9f, 5f, 41f, 1f), PartPose.offset(0f, 24f, 0f))
            addOrReplaceChild("insidetop", CubeListBuilder.create().texOffs(85, 0).addBox(-3.9f, -46f, -8.9f, 8f, 17f, 1f), PartPose.offset(0f, 24f, 0f))
            addOrReplaceChild("rocketBase3", CubeListBuilder.create().texOffs(0, 28).addBox(-5f, -4f, -5f, 10f, 2f, 10f), PartPose.offset(0f, 24f, 0f))
            addOrReplaceChild("insideRight", CubeListBuilder.create().texOffs(103, 42).addBox(-8.9f, -46f, -8.9f, 5f, 41f, 1f), PartPose.offset(0f, 24f, 0f))
            addOrReplaceChild("insideSideLeft", CubeListBuilder.create().texOffs(119, 57).addBox(8.1f, -46f, -7.9f, 1f, 41f, 17f), PartPose.offset(0f, 24f, 0f))
            addOrReplaceChild("insideSideRight", CubeListBuilder.create().texOffs(120, 0).addBox(-8.9f, -46f, -7.9f, 1f, 41f, 16f),
                PartPose.offset(0f, 24f, 0f))
            addOrReplaceChild("insideSideBack", CubeListBuilder.create().texOffs(120, 114).addBox(-8.9f, -46f, 8.1f, 17f, 41f, 1f),
                PartPose.offset(0f, 24f, 0f))
            addOrReplaceChild("insideFloor", CubeListBuilder.create().texOffs(0, 40).addBox(-9f, -4f, -9f, 18f, 1f, 18f), PartPose.offset(0f, 23f, 0f))        }
        return LayerDefinition.create(mesh, 256, 256)
    }
}
