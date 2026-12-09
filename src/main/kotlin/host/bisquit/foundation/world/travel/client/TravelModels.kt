package host.bisquit.foundation.world.travel.client

import host.bisquit.foundation.Foundation
import net.minecraft.client.model.geom.ModelLayerLocation
import net.minecraft.client.model.geom.PartPose
import net.minecraft.client.model.geom.builders.CubeListBuilder
import net.minecraft.client.model.geom.builders.LayerDefinition
import net.minecraft.client.model.geom.builders.MeshDefinition
import net.minecraft.client.renderer.block.dispatch.BlockStateModel
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart
import net.minecraft.client.resources.model.ModelManager
import net.minecraft.resources.Identifier
import net.minecraft.util.RandomSource
import net.minecraft.world.item.DyeColor
import net.neoforged.neoforge.client.event.EntityRenderersEvent
import net.neoforged.neoforge.client.event.ModelEvent
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey

/** The 1.12 box models of the parachutes, and the OBJ models drawn standalone for balloons and pods. */
internal object TravelModels {
    val BALLOON_CANOPY = ModelLayerLocation(Foundation.id("landing_balloons"), "canopy")
    val PARACHEST_CANOPY = ModelLayerLocation(Foundation.id("parachest"), "canopy")

    private val standalone = HashMap<StandaloneModelKey<BlockStateModel>, Identifier>()
    val BALLOON = standalone("travel/landing_balloon")
    val POD = standalone("travel/entry_pod")
    val VENUS_POD = standalone("travel/venus_entry_pod")
    val POD_FLAME = standalone("travel/entry_pod_flame")

    private fun standalone(path: String): StandaloneModelKey<BlockStateModel> {
        val id = Foundation.id(path)
        return StandaloneModelKey<BlockStateModel> { id.toString() }.also { standalone[it] = id }
    }

    private val random = RandomSource.create()

    /** The quads of a standalone model, nothing before models have loaded. Render thread only. */
    fun parts(models: ModelManager, key: StandaloneModelKey<BlockStateModel>): List<BlockStateModelPart> {
        val model = models.getStandaloneModel(key) ?: return emptyList()
        random.setSeed(42L)
        return ArrayList<BlockStateModelPart>().also { model.collectParts(random, it) }
    }

    fun registerStandalone(event: ModelEvent.RegisterStandalone) =
        standalone.forEach { (key, id) -> event.register(key, SimpleUnbakedStandaloneModel.blockStateModel(id)) }

    val GRAY_CHUTE = Foundation.id("textures/model/parachute/gray.png")

    private val chuteNames = mapOf(
        DyeColor.WHITE to "plain", DyeColor.LIGHT_BLUE to "blue", DyeColor.BLUE to "darkblue", DyeColor.GRAY to "darkgray",
        DyeColor.GREEN to "darkgreen", DyeColor.LIGHT_GRAY to "gray", DyeColor.CYAN to "teal",
    )

    private val chuteTextures = DyeColor.entries.associateWith { Foundation.id("textures/model/parachute/${chuteNames[it] ?: it.serializedName}.png") }

    /** The parachute texture of [color], named as 1.12 named them. */
    fun chuteTexture(color: DyeColor) = chuteTextures.getValue(color)

    fun register(event: EntityRenderersEvent.RegisterLayerDefinitions) {
        event.registerLayerDefinition(BALLOON_CANOPY) { canopy(512) }
        event.registerLayerDefinition(PARACHEST_CANOPY) { canopy(256) }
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
}
