package host.bisquit.foundation.content.core.blocks.client

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.content.core.blocks.CoreBlocks
import host.bisquit.foundation.content.core.blocks.DecorationSealables
import net.minecraft.client.data.models.BlockModelGenerators
import net.minecraft.client.data.models.ItemModelGenerators
import net.minecraft.client.data.models.model.ModelTemplates
import net.minecraft.client.data.models.model.TextureMapping
import net.minecraft.client.resources.model.sprite.Material

fun coreBlockModels(blocks: BlockModelGenerators, items: ItemModelGenerators) {
    blocks.decorationLadder(CoreBlocks.TIN_DECORATION_LADDER)
    DecorationSealables.blocks.forEach { entry ->
        val model = ModelTemplates.CUBE_ALL.create(entry.get(), TextureMapping.cube(Material(Foundation.id("block/sealable/${entry.id.path}"))), blocks.modelOutput)
        blocks.simpleBlock(entry.get(), model)
        blocks.registerSimpleItemModel(entry.get(), model)
    }
}
