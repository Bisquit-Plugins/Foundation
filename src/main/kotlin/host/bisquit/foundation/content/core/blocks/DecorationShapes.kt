package host.bisquit.foundation.content.core.blocks

import com.google.gson.JsonParser
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.registry.BlockEntry
import host.bisquit.foundation.core.registry.Drops
import net.minecraft.advancements.critereon.InventoryChangeTrigger
import net.minecraft.data.recipes.RecipeCategory
import net.minecraft.data.recipes.RecipeOutput
import net.minecraft.data.recipes.ShapedRecipeBuilder
import net.minecraft.data.recipes.SingleItemRecipeBuilder
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.packs.PackType
import net.minecraft.tags.BlockTags
import net.minecraft.tags.ItemTags
import net.minecraft.world.item.crafting.Ingredient
import net.minecraft.world.level.block.LadderBlock
import net.minecraft.world.level.block.SlabBlock
import net.minecraft.world.level.block.SoundType
import net.minecraft.world.level.block.StairBlock
import net.minecraft.world.level.block.WallBlock
import net.minecraft.world.level.block.state.BlockBehaviour.Properties
import net.minecraft.world.level.material.PushReaction
import net.neoforged.neoforge.client.model.generators.BlockStateProvider
import net.neoforged.neoforge.client.model.generators.ModelFile

fun <T : SlabBlock> BlockEntry<T>.slab() = drops(Drops.Custom(::slabLoot)).tag(BlockTags.SLABS).itemTag(ItemTags.SLABS)
fun <T : StairBlock> BlockEntry<T>.stairs() = tag(BlockTags.STAIRS).itemTag(ItemTags.STAIRS)
fun <T : WallBlock> BlockEntry<T>.wall() = tag(BlockTags.WALLS).itemTag(ItemTags.WALLS)
fun <T : LadderBlock> BlockEntry<T>.ladder() = tag(BlockTags.CLIMBABLE)

/** The id of [shape] (slab, stairs or wall) of a decoration block: `cobalt_decoration_block_1` gives `cobalt_decoration_slab_1`. */
fun BlockEntry<*>.shapeId(shape: String) = id.path.replace("block", shape)

fun slabOf(base: BlockEntry<*>) = SlabBlock(Properties.ofFullCopy(base.get()))
fun stairsOf(base: BlockEntry<*>) = StairBlock(base.get().defaultBlockState(), Properties.ofFullCopy(base.get()))
fun wallOf(base: BlockEntry<*>) = WallBlock(Properties.ofFullCopy(base.get()).forceSolidOn())
fun ladderOf(base: BlockEntry<*>) =
    LadderBlock(Properties.ofFullCopy(base.get()).noOcclusion().sound(SoundType.METAL).pushReaction(PushReaction.DESTROY))

/**
 * Blockstates and block and item models for slabs, stairs and walls textured like the full block whose model is [baseModel],
 * read from its `north`, `down` and `up` textures (or `all`). Walls use the Galacticraft wall shape with distinct top and bottom.
 */
fun BlockStateProvider.decorationShapes(baseModel: ResourceLocation, vararg shapes: BlockEntry<*>) {
    val textures = models().existingFileHelper.getResource(baseModel, PackType.CLIENT_RESOURCES, ".json", "models").openAsReader()
        .use { JsonParser.parseReader(it).asJsonObject.getAsJsonObject("textures") }
    fun texture(key: String) = ResourceLocation.parse((textures[key] ?: textures["all"]).asString)
    val (side, bottom, top) = listOf("north", "down", "up").map(::texture)
    shapes.forEach { entry ->
        val name = entry.id.path
        val itemModel = when (val block = entry.get()) {
            is SlabBlock -> name.also { slabBlock(block, baseModel, side, bottom, top) }
            is StairBlock -> name.also { stairsBlock(block, side, bottom, top) }
            is WallBlock -> {
                fun part(suffix: String, parent: String) = models().withExistingParent("$name$suffix", Foundation.id("block/gc/$parent"))
                    .texture("wall", side).texture("wall_bot", bottom).texture("wall_top", top)
                val wallSide = part("_side", "wall_side")
                wallBlock(block, part("_post", "wall_post"), wallSide, wallSide)
                part("_inventory", "gc_wall_inventory")
                "${name}_inventory"
            }
            else -> error("$name is not a slab, stairs or wall")
        }
        simpleBlockItem(entry.get(), ModelFile.UncheckedModelFile(Foundation.id("block/$itemModel")))
    }
}

/** Crafting (unless [crafting] is false) and stonecutting recipes for slabs, stairs and walls of [base]. */
fun RecipeOutput.decorationShapes(base: BlockEntry<*>, vararg shapes: BlockEntry<*>, crafting: Boolean = true) {
    val trigger = InventoryChangeTrigger.TriggerInstance.hasItems(base)
    shapes.forEach { shape ->
        val (count, pattern, cut) = when (shape.get()) {
            is SlabBlock -> Triple(6, listOf("XXX"), 2)
            is StairBlock -> Triple(4, listOf("X  ", "XX ", "XXX"), 1)
            is WallBlock -> Triple(6, listOf("XXX", "XXX"), 1)
            else -> error("${shape.id} is not a slab, stairs or wall")
        }
        if (crafting) ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, shape, count).define('X', base)
            .apply { pattern.forEach(::pattern) }.unlockedBy("has_${base.id.path}", trigger).save(this)
        SingleItemRecipeBuilder.stonecutting(Ingredient.of(base), RecipeCategory.BUILDING_BLOCKS, shape, cut)
            .unlockedBy("has_${base.id.path}", trigger).save(this, Foundation.id("${shape.id.path}_from_${base.id.path}_stonecutting"))
    }
}

/** Blockstate and models of a decoration ladder: the `block/decoration_ladder` shape textured with `block/<id>`, flat as an item. */
fun BlockStateProvider.decorationLadder(ladder: BlockEntry<out LadderBlock>) {
    val name = ladder.id.path
    val texture = Foundation.id("block/$name")
    horizontalBlock(ladder.get(), models().withExistingParent(name, Foundation.id("block/decoration_ladder"))
        .texture("ladder", texture).texture("particle", texture))
    itemModels().withExistingParent(name, "item/generated").texture("layer0", texture)
}

/** Eight ladders from seven of any of [bases] in the vanilla ladder shape, and one from each base in the stonecutter. */
fun RecipeOutput.decorationLadder(ladder: BlockEntry<*>, vararg bases: BlockEntry<*>) {
    ShapedRecipeBuilder.shaped(RecipeCategory.DECORATIONS, ladder, 8).define('X', Ingredient.of(*bases))
        .pattern("X X").pattern("XXX").pattern("X X")
        .apply { bases.forEach { unlockedBy("has_${it.id.path}", InventoryChangeTrigger.TriggerInstance.hasItems(it)) } }
        .save(this)
    bases.forEach { base ->
        SingleItemRecipeBuilder.stonecutting(Ingredient.of(base), RecipeCategory.DECORATIONS, ladder)
            .unlockedBy("has_${base.id.path}", InventoryChangeTrigger.TriggerInstance.hasItems(base))
            .save(this, Foundation.id("${ladder.id.path}_from_${base.id.path}_stonecutting"))
    }
}
