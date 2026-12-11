package host.bisquit.foundation.content.core.blocks

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.registry.BlockEntry
import host.bisquit.foundation.core.registry.Drops
import net.minecraft.advancements.triggers.InventoryChangeTrigger
import net.minecraft.core.registries.Registries
import net.minecraft.data.recipes.RecipeCategory
import net.minecraft.data.recipes.RecipeOutput
import net.minecraft.data.recipes.ShapedRecipeBuilder
import net.minecraft.data.recipes.SingleItemRecipeBuilder
import net.minecraft.resources.ResourceKey
import net.minecraft.tags.BlockItemTags
import net.minecraft.tags.BlockTags
import net.minecraft.tags.ItemTags
import net.minecraft.world.item.crafting.Ingredient
import net.minecraft.world.item.crafting.Recipe
import net.minecraft.world.level.block.LadderBlock
import net.minecraft.world.level.block.SlabBlock
import net.minecraft.world.level.block.sounds.BlockSoundSets
import net.minecraft.world.level.block.StairBlock
import net.minecraft.world.level.block.WallBlock
import net.minecraft.world.level.block.state.BlockBehaviour.Properties
import net.minecraft.world.level.material.PushReaction

fun <T : SlabBlock> BlockEntry<T>.slab() = drops(Drops.WithLookup(::slabLoot)).tag(BlockItemTags.SLABS.block()).itemTag(BlockItemTags.SLABS.item())
fun <T : StairBlock> BlockEntry<T>.stairs() = tag(BlockItemTags.STAIRS.block()).itemTag(BlockItemTags.STAIRS.item())
fun <T : WallBlock> BlockEntry<T>.wall() = tag(BlockTags.WALLS).itemTag(ItemTags.WALLS)
fun <T : LadderBlock> BlockEntry<T>.ladder() = tag(BlockTags.CLIMBABLE)

/** The id of [shape] (slab, stairs or wall) of a decoration block: `cobalt_decoration_block_1` gives `cobalt_decoration_slab_1`. */
fun BlockEntry<*>.shapeId(shape: String) = id.path.replace("block", shape)

fun slabOf(base: BlockEntry<*>) = SlabBlock(Properties.ofFullCopy(base.get()))
fun stairsOf(base: BlockEntry<*>) = StairBlock(base.get().defaultBlockState(), Properties.ofFullCopy(base.get()))
fun wallOf(base: BlockEntry<*>) = WallBlock(Properties.ofFullCopy(base.get()).forceSolidOn())
fun ladderOf(base: BlockEntry<*>) =
    LadderBlock(Properties.ofFullCopy(base.get()).noOcclusion().sound(BlockSoundSets.METAL).pushReaction(PushReaction.POPPED))

fun recipeKey(id: String): ResourceKey<Recipe<*>> = ResourceKey.create(Registries.RECIPE, Foundation.id(id))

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
        if (crafting) ShapedRecipeBuilder.shaped(lookup(Registries.ITEM), RecipeCategory.BUILDING_BLOCKS, shape, count).define('X', base)
            .apply { pattern.forEach(::pattern) }.unlockedBy("has_${base.id.path}", trigger).save(this)
        SingleItemRecipeBuilder.stonecutting(Ingredient.of(base), RecipeCategory.BUILDING_BLOCKS, shape, cut)
            .unlockedBy("has_${base.id.path}", trigger).save(this, recipeKey("${shape.id.path}_from_${base.id.path}_stonecutting"))
    }
}

/** Eight ladders from seven of any of [bases] in the vanilla ladder shape, and one from each base in the stonecutter. */
fun RecipeOutput.decorationLadder(ladder: BlockEntry<*>, vararg bases: BlockEntry<*>) {
    ShapedRecipeBuilder.shaped(lookup(Registries.ITEM), RecipeCategory.DECORATIONS, ladder, 8).define('X', Ingredient.of(*bases))
        .pattern("X X").pattern("XXX").pattern("X X")
        .apply { bases.forEach { unlockedBy("has_${it.id.path}", InventoryChangeTrigger.TriggerInstance.hasItems(it)) } }
        .save(this)
    bases.forEach { base ->
        SingleItemRecipeBuilder.stonecutting(Ingredient.of(base), RecipeCategory.DECORATIONS, ladder, 1)
            .unlockedBy("has_${base.id.path}", InventoryChangeTrigger.TriggerInstance.hasItems(base))
            .save(this, recipeKey("${ladder.id.path}_from_${base.id.path}_stonecutting"))
    }
}
