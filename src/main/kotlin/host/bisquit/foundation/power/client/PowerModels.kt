package host.bisquit.foundation.power.client

import net.minecraft.client.model.geom.ModelPart
import net.minecraft.client.model.geom.PartPose
import net.minecraft.client.model.geom.builders.CubeListBuilder
import net.minecraft.client.model.geom.builders.LayerDefinition
import net.minecraft.client.model.geom.builders.MeshDefinition

internal object PowerModels {
    fun solar(): ModelPart {
        val mesh = MeshDefinition()
        val root = mesh.root
        val panel = root.addOrReplaceChild("panel", CubeListBuilder.create(), PartPose.ZERO)
        panel.addOrReplaceChild("panelMain", CubeListBuilder.create().texOffs(0, 0).mirror().addBox(-23f, -0.5f, -23f, 46f, 1f, 46f),
            PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0f, 0f))
        panel.addOrReplaceChild("sideHorizontal0", CubeListBuilder.create().texOffs(0, 48).mirror().addBox(-24f, -1.111f, -23f, 1f, 1f, 46f),
            PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0f, 0f))
        panel.addOrReplaceChild("sideVertical0", CubeListBuilder.create().texOffs(94, 48).mirror().addBox(-24f, -1.1f, 23f, 48f, 1f, 1f),
            PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0f, 0f))
        panel.addOrReplaceChild("sideVertical2", CubeListBuilder.create().texOffs(94, 48).mirror().addBox(-24f, -1.1f, -24f, 48f, 1f, 1f),
            PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0f, 0f))
        panel.addOrReplaceChild("sideVertical1", CubeListBuilder.create().texOffs(94, 48).mirror().addBox(-24f, -1.1f, -0.5f, 48f, 1f, 1f),
            PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0f, 0f))
        panel.addOrReplaceChild("sideHorizontal1", CubeListBuilder.create().texOffs(0, 48).mirror().addBox(-9f, -1.111f, -23f, 1f, 1f, 46f),
            PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0f, 0f))
        panel.addOrReplaceChild("sideHorizontal3", CubeListBuilder.create().texOffs(0, 48).mirror().addBox(23f, -1.111f, -23f, 1f, 1f, 46f),
            PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0f, 0f))
        panel.addOrReplaceChild("sideHorizontal2", CubeListBuilder.create().texOffs(0, 48).mirror().addBox(8f, -1.111f, -23f, 1f, 1f, 46f),
            PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0f, 0f))
        root.addOrReplaceChild("pole", CubeListBuilder.create().texOffs(94, 50).mirror().addBox(-1.5f, 0.0f, -1.5f, 3f, 24f, 3f),
            PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0f, 0f))
        return LayerDefinition.create(mesh, 256, 128).bakeRoot()
    }

    fun solarWind(): ModelPart {
        val mesh = MeshDefinition()
        val root = mesh.root
        val panel = root.addOrReplaceChild("panel", CubeListBuilder.create(), PartPose.ZERO)
        panel.addOrReplaceChild("c4L", CubeListBuilder.create().texOffs(0, 0).addBox(-4.0f, -0.99f, -6.0f, 8f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, -1.5707963267948966f, 0.0f))
        panel.addOrReplaceChild("c15L", CubeListBuilder.create().texOffs(0, 0).addBox(-15.0f, -0.99f, -17.0f, 30f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, -1.5707963267948966f, 0.0f))
        panel.addOrReplaceChild("d7P", CubeListBuilder.create().texOffs(0, 0).addBox(-7.0f, -0.99f, -9.0f, 14f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.141592653589793f, 0.0f))
        panel.addOrReplaceChild("d3P", CubeListBuilder.create().texOffs(0, 0).addBox(-3.0f, -0.99f, -5.0f, 6f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.141592653589793f, 0.0f))
        panel.addOrReplaceChild("d9P", CubeListBuilder.create().texOffs(0, 0).addBox(-9.0f, -0.99f, -11.0f, 18f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.141592653589793f, 0.0f))
        panel.addOrReplaceChild("d18P", CubeListBuilder.create().texOffs(0, 0).addBox(-18.0f, -0.99f, -20.0f, 36f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.141592653589793f, 0.0f))
        panel.addOrReplaceChild("c3L", CubeListBuilder.create().texOffs(0, 0).addBox(-3.0f, -0.99f, -5.0f, 6f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, -1.5707963267948966f, 0.0f))
        panel.addOrReplaceChild("a11F", CubeListBuilder.create().texOffs(0, 0).addBox(-11.0f, -0.99f, -13.0f, 22f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0f, 0f, 0f))
        panel.addOrReplaceChild("b6R", CubeListBuilder.create().texOffs(0, 0).addBox(-6.0f, -0.99f, -8.0f, 12f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.5707963267948966f, 0.0f))
        panel.addOrReplaceChild("b14R", CubeListBuilder.create().texOffs(0, 0).addBox(-14.0f, -0.99f, -16.0f, 28f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.5707963267948966f, 0.0f))
        panel.addOrReplaceChild("a15F", CubeListBuilder.create().texOffs(0, 0).addBox(-15.0f, -0.99f, -17.0f, 30f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0f, 0f, 0f))
        panel.addOrReplaceChild("FrameBack", CubeListBuilder.create().texOffs(0, 6).addBox(-24.0f, -1.0f, 23.0f, 48f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0f, 0f, 0f))
        panel.addOrReplaceChild("b10R", CubeListBuilder.create().texOffs(0, 0).addBox(-10.0f, -0.99f, -12.0f, 20f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.5707963267948966f, 0.0f))
        panel.addOrReplaceChild("d8P", CubeListBuilder.create().texOffs(0, 0).addBox(-8.0f, -0.99f, -10.0f, 16f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.141592653589793f, 0.0f))
        panel.addOrReplaceChild("d20P", CubeListBuilder.create().texOffs(0, 0).addBox(-20.0f, -0.99f, -22.0f, 40f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.141592653589793f, 0.0f))
        panel.addOrReplaceChild("d15P", CubeListBuilder.create().texOffs(0, 0).addBox(-15.0f, -0.99f, -17.0f, 30f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.141592653589793f, 0.0f))
        panel.addOrReplaceChild("b12R", CubeListBuilder.create().texOffs(0, 0).addBox(-12.0f, -0.99f, -14.0f, 24f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.5707963267948966f, 0.0f))
        panel.addOrReplaceChild("d1P", CubeListBuilder.create().texOffs(0, 0).addBox(-1.0f, -0.99f, -3.0f, 2f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.141592653589793f, 0.0f))
        panel.addOrReplaceChild("FrameFL", CubeListBuilder.create().texOffs(0, 10).addBox(-0.25f, -0.5f, -0.5f, 34f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 8.0f, 0.0f, -0.24434609527920614f, 0.7539822368615504f, -0.3490658503988659f))
        panel.addOrReplaceChild("d17P", CubeListBuilder.create().texOffs(0, 0).addBox(-17.0f, -0.99f, -19.0f, 34f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.141592653589793f, 0.0f))
        panel.addOrReplaceChild("FrameBRFLB", CubeListBuilder.create().texOffs(0, 16).addBox(-32.0f, -1.0f, 0.5f, 64f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7853981633974483f, 0.0f))
        panel.addOrReplaceChild("a19F", CubeListBuilder.create().texOffs(0, 0).addBox(-19.0f, -0.99f, -21.0f, 38f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0f, 0f, 0f))
        panel.addOrReplaceChild("FrameFRBLB", CubeListBuilder.create().texOffs(0, 20).addBox(-32.0f, -1.0f, 0.5f, 64f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, -0.7853981633974483f, 0.0f))
        panel.addOrReplaceChild("b17R", CubeListBuilder.create().texOffs(0, 0).addBox(-17.0f, -0.99f, -19.0f, 34f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.5707963267948966f, 0.0f))
        panel.addOrReplaceChild("d4P", CubeListBuilder.create().texOffs(0, 0).addBox(-4.0f, -0.99f, -6.0f, 8f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.141592653589793f, 0.0f))
        panel.addOrReplaceChild("a9F", CubeListBuilder.create().texOffs(0, 0).addBox(-9.0f, -0.99f, -11.0f, 18f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0f, 0f, 0f))
        panel.addOrReplaceChild("a10F", CubeListBuilder.create().texOffs(0, 0).addBox(-10.0f, -0.99f, -12.0f, 20f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0f, 0f, 0f))
        panel.addOrReplaceChild("FrameBR", CubeListBuilder.create().texOffs(0, 14).addBox(-0.25f, -0.5f, -0.5f, 34f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 8.0f, 0.0f, -0.24434609527920614f, -2.3876104167282426f, 0.3490658503988659f))
        panel.addOrReplaceChild("b19R", CubeListBuilder.create().texOffs(0, 0).addBox(-19.0f, -0.99f, -21.0f, 38f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.5707963267948966f, 0.0f))
        panel.addOrReplaceChild("a16F", CubeListBuilder.create().texOffs(0, 0).addBox(-16.0f, -0.99f, -18.0f, 32f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0f, 0f, 0f))
        panel.addOrReplaceChild("b15R", CubeListBuilder.create().texOffs(0, 0).addBox(-15.0f, -0.99f, -17.0f, 30f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.5707963267948966f, 0.0f))
        panel.addOrReplaceChild("a17F", CubeListBuilder.create().texOffs(0, 0).addBox(-17.0f, -0.99f, -19.0f, 34f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0f, 0f, 0f))
        panel.addOrReplaceChild("FrameFR", CubeListBuilder.create().texOffs(0, 8).addBox(-0.25f, -0.5f, -0.5f, 34f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 8.0f, 0.0f, 0.24434609527920614f, 2.3876104167282426f, 0.3490658503988659f))
        panel.addOrReplaceChild("b2R", CubeListBuilder.create().texOffs(0, 0).addBox(-2.0f, -0.99f, -4.0f, 4f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.5707963267948966f, 0.0f))
        panel.addOrReplaceChild("c5L", CubeListBuilder.create().texOffs(0, 0).addBox(-5.0f, -0.99f, -7.0f, 10f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, -1.5707963267948966f, 0.0f))
        panel.addOrReplaceChild("b13R", CubeListBuilder.create().texOffs(0, 0).addBox(-13.0f, -0.99f, -15.0f, 26f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.5707963267948966f, 0.0f))
        panel.addOrReplaceChild("d13P", CubeListBuilder.create().texOffs(0, 0).addBox(-13.0f, -0.99f, -15.0f, 26f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.141592653589793f, 0.0f))
        panel.addOrReplaceChild("a5F", CubeListBuilder.create().texOffs(0, 0).addBox(-5.0f, -0.99f, -7.0f, 10f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0f, 0f, 0f))
        panel.addOrReplaceChild("d12P", CubeListBuilder.create().texOffs(0, 0).addBox(-12.0f, -0.99f, -14.0f, 24f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.141592653589793f, 0.0f))
        panel.addOrReplaceChild("b4R", CubeListBuilder.create().texOffs(0, 0).addBox(-4.0f, -0.99f, -6.0f, 8f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.5707963267948966f, 0.0f))
        panel.addOrReplaceChild("d11P", CubeListBuilder.create().texOffs(0, 0).addBox(-11.0f, -0.99f, -13.0f, 22f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.141592653589793f, 0.0f))
        panel.addOrReplaceChild("c19L", CubeListBuilder.create().texOffs(0, 0).addBox(-19.0f, -0.99f, -21.0f, 38f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, -1.5707963267948966f, 0.0f))
        panel.addOrReplaceChild("c8L", CubeListBuilder.create().texOffs(0, 0).addBox(-8.0f, -0.99f, -10.0f, 16f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, -1.5707963267948966f, 0.0f))
        panel.addOrReplaceChild("a3F", CubeListBuilder.create().texOffs(0, 0).addBox(-3.0f, -0.99f, -5.0f, 6f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0f, 0f, 0f))
        panel.addOrReplaceChild("a0F", CubeListBuilder.create().texOffs(0, 0).addBox(-21.0f, -0.99f, -23.0f, 42f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0f, 0f, 0f))
        panel.addOrReplaceChild("c0L", CubeListBuilder.create().texOffs(0, 0).addBox(-21.0f, -0.99f, -23.0f, 42f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, -1.5707963267948966f, 0.0f))
        panel.addOrReplaceChild("d14P", CubeListBuilder.create().texOffs(0, 0).addBox(-14.0f, -0.99f, -16.0f, 28f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.141592653589793f, 0.0f))
        panel.addOrReplaceChild("FrameLeft", CubeListBuilder.create().texOffs(0, 4).addBox(-23.0f, -1.0f, -24.0f, 46f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, -1.5707963267948966f, 0.0f))
        panel.addOrReplaceChild("a6F", CubeListBuilder.create().texOffs(0, 0).addBox(-6.0f, -0.99f, -8.0f, 12f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0f, 0f, 0f))
        panel.addOrReplaceChild("b7R", CubeListBuilder.create().texOffs(0, 0).addBox(-7.0f, -0.99f, -9.0f, 14f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.5707963267948966f, 0.0f))
        panel.addOrReplaceChild("d19P", CubeListBuilder.create().texOffs(0, 0).addBox(-19.0f, -0.99f, -21.0f, 38f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.141592653589793f, 0.0f))
        panel.addOrReplaceChild("a7F", CubeListBuilder.create().texOffs(0, 0).addBox(-7.0f, -0.99f, -9.0f, 14f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0f, 0f, 0f))
        panel.addOrReplaceChild("c12L", CubeListBuilder.create().texOffs(0, 0).addBox(-12.0f, -0.99f, -14.0f, 24f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, -1.5707963267948966f, 0.0f))
        panel.addOrReplaceChild("d6P", CubeListBuilder.create().texOffs(0, 0).addBox(-6.0f, -0.99f, -8.0f, 12f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.141592653589793f, 0.0f))
        panel.addOrReplaceChild("b9R", CubeListBuilder.create().texOffs(0, 0).addBox(-9.0f, -0.99f, -11.0f, 18f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.5707963267948966f, 0.0f))
        panel.addOrReplaceChild("FrameBRFLF", CubeListBuilder.create().texOffs(0, 18).addBox(-32.0f, -1.0f, -1.5f, 64f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.7853981633974483f, 0.0f))
        panel.addOrReplaceChild("c11L", CubeListBuilder.create().texOffs(0, 0).addBox(-11.0f, -0.99f, -13.0f, 22f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, -1.5707963267948966f, 0.0f))
        panel.addOrReplaceChild("c10L", CubeListBuilder.create().texOffs(0, 0).addBox(-10.0f, -0.99f, -12.0f, 20f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, -1.5707963267948966f, 0.0f))
        panel.addOrReplaceChild("b11R", CubeListBuilder.create().texOffs(0, 0).addBox(-11.0f, -0.99f, -13.0f, 22f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.5707963267948966f, 0.0f))
        panel.addOrReplaceChild("b0R", CubeListBuilder.create().texOffs(0, 0).addBox(-21.0f, -0.99f, -23.0f, 42f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.5707963267948966f, 0.0f))
        panel.addOrReplaceChild("c7L", CubeListBuilder.create().texOffs(0, 0).addBox(-7.0f, -0.99f, -9.0f, 14f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, -1.5707963267948966f, 0.0f))
        panel.addOrReplaceChild("a13F", CubeListBuilder.create().texOffs(0, 0).addBox(-13.0f, -0.99f, -15.0f, 26f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0f, 0f, 0f))
        panel.addOrReplaceChild("a4F", CubeListBuilder.create().texOffs(0, 0).addBox(-4.0f, -0.99f, -6.0f, 8f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0f, 0f, 0f))
        panel.addOrReplaceChild("b8R", CubeListBuilder.create().texOffs(0, 0).addBox(-8.0f, -0.99f, -10.0f, 16f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.5707963267948966f, 0.0f))
        panel.addOrReplaceChild("c18L", CubeListBuilder.create().texOffs(0, 0).addBox(-18.0f, -0.99f, -20.0f, 36f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, -1.5707963267948966f, 0.0f))
        panel.addOrReplaceChild("d0P", CubeListBuilder.create().texOffs(0, 0).addBox(-21.0f, -0.99f, -23.0f, 42f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.141592653589793f, 0.0f))
        panel.addOrReplaceChild("FrameRight", CubeListBuilder.create().texOffs(0, 2).addBox(-23.0f, -1.0f, -24.0f, 46f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.5707963267948966f, 0.0f))
        panel.addOrReplaceChild("FrameFront", CubeListBuilder.create().texOffs(0, 24).addBox(-24.0f, -1.0f, -24.0f, 48f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0f, 0f, 0f))
        panel.addOrReplaceChild("FrameFRBLF", CubeListBuilder.create().texOffs(0, 22).addBox(-32.0f, -1.0f, -1.5f, 64f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, -0.7853981633974483f, 0.0f))
        panel.addOrReplaceChild("c20L", CubeListBuilder.create().texOffs(0, 0).addBox(-20.0f, -0.99f, -22.0f, 40f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, -1.5707963267948966f, 0.0f))
        panel.addOrReplaceChild("b16R", CubeListBuilder.create().texOffs(0, 0).addBox(-16.0f, -0.99f, -18.0f, 32f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.5707963267948966f, 0.0f))
        panel.addOrReplaceChild("d16P", CubeListBuilder.create().texOffs(0, 0).addBox(-16.0f, -0.99f, -18.0f, 32f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.141592653589793f, 0.0f))
        panel.addOrReplaceChild("a1F", CubeListBuilder.create().texOffs(0, 0).addBox(-1.0f, -0.99f, -3.0f, 2f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0f, 0f, 0f))
        panel.addOrReplaceChild("c13L", CubeListBuilder.create().texOffs(0, 0).addBox(-13.0f, -0.99f, -15.0f, 26f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, -1.5707963267948966f, 0.0f))
        panel.addOrReplaceChild("d10P", CubeListBuilder.create().texOffs(0, 0).addBox(-10.0f, -0.99f, -12.0f, 20f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.141592653589793f, 0.0f))
        panel.addOrReplaceChild("a2F", CubeListBuilder.create().texOffs(0, 0).addBox(-2.0f, -0.99f, -4.0f, 4f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0f, 0f, 0f))
        root.addOrReplaceChild("Pole", CubeListBuilder.create().texOffs(0, 26).addBox(-1.5f, -2.0f, -1.5f, 3f, 26f, 3f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0f, 0f, 0f))
        panel.addOrReplaceChild("a18F", CubeListBuilder.create().texOffs(0, 0).addBox(-18.0f, -0.99f, -20.0f, 36f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0f, 0f, 0f))
        panel.addOrReplaceChild("a8F", CubeListBuilder.create().texOffs(0, 0).addBox(-8.0f, -0.99f, -10.0f, 16f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0f, 0f, 0f))
        panel.addOrReplaceChild("d2P", CubeListBuilder.create().texOffs(0, 0).addBox(-2.0f, -0.99f, -4.0f, 4f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.141592653589793f, 0.0f))
        panel.addOrReplaceChild("c17L", CubeListBuilder.create().texOffs(0, 0).addBox(-17.0f, -0.99f, -19.0f, 34f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, -1.5707963267948966f, 0.0f))
        panel.addOrReplaceChild("a14F", CubeListBuilder.create().texOffs(0, 0).addBox(-14.0f, -0.99f, -16.0f, 28f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0f, 0f, 0f))
        panel.addOrReplaceChild("c16L", CubeListBuilder.create().texOffs(0, 0).addBox(-16.0f, -0.99f, -18.0f, 32f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, -1.5707963267948966f, 0.0f))
        panel.addOrReplaceChild("d5P", CubeListBuilder.create().texOffs(0, 0).addBox(-5.0f, -0.99f, -7.0f, 10f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 3.141592653589793f, 0.0f))
        panel.addOrReplaceChild("b20R", CubeListBuilder.create().texOffs(0, 0).addBox(-20.0f, -0.99f, -22.0f, 40f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.5707963267948966f, 0.0f))
        panel.addOrReplaceChild("a20F", CubeListBuilder.create().texOffs(0, 0).addBox(-20.0f, -0.99f, -22.0f, 40f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0f, 0f, 0f))
        panel.addOrReplaceChild("b5R", CubeListBuilder.create().texOffs(0, 0).addBox(-5.0f, -0.99f, -7.0f, 10f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.5707963267948966f, 0.0f))
        panel.addOrReplaceChild("b3R", CubeListBuilder.create().texOffs(0, 0).addBox(-3.0f, -0.99f, -5.0f, 6f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.5707963267948966f, 0.0f))
        panel.addOrReplaceChild("a12F", CubeListBuilder.create().texOffs(0, 0).addBox(-12.0f, -0.99f, -14.0f, 24f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0f, 0f, 0f))
        panel.addOrReplaceChild("b18R", CubeListBuilder.create().texOffs(0, 0).addBox(-18.0f, -0.99f, -20.0f, 36f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.5707963267948966f, 0.0f))
        panel.addOrReplaceChild("c1L", CubeListBuilder.create().texOffs(0, 0).addBox(-1.0f, -0.99f, -3.0f, 2f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, -1.5707963267948966f, 0.0f))
        panel.addOrReplaceChild("c6L", CubeListBuilder.create().texOffs(0, 0).addBox(-6.0f, -0.99f, -8.0f, 12f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, -1.5707963267948966f, 0.0f))
        panel.addOrReplaceChild("FrameBL", CubeListBuilder.create().texOffs(0, 12).addBox(-0.25f, -0.5f, -0.5f, 34f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 8.0f, 0.0f, 0.24434609527920614f, -0.7539822368615504f, -0.3490658503988659f))
        panel.addOrReplaceChild("b1R", CubeListBuilder.create().texOffs(0, 0).addBox(-1.0f, -0.99f, -3.0f, 2f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 1.5707963267948966f, 0.0f))
        panel.addOrReplaceChild("c9L", CubeListBuilder.create().texOffs(0, 0).addBox(-9.0f, -0.99f, -11.0f, 18f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, -1.5707963267948966f, 0.0f))
        panel.addOrReplaceChild("c14L", CubeListBuilder.create().texOffs(0, 0).addBox(-14.0f, -0.99f, -16.0f, 28f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, -1.5707963267948966f, 0.0f))
        panel.addOrReplaceChild("c2L", CubeListBuilder.create().texOffs(0, 0).addBox(-2.0f, -0.99f, -4.0f, 4f, 1f, 1f),
            PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, -1.5707963267948966f, 0.0f))
        return LayerDefinition.create(mesh, 130, 55).bakeRoot()
    }

    fun wind(): ModelPart {
        val mesh = MeshDefinition()
        val root = mesh.root
        val shape1 = root.addOrReplaceChild("shape1", CubeListBuilder.create().texOffs(12, 1).addBox(0.0f, 0.0f, -0.10000000149011612f, 16f, 2f, 16f),
            PartPose.offsetAndRotation(-7.900000095367432f, 41.0f, -8.199999809265137f, 0f, 0f, 0f))
        shape1.addOrReplaceChild("shape1Child_17", CubeListBuilder.create().texOffs(0, 0).addBox(0.0f, 0.0f, 0.0f, 4f, 12f, 1f),
            PartPose.offsetAndRotation(2.4000000953674316f, -38.400001525878906f, 2.5f, 1.5707963705062866f, 0.0f, 0.7853981852531433f))
        shape1.addOrReplaceChild("shape1Child_11", CubeListBuilder.create().texOffs(0, 0).addBox(0.0f, 0.0f, 0.0f, 5f, 12f, 1f),
            PartPose.offsetAndRotation(2.4000000953674316f, -43.5f, 2.5f, 1.5707963705062866f, 0.0f, 1.5707963705062866f))
        shape1.addOrReplaceChild("shape1Child_10", CubeListBuilder.create().texOffs(0, 0).addBox(0.0f, 0.0f, 0.20000000298023224f, 5f, 10f, 1f),
            PartPose.offsetAndRotation(9.600000381469727f, -46.400001525878906f, 13.300000190734863f, 0.0f, 0.0f, 0.7853981852531433f))
        shape1.addOrReplaceChild("shape1Child_18", CubeListBuilder.create().texOffs(0, 0).addBox(0.0f, 0.0f, 0.0f, 5f, 12f, 1f),
            PartPose.offsetAndRotation(5.400000095367432f, -35.599998474121094f, 2.5f, 1.5707963705062866f, 0.0f, 0.0f))
        shape1.addOrReplaceChild("shape1Child_24", CubeListBuilder.create().texOffs(0, 0).addBox(0.0f, 0.0f, 0.0f, 4f, 40f, 1f),
            PartPose.offsetAndRotation(9.800000190734863f, -39.0f, 12.600000381469727f, 0.0f, 0.7853981852531433f, 0.0f))
        shape1.addOrReplaceChild("shape1Child_16", CubeListBuilder.create().texOffs(0, 0).addBox(0.0f, 0.0f, 0.0f, 5f, 40f, 1f),
            PartPose.offsetAndRotation(12.399999618530273f, -39.0f, 10.399999618530273f, 0.0f, 1.5707963705062866f, 0.0f))
        shape1.addOrReplaceChild("shape1Child_4", CubeListBuilder.create().texOffs(0, 0).addBox(0.0f, 0.0f, 0.20000000298023224f, 5f, 10f, 1f),
            PartPose.offsetAndRotation(2.5f, -42.900001525878906f, 2.299999952316284f, 0.0f, 0.0f, -0.7853981852531433f))
        shape1.addOrReplaceChild("shape1Child_26", CubeListBuilder.create().texOffs(0, 0).addBox(0.0f, 0.0f, 0.0f, 4f, 12f, 1f),
            PartPose.offsetAndRotation(9.800000190734863f, -45.70000076293945f, 2.5f, 1.5707963705062866f, 0.0f, 0.7853981852531433f))
        shape1.addOrReplaceChild("shape1Child_2", CubeListBuilder.create().texOffs(0, 0).addBox(0.0f, 0.0f, 0.0f, 5f, 12f, 1f),
            PartPose.offsetAndRotation(12.399999618530273f, -43.5f, 2.5f, 1.5707963705062866f, 0.0f, 1.5707963705062866f))
        shape1.addOrReplaceChild("shape1Child_3", CubeListBuilder.create().texOffs(0, 0).addBox(0.0f, 0.0f, 0.0f, 4f, 40f, 1f),
            PartPose.offsetAndRotation(10.5f, -39.0f, 2.5f, 0.0f, -0.7853981852531433f, 0.0f))
        shape1.addOrReplaceChild("shape1Child", CubeListBuilder.create().texOffs(0, 0).addBox(0.0f, 0.0f, 0.20000000298023224f, 5f, 10f, 1f),
            PartPose.offsetAndRotation(9.600000381469727f, -46.400001525878906f, 2.299999952316284f, 0.0f, 0.0f, 0.7853981852531433f))
        shape1.addOrReplaceChild("shape1Child_15", CubeListBuilder.create().texOffs(12, 22).addBox(0.0f, 0.0f, 0.0f, 4f, 4f, 1f),
            PartPose.offsetAndRotation(10.0f, -43.0f, 15.100000381469727f, 0.0f, 0.0f, 1.5707963705062866f))
        shape1.addOrReplaceChild("shape1Child_20", CubeListBuilder.create().texOffs(12, 22).addBox(0.0f, 0.0f, 0.0f, 2f, 2f, 3f),
            PartPose.offsetAndRotation(9.0f, -42.0f, 15.600000381469727f, 0.0f, 0.0f, 1.5707963705062866f))
        shape1.addOrReplaceChild("shape1Child_8", CubeListBuilder.create().texOffs(0, 0).addBox(0.0f, 0.0f, 0.20000000298023224f, 5f, 10f, 1f),
            PartPose.offsetAndRotation(2.5f, -42.900001525878906f, 13.300000190734863f, 0.0f, 0.0f, -0.7853981852531433f))
        shape1.addOrReplaceChild("shape1Child_23", CubeListBuilder.create().texOffs(0, 0).addBox(0.0f, 0.0f, 0.0f, 5f, 40f, 1f),
            PartPose.offsetAndRotation(5.400000095367432f, -39.0f, 2.5f, 0f, 0f, 0f))
        shape1.addOrReplaceChild("shape1Child_13", CubeListBuilder.create().texOffs(0, 0).addBox(0.0f, 0.0f, 0.0f, 5f, 40f, 1f),
            PartPose.offsetAndRotation(2.5f, -39.0f, 10.300000190734863f, 0.0f, 1.5707963705062866f, 0.0f))
        shape1.addOrReplaceChild("shape1Child_12", CubeListBuilder.create().texOffs(0, 0).addBox(0.0f, 0.0f, 0.0f, 4f, 12f, 1f),
            PartPose.offsetAndRotation(10.600000381469727f, -35.599998474121094f, 2.5f, 1.5707963705062866f, 0.0f, -0.7853981852531433f))
        shape1.addOrReplaceChild("shape1Child_25", CubeListBuilder.create().texOffs(0, 0).addBox(0.0f, 0.0f, 0.0f, 5f, 12f, 1f),
            PartPose.offsetAndRotation(5.400000095367432f, -45.400001525878906f, 2.5f, 1.5707963705062866f, 0.0f, 0.0f))
        shape1.addOrReplaceChild("shape1Child_9", CubeListBuilder.create().texOffs(0, 0).addBox(0.0f, 0.0f, 0.0f, 5f, 10f, 1f),
            PartPose.offsetAndRotation(13.199999809265137f, -43.5f, 13.5f, 0.0f, 0.0f, 1.5707963705062866f))
        shape1.addOrReplaceChild("shape1Child_6", CubeListBuilder.create().texOffs(0, 0).addBox(0.0f, 0.0f, 0.0f, 4f, 12f, 1f),
            PartPose.offsetAndRotation(3.200000047683716f, -42.900001525878906f, 2.5f, 1.5707963705062866f, 0.0f, -0.7853981852531433f))
        shape1.addOrReplaceChild("shape1Child_22", CubeListBuilder.create().texOffs(12, 20).addBox(0.0f, 0.0f, 0.0f, 6f, 6f, 1f),
            PartPose.offsetAndRotation(11.0f, -44.0f, 14.300000190734863f, 0.0f, 0.0f, 1.5707963705062866f))
        shape1.addOrReplaceChild("shape1Child_7", CubeListBuilder.create().texOffs(0, 0).addBox(0.0f, 0.0f, 0.20000000298023224f, 5f, 10f, 1f),
            PartPose.offsetAndRotation(5.300000190734863f, -46.0f, 13.300000190734863f, 0f, 0f, 0f))
        shape1.addOrReplaceChild("shape1Child_1", CubeListBuilder.create().texOffs(0, 0).addBox(0.0f, 0.0f, 0.0f, 4f, 40f, 1f),
            PartPose.offsetAndRotation(3.200000047683716f, -39.0f, 9.699999809265137f, 0.0f, -0.7853981852531433f, 0.0f))
        shape1.addOrReplaceChild("shape1Child_14", CubeListBuilder.create().texOffs(0, 0).addBox(0.0f, 0.0f, 0.0f, 5f, 40f, 1f),
            PartPose.offsetAndRotation(5.400000095367432f, -39.0f, 12.300000190734863f, 0f, 0f, 0f))
        shape1.addOrReplaceChild("shape1Child_5", CubeListBuilder.create().texOffs(0, 0).addBox(0.0f, 0.0f, 0.0f, 5f, 10f, 1f),
            PartPose.offsetAndRotation(13.199999809265137f, -43.5f, 2.5f, 0.0f, 0.0f, 1.5707963705062866f))
        shape1.addOrReplaceChild("shape1Child_19", CubeListBuilder.create().texOffs(0, 0).addBox(0.0f, 0.0f, 0.0f, 4f, 40f, 1f),
            PartPose.offsetAndRotation(2.5f, -39.0f, 5.300000190734863f, 0.0f, 0.7853981852531433f, 0.0f))
        shape1.addOrReplaceChild("shape1Child_21", CubeListBuilder.create().texOffs(0, 0).addBox(0.0f, 0.0f, 0.0f, 5f, 10f, 1f),
            PartPose.offsetAndRotation(5.300000190734863f, -46.099998474121094f, 2.5f, 0f, 0f, 0f))
        val rotor = root.addOrReplaceChild("rotor", CubeListBuilder.create().texOffs(12, 19).addBox(0.0f, 0.0f, 0.1f, 6f, 6f, 2f),
            PartPose.offsetAndRotation(3.0f, -3.05f, 10.2f, 0.0f, 0.0f, 1.5707963267948966f))
        rotor.addOrReplaceChild("rotorChild_7", CubeListBuilder.create().texOffs(13, 29).addBox(0.0f, 0.0f, 0.0f, 5f, 1f, 1f),
            PartPose.offsetAndRotation(14.100000381469727f, 24.0f, 1.0f, 0.0f, 0.0f, -1.832595705986023f))
        rotor.addOrReplaceChild("rotorChild_1", CubeListBuilder.create().texOffs(14, 28).addBox(0.0f, 0.0f, 0.0f, 4f, 2f, 1f),
            PartPose.offsetAndRotation(15.300000190734863f, -17.700000762939453f, 1.0f, 0.0f, 0.0f, 2.094395160675049f))
        rotor.addOrReplaceChild("rotorChild_11", CubeListBuilder.create().texOffs(12, 29).addBox(0.0f, 0.0f, 0.0f, 5f, 1f, 1f),
            PartPose.offsetAndRotation(13.800000190734863f, 24.5f, 1.0f, 0.0f, 0.0f, -2.356194496154785f))
        rotor.addOrReplaceChild("rotorChild_4", CubeListBuilder.create().texOffs(13, 29).addBox(0.0f, 0.0f, 0.0f, 5f, 1f, 1f),
            PartPose.offsetAndRotation(15.100000381469727f, -18.799999237060547f, 1.0f, 0.0f, 0.0f, 2.356194496154785f))
        rotor.addOrReplaceChild("rotorChild_8", CubeListBuilder.create().texOffs(14, 28).addBox(0.0f, 0.0f, 0.0f, 4f, 2f, 1f),
            PartPose.offsetAndRotation(-19.299999237060547f, 2.0f, 1.0f, 0f, 0f, 0f))
        rotor.addOrReplaceChild("rotorChild_10", CubeListBuilder.create().texOffs(12, 29).addBox(0.0f, 0.0f, 0.0f, 5f, 1f, 1f),
            PartPose.offsetAndRotation(-20.5f, 2.299999952316284f, 1.0f, 0.0f, 0.0f, -0.2617993950843811f))
        rotor.addOrReplaceChild("rotorChild", CubeListBuilder.create().texOffs(12, 27).addBox(0.0f, 0.0f, 0.0f, 20f, 4f, 1f),
            PartPose.offsetAndRotation(10.300000190734863f, 21.0f, 1.0f, 0.0f, 0.0f, -2.094395160675049f))
        rotor.addOrReplaceChild("rotorChild_12", CubeListBuilder.create().texOffs(14, 28).addBox(0.0f, 0.0f, 0.0f, 4f, 2f, 1f),
            PartPose.offsetAndRotation(13.100000381469727f, 23.799999237060547f, 1.0f, 0.0f, 0.0f, -2.094395160675049f))
        rotor.addOrReplaceChild("rotorChild_9", CubeListBuilder.create().texOffs(12, 23).addBox(0.0f, 0.0f, 0.0f, 3f, 3f, 1f),
            PartPose.offsetAndRotation(4.400000095367432f, 1.5f, 1.7000000476837158f, 0.0f, 0.0f, 1.5707963705062866f))
        rotor.addOrReplaceChild("rotorChild_2", CubeListBuilder.create().texOffs(12, 27).addBox(0.0f, 0.0f, 0.0f, 20f, 4f, 1f),
            PartPose.offsetAndRotation(14.300000190734863f, -14.0f, 1.0f, 0.0f, 0.0f, 2.094395160675049f))
        rotor.addOrReplaceChild("rotorChild_5", CubeListBuilder.create().texOffs(13, 29).addBox(0.0f, 0.0f, 0.0f, 5f, 1f, 1f),
            PartPose.offsetAndRotation(-20.299999237060547f, 2.700000047683716f, 1.0f, 0.0f, 0.0f, 0.2617993950843811f))
        rotor.addOrReplaceChild("rotorChild_6", CubeListBuilder.create().texOffs(12, 27).addBox(0.0f, 0.0f, 0.0f, 20f, 4f, 1f),
            PartPose.offsetAndRotation(-15.699999809265137f, 1.0f, 1.0f, 0f, 0f, 0f))
        rotor.addOrReplaceChild("rotorChild_3", CubeListBuilder.create().texOffs(12, 29).addBox(0.0f, 0.0f, 0.0f, 5f, 1f, 1f),
            PartPose.offsetAndRotation(15.600000381469727f, -18.799999237060547f, 1.0f, 0.0f, 0.0f, 1.832595705986023f))
        return LayerDefinition.create(mesh, 128, 64).bakeRoot()
    }

}
