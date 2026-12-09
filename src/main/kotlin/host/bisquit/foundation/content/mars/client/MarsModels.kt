package host.bisquit.foundation.content.mars.client

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.content.core.blocks.client.decorationLadder
import host.bisquit.foundation.content.core.blocks.client.decorationShapes
import host.bisquit.foundation.content.core.blocks.client.simpleBlock
import host.bisquit.foundation.content.mars.MarsTerrain
import net.minecraft.client.data.models.BlockModelGenerators
import net.minecraft.client.data.models.ItemModelGenerators

fun marsModels(blocks: BlockModelGenerators, items: ItemModelGenerators) {
    MarsTerrain.DESH_DECORATION_SHAPES.forEach { (base, shapes) ->
        val model = Foundation.id("block/${base.id.path}")
        blocks.simpleBlock(base.get(), model)
        blocks.registerSimpleItemModel(base.get(), model)
        blocks.decorationShapes(model, *shapes.toTypedArray())
    }
    blocks.decorationLadder(MarsTerrain.DESH_DECORATION_LADDER)
}
