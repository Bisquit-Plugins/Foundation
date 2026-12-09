package host.bisquit.foundation.content.core.blocks

import com.google.gson.JsonParser
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.registry.BlockEntry
import host.bisquit.foundation.core.registry.Drops
import net.minecraft.advancements.triggers.InventoryChangeTrigger
import net.minecraft.client.data.models.BlockModelGenerators
import net.minecraft.client.data.models.BlockModelGenerators.ROTATION_HORIZONTAL_FACING
import net.minecraft.client.data.models.BlockModelGenerators.createSimpleBlock
import net.minecraft.client.data.models.BlockModelGenerators.plainVariant
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator
import net.minecraft.client.data.models.model.ModelTemplate
import net.minecraft.client.data.models.model.ModelTemplates
import net.minecraft.client.data.models.model.TextureMapping
import net.minecraft.client.data.models.model.TextureSlot
import net.minecraft.client.resources.model.sprite.Material
import net.minecraft.core.registries.Registries
import net.minecraft.data.recipes.RecipeCategory
import net.minecraft.data.recipes.RecipeOutput
import net.minecraft.data.recipes.ShapedRecipeBuilder
import net.minecraft.data.recipes.SingleItemRecipeBuilder
import net.minecraft.resources.Identifier
import net.minecraft.resources.ResourceKey
import net.minecraft.tags.BlockItemTags
import net.minecraft.tags.BlockTags
import net.minecraft.tags.ItemTags
import net.minecraft.world.item.crafting.Ingredient
import net.minecraft.world.item.crafting.Recipe
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.LadderBlock
import net.minecraft.world.level.block.SlabBlock
import net.minecraft.world.level.block.SoundType
import net.minecraft.world.level.block.StairBlock
import net.minecraft.world.level.block.WallBlock
import net.minecraft.world.level.block.state.BlockBehaviour.Properties
import net.minecraft.world.level.material.PushReaction
import java.nio.file.Files
import java.nio.file.Path
import java.util.Optional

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
    LadderBlock(Properties.ofFullCopy(base.get()).noOcclusion().sound(SoundType.METAL).pushReaction(PushReaction.POPPED))

private val WALL = TextureSlot.create("wall")
private val WALL_BOTTOM = TextureSlot.create("wall_bot")
private val WALL_TOP = TextureSlot.create("wall_top")
private val LADDER = TextureSlot.create("ladder")

private fun template(parent: String, suffix: String?, vararg slots: TextureSlot) =
    ModelTemplate(Optional.of(Foundation.id("block/$parent")), Optional.ofNullable(suffix), *slots)

private val WALL_POST = template("gc/wall_post", "_post", WALL, WALL_BOTTOM, WALL_TOP)
private val WALL_SIDE = template("gc/wall_side", "_side", WALL, WALL_BOTTOM, WALL_TOP)
private val WALL_INVENTORY = template("gc/gc_wall_inventory", "_inventory", WALL, WALL_BOTTOM, WALL_TOP)
private val DECORATION_LADDER = template("decoration_ladder", null, LADDER, TextureSlot.PARTICLE)

/** Hand-written block models live in the main resources, where data generation runs from. */
private fun handWrittenTextures(model: Identifier) =
    Files.newBufferedReader(Path.of("src/main/resources/assets/${model.namespace}/models/${model.path}.json"))
        .use { JsonParser.parseReader(it).asJsonObject.getAsJsonObject("textures") }

/** The block state of [block] always showing [model]. */
fun BlockModelGenerators.simpleBlock(block: Block, model: Identifier) = blockStateOutput.accept(createSimpleBlock(block, plainVariant(model)))

/** The block state of [block] showing [model] turned to its horizontal facing. */
fun BlockModelGenerators.horizontalBlock(block: Block, model: Identifier) =
    blockStateOutput.accept(MultiVariantGenerator.dispatch(block, plainVariant(model)).with(ROTATION_HORIZONTAL_FACING))

/**
 * Blockstates and block and item models for slabs, stairs and walls textured like the full block whose model is [baseModel],
 * read from its `north`, `down` and `up` textures (or `all`). Walls use the Galacticraft wall shape with distinct top and bottom.
 */
fun BlockModelGenerators.decorationShapes(baseModel: Identifier, vararg shapes: BlockEntry<*>) {
    val textures = handWrittenTextures(baseModel)
    val (side, bottom, top) = listOf("north", "down", "up").map { Material(Identifier.parse((textures[it] ?: textures["all"]).asString)) }
    val mapping = TextureMapping().put(TextureSlot.SIDE, side).put(TextureSlot.BOTTOM, bottom).put(TextureSlot.TOP, top)
    shapes.forEach { entry ->
        val itemModel = when (val block = entry.get()) {
            is SlabBlock -> ModelTemplates.SLAB_BOTTOM.create(block, mapping, modelOutput).also { slab ->
                val slabTop = ModelTemplates.SLAB_TOP.create(block, mapping, modelOutput)
                blockStateOutput.accept(BlockModelGenerators.createSlab(block, plainVariant(slab), plainVariant(slabTop), plainVariant(baseModel)))
            }
            is StairBlock -> ModelTemplates.STAIRS_STRAIGHT.create(block, mapping, modelOutput).also { straight ->
                val inner = ModelTemplates.STAIRS_INNER.create(block, mapping, modelOutput)
                val outer = ModelTemplates.STAIRS_OUTER.create(block, mapping, modelOutput)
                blockStateOutput.accept(BlockModelGenerators.createStairs(block, plainVariant(inner), plainVariant(straight), plainVariant(outer)))
            }
            is WallBlock -> {
                val wall = TextureMapping().put(WALL, side).put(WALL_BOTTOM, bottom).put(WALL_TOP, top)
                val wallSide = plainVariant(WALL_SIDE.create(block, wall, modelOutput))
                blockStateOutput.accept(BlockModelGenerators.createWall(block, plainVariant(WALL_POST.create(block, wall, modelOutput)), wallSide, wallSide))
                WALL_INVENTORY.create(block, wall, modelOutput)
            }
            else -> error("${entry.id} is not a slab, stairs or wall")
        }
        registerSimpleItemModel(entry.get(), itemModel)
    }
}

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

/** Blockstate and models of a decoration ladder: the `block/decoration_ladder` shape textured with `block/<id>`, flat as an item. */
fun BlockModelGenerators.decorationLadder(ladder: BlockEntry<out LadderBlock>) {
    val texture = TextureMapping.getBlockTexture(ladder.get())
    horizontalBlock(ladder.get(), DECORATION_LADDER.create(ladder.get(), TextureMapping().put(LADDER, texture).put(TextureSlot.PARTICLE, texture), modelOutput))
    registerSimpleFlatItemModel(ladder.get())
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
