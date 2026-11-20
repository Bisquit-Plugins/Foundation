package host.bisquit.foundation.world.travel.client

import host.bisquit.foundation.boss.client.gcAngles

import host.bisquit.foundation.Foundation
import net.minecraft.client.model.geom.ModelLayerLocation
import net.minecraft.client.model.geom.PartPose
import net.minecraft.client.model.geom.builders.CubeListBuilder
import net.minecraft.client.model.geom.builders.LayerDefinition
import net.minecraft.client.model.geom.builders.MeshDefinition
import net.minecraft.world.item.DyeColor
import net.neoforged.neoforge.client.event.EntityRenderersEvent

/** The 1.12 box models of the lander and the parachutes, and the OBJ models drawn standalone for balloons and pods. */
internal object TravelModels {
    val LANDER = ModelLayerLocation(Foundation.id("lander"), "main")

    val BALLOON_CANOPY = ModelLayerLocation(Foundation.id("landing_balloons"), "canopy")
    val PARACHEST_CANOPY = ModelLayerLocation(Foundation.id("parachest"), "canopy")

    val BALLOON = Foundation.id("travel/landing_balloon")
    val POD = Foundation.id("travel/entry_pod")
    val VENUS_POD = Foundation.id("travel/venus_entry_pod")
    val POD_FLAME = Foundation.id("travel/entry_pod_flame")
    val standalone = listOf(BALLOON, POD, VENUS_POD, POD_FLAME)

    val LANDER_TEXTURE = Foundation.id("textures/model/lander.png")
    val GRAY_CHUTE = Foundation.id("textures/model/parachute/gray.png")

    private val chuteNames = mapOf(
        DyeColor.WHITE to "plain", DyeColor.LIGHT_BLUE to "blue", DyeColor.BLUE to "darkblue", DyeColor.GRAY to "darkgray",
        DyeColor.GREEN to "darkgreen", DyeColor.LIGHT_GRAY to "gray", DyeColor.CYAN to "teal",
    )

    private val chuteTextures = DyeColor.entries.associateWith { Foundation.id("textures/model/parachute/${chuteNames[it] ?: it.serializedName}.png") }

    /** The parachute texture of [color], named as 1.12 named them. */
    fun chuteTexture(color: DyeColor) = chuteTextures.getValue(color)

    fun register(event: EntityRenderersEvent.RegisterLayerDefinitions) {
        event.registerLayerDefinition(LANDER, ::lander)
        event.registerLayerDefinition(BALLOON_CANOPY) { canopy(512) }
        event.registerLayerDefinition(PARACHEST_CANOPY) { canopy(256) }
    }

    private fun lander(): LayerDefinition {
        val mesh = MeshDefinition()
        LANDER_PARTS.forEachIndexed { index, part ->
            val angles = gcAngles(part.pitch, part.yaw, part.roll)
            mesh.root.addOrReplaceChild("part_$index", CubeListBuilder.create().texOffs(part.u, part.v).mirror(part.mirror)
                .addBox(part.x, part.y, part.z, part.width, part.height, part.depth),
                PartPose.offsetAndRotation(part.pivotX, part.pivotY, part.pivotZ, angles.x, angles.y, angles.z))
        }
        return LayerDefinition.create(mesh, 512, 512)
    }

    /** Canopies keep their renderAll pose; landing balloons and Venus pods use the 512 by 256 texture layout. */
    private fun canopy(textureWidth: Int): LayerDefinition {
        val mesh = MeshDefinition()
        fun panel(name: String, v: Int, width: Float, x: Float, y: Float, roll: Float) = mesh.root.addOrReplaceChild(name,
            CubeListBuilder.create().texOffs(0, v).addBox(-20f, -45f, -20f, width, 2f, 40f), PartPose.offsetAndRotation(x, y, 2f, 0f, 0f, radians(roll)))
        panel("left", 0, 10f, -5.85f, -11f, 210f)
        panel("center", 42, 40f, 9f, -7f, 180f)
        panel("right", 0, 10f, -2.15f, 4f, -210f)
        for (i in 0..3) {
            mesh.root.addOrReplaceChild("string_$i", CubeListBuilder.create().texOffs(100, 0).addBox(-0.5f, 0f, -0.5f, 1f, 40f, 1f),
                PartPose.offsetAndRotation(9f, 3f, 2f, radians(if (i % 2 == 0) 23f else -23f), 0f, radians(if (i < 2) 335f else -335f)))
        }
        return LayerDefinition.create(mesh, textureWidth, 256)
    }

    private fun radians(degrees: Float) = Math.toRadians(degrees.toDouble()).toFloat()

    /** ModelLander's boxes use texture offsets, pivots and rotations in radians, in ModelRendererGC's Y, Z, X order; 1.12 mirrored only the boxes that set `mirror` before `addBox`. */
    private class Part(
        val u: Int, val v: Int, val x: Float, val y: Float, val z: Float, val width: Float, val height: Float, val depth: Float,
        val pivotX: Float, val pivotY: Float, val pivotZ: Float, val pitch: Float, val yaw: Float, val roll: Float, val mirror: Boolean = false,
    )

