package host.bisquit.foundation.gadget.client

import net.minecraft.client.model.geom.PartPose
import net.minecraft.client.model.geom.builders.CubeListBuilder
import net.minecraft.client.model.geom.builders.LayerDefinition
import net.minecraft.client.model.geom.builders.MeshDefinition

internal object GadgetModels {
    fun flag(): LayerDefinition {
        val mesh = MeshDefinition()
        mesh.root.addOrReplaceChild("base", CubeListBuilder.create().texOffs(4, 0).mirror()
            .addBox(-1.5f, 0f, -1.5f, 3f, 1f, 3f), PartPose.offset(0f, 23f, 0f))
        mesh.root.addOrReplaceChild("pole", CubeListBuilder.create().texOffs(0, 0).mirror()
            .addBox(-0.5f, -40f, -0.5f, 1f, 40f, 1f), PartPose.offset(0f, 23f, 0f))
        return LayerDefinition.create(mesh, 128, 64)
    }

    fun meteor(): LayerDefinition {
        val mesh = MeshDefinition()
        mesh.root.addOrReplaceChild("box0", CubeListBuilder.create().addBox(0f, 0f, 0f, 1f, 8f, 6f), PartPose.offset(4f, 0f, -5f))
        mesh.root.addOrReplaceChild("box1", CubeListBuilder.create().addBox(0f, 0f, 0f, 5f, 8f, 1f), PartPose.offset(-3f, 1f, -7f))
        mesh.root.addOrReplaceChild("box2", CubeListBuilder.create().addBox(0f, 0f, 0f, 1f, 8f, 6f), PartPose.offset(-6f, -1f, -5f))
        mesh.root.addOrReplaceChild("box3", CubeListBuilder.create().addBox(0f, 0f, 0f, 6f, 1f, 5f), PartPose.offset(-3f, -3f, -4f))
        mesh.root.addOrReplaceChild("box4", CubeListBuilder.create().addBox(0f, 0f, 0f, 5f, 8f, 1f), PartPose.offset(-3f, 0f, 3f))
        mesh.root.addOrReplaceChild("box5", CubeListBuilder.create().addBox(0f, 0f, 0f, 9f, 12f, 9f), PartPose.offset(-5f, -2f, -6f))
        return LayerDefinition.create(mesh, 16, 16)
    }
}
