package host.bisquit.foundation.player.client.render

import host.bisquit.foundation.Foundation
import net.minecraft.client.model.HumanoidModel
import net.minecraft.client.model.geom.ModelLayerLocation
import net.minecraft.client.model.geom.PartPose
import net.minecraft.client.model.geom.builders.CubeDeformation
import net.minecraft.client.model.geom.builders.CubeListBuilder
import net.minecraft.client.model.geom.builders.LayerDefinition
import net.minecraft.client.model.geom.builders.MeshDefinition
import net.neoforged.neoforge.client.event.EntityRenderersEvent

internal object GearModels {
    val MASK = layer("mask")
    val TUBES = layer("tubes")
    val TANKS = layer("tanks")
    val GALAXY_TANKS = layer("galaxy_tanks")
    val PARACHUTE = layer("parachute")
    val PADDING = layer("padding")
    val PADDING_HEAD = layer("padding_head")
    val SHIELD = layer("shield")
    val ARMOR = layer("armor")
    val LEGGINGS = layer("leggings")

    fun register(event: EntityRenderersEvent.RegisterLayerDefinitions) {
        event.registerLayerDefinition(MASK, ::mask)
        event.registerLayerDefinition(TUBES, ::tubes)
        event.registerLayerDefinition(TANKS) { tanks(false) }
        event.registerLayerDefinition(GALAXY_TANKS) { tanks(true) }
        event.registerLayerDefinition(PARACHUTE, ::parachute)
        event.registerLayerDefinition(PADDING) { humanoid(0.05f) }
        event.registerLayerDefinition(PADDING_HEAD) { humanoid(0.55f) }
        event.registerLayerDefinition(SHIELD) { humanoid(1.5f) }
        event.registerLayerDefinition(ARMOR) { armor(1f) }
        event.registerLayerDefinition(LEGGINGS) { armor(0.5f) }
    }

    private fun layer(name: String) = ModelLayerLocation(Foundation.id("player_gear"), name)

    private fun mask(): LayerDefinition {
        val mesh = MeshDefinition()
        mesh.root.addOrReplaceChild("mask", CubeListBuilder.create().texOffs(0, 0)
            .addBox(-8f, -16f, -8f, 16f, 16f, 16f, CubeDeformation(1f)), PartPose.ZERO)
        return LayerDefinition.create(mesh, 128, 64)
    }

    private fun tubes(): LayerDefinition {
        val mesh = MeshDefinition()
        val z = listOf(5.8f, 6.8f, 6.8f, 6.8f, 6.8f, 5.8f, 4.8f)
        for (side in 0..1) for (i in 0..6) {
            mesh.root.addOrReplaceChild("tube_${side}_$i", CubeListBuilder.create().texOffs(0, 0)
                .addBox(-0.5f, -0.5f, -0.5f, 1f, 1f, 1f),
                PartPose.offset(if (side == 0) 2f else -2f, 3f - i, z[i]))
        }
        return LayerDefinition.create(mesh, 128, 64)
    }

    private fun tanks(galaxy: Boolean): LayerDefinition {
        val mesh = MeshDefinition()
        for (u in if (galaxy) listOf(0) else listOf(4, 16, 28)) for (side in 0..1) {
            mesh.root.addOrReplaceChild("tank_${side}_$u", CubeListBuilder.create().texOffs(u, 0)
                .addBox(-1.5f, 0f, -1.5f, 3f, 7f, 3f),
                PartPose.offset(if (side == 0) 2f else -2f, 2f, 3.8f))
        }
        return LayerDefinition.create(mesh, if (galaxy) 16 else 128, if (galaxy) 16 else 64)
    }

    private fun parachute(): LayerDefinition {
        val mesh = MeshDefinition()
        mesh.root.addOrReplaceChild("left", CubeListBuilder.create().texOffs(0, 0)
            .addBox(-20f, -45f, -20f, 10f, 2f, 40f), PartPose.offsetAndRotation(15f, 4f, 0f, 0f, 0f, radians(30f)))
        mesh.root.addOrReplaceChild("center", CubeListBuilder.create().texOffs(0, 42)
            .addBox(-20f, -45f, -20f, 40f, 2f, 40f), PartPose.ZERO)
        mesh.root.addOrReplaceChild("right", CubeListBuilder.create().texOffs(0, 0)
            .addBox(-20f, -45f, -20f, 10f, 2f, 40f), PartPose.offsetAndRotation(11f, -11f, 0f, 0f, 0f, radians(-30f)))
        for (i in 0..3) {
            mesh.root.addOrReplaceChild("string_$i", CubeListBuilder.create().texOffs(100, 0)
                .addBox(-0.5f, 0f, -0.5f, 1f, 40f, 1f),
                PartPose.offsetAndRotation(if (i < 2) -9f else 9f, -7f, 2f,
                    radians(if (i % 2 == 0) 23f else -23f), 0f, radians(if (i < 2) 155f else -155f)))
        }
        return LayerDefinition.create(mesh, 256, 256)
    }

    private fun humanoid(inflation: Float): LayerDefinition {
        val mesh = MeshDefinition()
        val root = mesh.root
        val padding = CubeDeformation(inflation)
        root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0)
            .addBox(-4f, -8f, -4f, 8f, 8f, 8f, padding), PartPose.ZERO)
        root.addOrReplaceChild("hat", CubeListBuilder.create().texOffs(32, 0)
            .addBox(-4f, -8f, -4f, 8f, 8f, 8f, padding.extend(0.5f)), PartPose.ZERO)
        root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(16, 16)
            .addBox(-4f, 0f, -2f, 8f, 12f, 4f, padding), PartPose.ZERO)
        root.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(40, 16)
            .addBox(-3f, -2f, -2f, 4f, 12f, 4f, padding), PartPose.offset(-5f, 2f, 0f))
        root.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(32, 48)
            .addBox(-1f, -2f, -2f, 4f, 12f, 4f, padding), PartPose.offset(5f, 2f, 0f))
        root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(0, 16)
            .addBox(-2f, 0f, -2f, 4f, 12f, 4f, padding), PartPose.offset(-1.9f, 12f, 0f))
        root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(16, 48)
            .addBox(-2f, 0f, -2f, 4f, 12f, 4f, padding), PartPose.offset(1.9f, 12f, 0f))
        return LayerDefinition.create(mesh, 64, 64)
    }

    private fun armor(inflation: Float) =
        LayerDefinition.create(HumanoidModel.createMesh(CubeDeformation(inflation), 0f), 64, 32)
}

internal fun radians(degrees: Float) = degrees * (Math.PI.toFloat() / 180f)
