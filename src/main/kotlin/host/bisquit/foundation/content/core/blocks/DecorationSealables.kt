package host.bisquit.foundation.content.core.blocks

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.registry.Tab
import host.bisquit.foundation.energy.wire.WireTier
import host.bisquit.foundation.fixture.EnclosedWireBlock
import host.bisquit.foundation.fluid.pipe.FluidPipeBlock
import host.bisquit.foundation.oxygen.SealableBlocks
import net.minecraft.advancements.triggers.InventoryChangeTrigger
import net.minecraft.client.data.models.BlockModelGenerators
import net.minecraft.client.data.models.ItemModelGenerators
import net.minecraft.client.data.models.model.ModelTemplates
import net.minecraft.client.data.models.model.TextureMapping
import net.minecraft.client.resources.model.sprite.Material
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.data.recipes.RecipeCategory
import net.minecraft.data.recipes.RecipeOutput
import net.minecraft.data.recipes.ShapedRecipeBuilder
import net.minecraft.world.level.block.state.BlockBehaviour.Properties
import net.minecraft.world.level.material.MapColor

/** The plain decoration blocks that sealable wires and pipes can be dressed in; tin decoration block 2 has the original three. */
private val sealableBases = listOf("steel_decoration_block", "desh_decoration_block_2") +
    listOf("cobalt", "magnesium", "nickel", "copper", "aluminum").map { "${it}_decoration_block_2" }

/** What runs through a sealable block, and the item it is crafted around. */
private enum class Conduit(val kind: String, val core: String) {
    WIRE("sealable_aluminum_wire", "aluminum_wire"),
    HEAVY_WIRE("sealable_heavy_aluminum_wire", "heavy_aluminum_wire"),
    PIPE("sealable_fluid_pipe", "fluid_pipe");

    fun id(base: String) = base.replace("block", kind)
}

/** Ids of the decorated sealable fluid pipes, which share the fluid pipe block entity. */
val decoratedSealablePipes = sealableBases.map(Conduit.PIPE::id)

/** Sealable aluminum wires, heavy wires and fluid pipes in the look of each decoration block, crafted from two of it around the conduit. */
object DecorationSealables : GalacticraftBlocks("decoration_sealables") {
    private fun sealable(): Properties = Properties.of().mapColor(MapColor.CLAY).strength(0.4f)

    private val entries = sealableBases.flatMap { base ->
        Conduit.entries.map { conduit ->
            Triple(base, conduit, spaceBlock(conduit.id(base), Tab.MACHINES) {
                when (conduit) {
                    Conduit.WIRE -> EnclosedWireBlock(WireTier.ALUMINUM, sealable())
                    Conduit.HEAVY_WIRE -> EnclosedWireBlock(WireTier.HEAVY, sealable())
                    Conduit.PIPE -> FluidPipeBlock(sealable(), enclosed = true)
                }
            }.tag(SealableBlocks.TAG))
        }
    }

    override fun recipes(output: RecipeOutput) = entries.forEach { (base, conduit, entry) ->
        val decoration = BuiltInRegistries.ITEM.getValue(Foundation.id(base))
        ShapedRecipeBuilder.shaped(output.lookup(Registries.ITEM), RecipeCategory.MISC, entry).pattern("XYX")
            .define('X', decoration).define('Y', BuiltInRegistries.ITEM.getValue(Foundation.id(conduit.core)))
            .unlockedBy("has_$base", InventoryChangeTrigger.TriggerInstance.hasItems(decoration)).save(output)
    }

    override fun models(blocks: BlockModelGenerators, items: ItemModelGenerators) = entries.forEach { (_, _, entry) ->
        val model = ModelTemplates.CUBE_ALL.create(entry.get(), TextureMapping.cube(Material(Foundation.id("block/sealable/${entry.id.path}"))), blocks.modelOutput)
        blocks.simpleBlock(entry.get(), model)
        blocks.registerSimpleItemModel(entry.get(), model)
    }
}
