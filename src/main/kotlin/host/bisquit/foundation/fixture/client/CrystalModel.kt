package host.bisquit.foundation.fixture.client

import net.minecraft.client.model.geom.ModelPart
import net.minecraft.client.model.geom.PartPose
import net.minecraft.client.model.geom.builders.CubeListBuilder
import net.minecraft.client.model.geom.builders.LayerDefinition
import net.minecraft.client.model.geom.builders.MeshDefinition

internal object CrystalModel {
    fun create(): ModelPart {
        val mesh = MeshDefinition()
        val root = mesh.root
        root.addOrReplaceChild(
            "Shape1",
            CubeListBuilder.create().texOffs(33, 0).mirror().addBox(0.0f, -16.0f, 0.0f, 4.0f, 16.0f, 4.0f),
            PartPose.offsetAndRotation(-2.0f, 24.0f, -1.0f, 0.2496131f, -0.2792527f, 0.122173f),
        )
        root.addOrReplaceChild(
            "Shape2",
            CubeListBuilder.create().texOffs(0, 0).mirror().addBox(0.0f, -7.0f, 0.0f, 1.0f, 7.0f, 1.0f),
            PartPose.offsetAndRotation(0.0f, 24.0f, 3.0f, -0.1858931f, 0.3141593f, 0.0698132f),
        )
        root.addOrReplaceChild(
            "Shape3",
            CubeListBuilder.create().texOffs(0, 0).mirror().addBox(0.0f, -7.0f, 0.0f, 2.0f, 7.0f, 2.0f),
            PartPose.offsetAndRotation(-2.0f, 24.0f, 3.0f, -0.122173f, 0.1570796f, -0.2094395f),
        )
        root.addOrReplaceChild(
            "Shape5",
            CubeListBuilder.create().texOffs(0, 0).mirror().addBox(0.0f, -5.0f, 0.0f, 2.0f, 5.0f, 2.0f),
            PartPose.offsetAndRotation(0.0f, 24.0f, 0.0f, -0.4833219f, 2.044824f, -0.0371786f),
        )
        root.addOrReplaceChild(
            "Shape6",
            CubeListBuilder.create().texOffs(0, 0).mirror().addBox(0.0f, -9.0f, 0.0f, 2.0f, 9.0f, 2.0f),
            PartPose.offsetAndRotation(-2.0f, 24.0f, 3.0f, -0.0607251f, 3.141593f, 0.2997009f),
        )
        root.addOrReplaceChild(
            "Shape7",
            CubeListBuilder.create().texOffs(0, 0).mirror().addBox(0.0f, -4.0f, 0.0f, 3.0f, 4.0f, 3.0f),
            PartPose.offsetAndRotation(-2.0f, 24.0f, 1.0f, 0.0f, 2.700407f, 0.1396263f),
        )
        root.addOrReplaceChild(
            "Shape8",
            CubeListBuilder.create().texOffs(0, 0).mirror().addBox(0.0f, -6.0f, 0.0f, 1.0f, 6.0f, 1.0f),
            PartPose.offsetAndRotation(-1.0f, 24.0f, -2.0f, 0.2443461f, 0.2792527f, 0.1919862f),
        )
        root.addOrReplaceChild(
            "Shape9",
            CubeListBuilder.create().texOffs(0, 0).mirror().addBox(0.0f, -9.0f, 0.0f, 1.0f, 9.0f, 1.0f),
            PartPose.offsetAndRotation(1.0f, 24.0f, 1.0f, 0.0f, 0.2094395f, 0.3665191f),
        )
        root.addOrReplaceChild(
            "Shape10",
            CubeListBuilder.create().texOffs(0, 0).mirror().addBox(-1.0f, -5.0f, 0.0f, 1.0f, 5.0f, 1.0f),
            PartPose.offsetAndRotation(2.0f, 24.0f, 0.0f, 0.0f, 0.4537856f, 0.7679449f),
        )
        root.addOrReplaceChild(
            "Shape11",
            CubeListBuilder.create().texOffs(0, 0).mirror().addBox(0.0f, -6.0f, 0.0f, 1.0f, 6.0f, 1.0f),
            PartPose.offsetAndRotation(-3.0f, 24.0f, 3.0f, -0.1919862f, 0.0f, -0.3316126f),
        )
        root.addOrReplaceChild(
            "Shape12",
            CubeListBuilder.create().texOffs(0, 0).mirror().addBox(0.0f, -2.0f, 0.0f, 2.0f, 2.0f, 2.0f),
            PartPose.offsetAndRotation(1.6f, 24.0f, 1.0f, 0.122173f, 0.122173f, 0.4712389f),
        )
        root.addOrReplaceChild(
            "Shape13",
            CubeListBuilder.create().texOffs(0, 0).mirror().addBox(0.0f, -3.0f, 0.0f, 1.0f, 3.0f, 1.0f),
            PartPose.offsetAndRotation(1.0f, 24.0f, 1.8f, -0.4886922f, 0.1047198f, 0.1919862f),
        )
        root.addOrReplaceChild(
            "Shape14",
            CubeListBuilder.create().texOffs(0, 0).mirror().addBox(-1.0f, -3.0f, -1.0f, 1.0f, 3.0f, 1.0f),
            PartPose.offsetAndRotation(-0.5f, 24.0f, -2.0f, 0.8028515f, -0.1396263f, -0.0174533f),
        )
        root.addOrReplaceChild(
            "Shape15",
            CubeListBuilder.create().texOffs(0, 0).mirror().addBox(0.0f, -7.0f, 0.0f, 1.0f, 7.0f, 1.0f),
            PartPose.offsetAndRotation(-3.0f, 24.0f, 0.0f, 0.0f, -0.3839724f, -0.2974289f),
        )
        return LayerDefinition.create(mesh, 64, 32).bakeRoot()
    }
}
