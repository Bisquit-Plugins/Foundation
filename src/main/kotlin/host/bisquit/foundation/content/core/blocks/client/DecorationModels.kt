package host.bisquit.foundation.content.core.blocks.client

import com.google.gson.JsonParser
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.datagen.DataGen
import host.bisquit.foundation.core.registry.BlockEntry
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
import net.minecraft.resources.Identifier
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.LadderBlock
import net.minecraft.world.level.block.SlabBlock
import net.minecraft.world.level.block.StairBlock
import net.minecraft.world.level.block.WallBlock
import java.util.Optional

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

private fun handWrittenTextures(model: Identifier) =
    DataGen.existing.getResourceOrThrow(model.withPath { "models/$it.json" }).openAsReader()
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

/** Blockstate and models of a decoration ladder: the `block/decoration_ladder` shape textured with `block/<id>`, flat as an item. */
fun BlockModelGenerators.decorationLadder(ladder: BlockEntry<out LadderBlock>) {
    val texture = TextureMapping.getBlockTexture(ladder.get())
    horizontalBlock(ladder.get(), DECORATION_LADDER.create(ladder.get(), TextureMapping().put(LADDER, texture).put(TextureSlot.PARTICLE, texture), modelOutput))
    registerSimpleFlatItemModel(ladder.get())
}