    private val LANDER_PARTS = listOf(
        Part(125, 128, -24f, 0f, -24f, 48f, 12f, 48f, 0f, 0f, 0f, 0f, -0.392699f, 0f),
        Part(125, 128, -24f, -0.1f, -24f, 48f, 12f, 48f, 0f, 0f, 0f, 0f, 0.392699f, 0f),
        Part(125, 192, -13f, -5f, -34f, 26f, 15f, 34f, 0f, 0f, 0f, 0.0698132f, 0.785398f, 0f),
        Part(125, 192, -13f, -5f, -34f, 26f, 15f, 34f, 0f, 0f, 0f, 0.0698132f, -0.785398f, 0f),
        Part(125, 192, -13f, -5f, -34f, 26f, 15f, 34f, 0f, 0f, 0f, 0.0698132f, -2.35619f, 0f),
        Part(125, 192, -13f, -5f, -34f, 26f, 15f, 34f, 0f, 0f, 0f, 0.0698132f, 2.35619f, 0f),
        Part(125, 243, -19f, -7f, -19f, 38f, 10f, 38f, 0f, 0f, 0f, 0f, 0f, 0f),
        Part(125, 293, -12f, -15f, -12f, 24f, 15f, 24f, 0f, 0f, 0f, 0f, 0f, 0f),
        Part(0, 81, -26f, 28f, -2f, 3f, 24f, 3f, 0f, 0f, 0f, 0f, -2.35619f, 0.733038f),
        Part(125, 81, -64f, 18.9f, -2f, 11f, 6f, 2f, 0f, 0f, 0f, 0f, -2.35619f, 0f),
        Part(0, 0, -27f, 33f, -3f, 5f, 14f, 5f, 0f, 0f, 0f, 0f, -2.35619f, 0.733038f),
        Part(16, 81, -29f, 20f, -5f, 9f, 10f, 9f, 0f, 0f, 0f, 0f, -2.35619f, 0.733038f),
        Part(64, 104, -58f, 20f, -6.5f, 7f, 5f, 11f, 0f, 0f, 0f, 0f, -2.35619f, 0f),
        Part(64, 81, -62f, 23f, -8.5f, 10f, 2f, 15f, 0f, 0f, 0f, 0f, -2.35619f, 0f),
        Part(16, 81, -29f, 20f, -5f, 9f, 10f, 9f, 0f, 0f, 0f, 0f, -0.785398f, 0.733038f),
        Part(0, 81, -26f, 28f, -2f, 3f, 24f, 3f, 0f, 0f, 0f, 0f, -0.785398f, 0.733038f),
        Part(0, 0, -27f, 33f, -3f, 5f, 14f, 5f, 0f, 0f, 0f, 0f, -0.785398f, 0.733038f),
        Part(64, 104, -58f, 20f, -6.5f, 7f, 5f, 11f, 0f, 0f, 0f, 0f, -0.785398f, 0f),
        Part(64, 81, -62f, 23f, -8.5f, 10f, 2f, 15f, 0f, 0f, 0f, 0f, -0.785398f, 0f),
        Part(125, 81, -64f, 18.9f, -2f, 11f, 6f, 2f, 0f, 0f, 0f, 0f, -0.785398f, 0f),
        Part(16, 81, -29f, 20f, -5f, 9f, 10f, 9f, 0f, 0f, 0f, 0f, 0.785398f, 0.733038f),
        Part(0, 81, -26f, 28f, -2f, 3f, 24f, 3f, 0f, 0f, 0f, 0f, 0.785398f, 0.733038f),
        Part(0, 0, -27f, 33f, -3f, 5f, 14f, 5f, 0f, 0f, 0f, 0f, 0.785398f, 0.733038f),
        Part(64, 104, -58f, 20f, -6.5f, 7f, 5f, 11f, 0f, 0f, 0f, 0f, 0.785398f, 0f),
        Part(64, 81, -62f, 23f, -8.5f, 10f, 2f, 15f, 0f, 0f, 0f, 0f, 0.785398f, 0f),
        Part(125, 81, -64f, 18.9f, -2f, 11f, 6f, 2f, 0f, 0f, 0f, 0f, 0.785398f, 0f),
        Part(16, 81, -29f, 20f, -5f, 9f, 10f, 9f, 0f, 0f, 0f, 0f, 2.35619f, 0.733038f),
        Part(0, 81, -26f, 28f, -2f, 3f, 24f, 3f, 0f, 0f, 0f, 0f, 2.35619f, 0.733038f),
        Part(0, 0, -27f, 33f, -3f, 5f, 14f, 5f, 0f, 0f, 0f, 0f, 2.35619f, 0.733038f),
        Part(64, 104, -58f, 20f, -6.5f, 7f, 5f, 11f, 0f, 0f, 0f, 0f, 2.35619f, 0f),
        Part(64, 81, -62f, 23f, -8.5f, 10f, 2f, 15f, 0f, 0f, 0f, 0f, 2.35619f, 0f),
        Part(125, 81, -64f, 18.9f, -2f, 11f, 6f, 2f, 0f, 0f, 0f, 0f, 2.35619f, 0f),
        Part(289, 166, -6f, -44f, -16f, 32f, 32f, 32f, 0f, 0f, 0f, 0f, 0f, 0f),
        Part(249, 234, -16f, -30f, -13f, 32f, 16f, 26f, 0f, 0f, 0f, 0f, 0f, 0f),
        Part(70, 300, 16f, -46f, -20.9f, 5f, 30f, 37f, 0f, 0f, 0f, 0f, 0f, 0f),
        Part(197, 293, -20f, -48f, -25f, 5f, 36f, 42f, 0f, 0f, 0f, 0f, 0f, 0f, mirror = true),
        Part(197, 293, -30f, -48f, -25f, 5f, 36f, 42f, 0f, 0f, 0f, 0f, 0f, 0f),
        Part(295, 300, -25f, -44f, -21f, 5f, 28f, 34f, 0f, 0f, 0f, 0f, 0f, 0f),
        Part(85, 238, 26f, -34f, -13f, 4f, 16f, 26f, 0f, 0f, 0f, 0f, 0f, 0f),
        Part(0, 110, 26.1f, -60f, 9f, 1f, 28f, 1f, 0f, 0f, 0f, 0f, 0f, 0f),
        Part(17, 110, 27f, -57f, -12f, 1f, 23f, 1f, 0f, 0f, 0f, 0f, 0f, 0f),
        Part(5, 110, 28f, -48f, -8f, 1f, 14f, 1f, 0f, 0f, 0f, 0f, 0f, 0f),
        Part(5, 110, 28f, -48f, -6f, 1f, 14f, 1f, 0f, 0f, 0f, 0f, 0f, 0f),
        Part(5, 110, 28f, -48f, -4f, 1f, 14f, 1f, 0f, 0f, 0f, 0f, 0f, 0f),
        Part(11, 110, 27f, -53f, 2f, 1f, 19f, 1f, 0f, 0f, 0f, 0f, 0f, 0f),
        Part(0, 110, 28.9f, -60f, 9f, 1f, 28f, 1f, 0f, 0f, 0f, 0f, 0f, 0f),
        Part(21, 19, 30f, -28f, -5f, 3f, 6f, 10f, 0f, 0f, 0f, 0f, 0f, 0f),
        Part(50, 0, 5f, -39f, -5f, 3f, 5f, 10f, 0f, 0f, 0f, 0f, 0f, 0.785398f),
        Part(50, 0, -43f, -4f, -5f, 3f, 6f, 10f, 0f, 0f, 0f, 0f, 0f, 2.35619f),
        Part(0, 23, 24f, -28f, 13.7f, 3f, 6f, 6f, 0f, 0f, 0f, 0f, 0.785398f, 0f),
        Part(0, 23, 24f, -28f, -19.5f, 3f, 6f, 6f, 0f, 0f, 0f, 0f, -0.785398f, 0f, mirror = true),
        Part(40, 9, -44f, -3f, -1f, 1f, 2f, 2f, 0f, 0f, 0f, 0f, 0f, 2.35619f),
        Part(30, 9, -45f, -3.5f, -1.5f, 1f, 3f, 3f, 0f, 0f, 0f, 0f, 0f, 2.35619f),
        Part(29, 0, -46f, -4f, -2f, 1f, 4f, 4f, 0f, 0f, 0f, 0f, 0f, 2.35619f),
        Part(40, 9, 27f, -26f, -18.5f, 1f, 2f, 2f, 0f, 0f, 0f, 0f, -0.785398f, 0f),
        Part(30, 9, 28f, -26.5f, -19f, 1f, 3f, 3f, 0f, 0f, 0f, 0f, -0.785398f, 0f),
        Part(29, 0, 29f, -27f, -19.5f, 1f, 4f, 4f, 0f, 0f, 0f, 0f, -0.785398f, 0f),
        Part(40, 9, 8f, -38f, -1f, 1f, 2f, 2f, 0f, 0f, 0f, 0f, 0f, 0.785398f),
        Part(30, 9, 9f, -38.5f, -1.5f, 1f, 3f, 3f, 0f, 0f, 0f, 0f, 0f, 0.785398f),
        Part(29, 0, 10f, -39f, -2f, 1f, 4f, 4f, 0f, 0f, 0f, 0f, 0f, 0.785398f),
        Part(40, 9, 27f, -26f, 16.5f, 1f, 2f, 2f, 0f, 0f, 0f, 0f, 0.785398f, 0f),
        Part(30, 9, 28f, -26.5f, 16f, 1f, 3f, 3f, 0f, 0f, 0f, 0f, 0.785398f, 0f),
        Part(29, 0, 29f, -27f, 15.5f, 1f, 4f, 4f, 0f, 0f, 0f, 0f, 0.785398f, 0f),
    )
}
