package host.bisquit.foundation.core.datagen.client

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.boss.client.bossEggModels
import host.bisquit.foundation.content.Modules
import host.bisquit.foundation.content.asteroids.client.asteroidModels
import host.bisquit.foundation.content.core.blocks.client.coreBlockModels
import host.bisquit.foundation.content.core.items.client.coreItemModels
import host.bisquit.foundation.content.gs.blocks.client.gsDecorationModels
import host.bisquit.foundation.content.gs.blocks.client.gsMachineModels
import host.bisquit.foundation.content.gs.exo.client.barnardsModels
import host.bisquit.foundation.content.mars.client.marsModels
import host.bisquit.foundation.core.datagen.DataGen
import host.bisquit.foundation.creature.client.creatureEggModels
import host.bisquit.foundation.mob.client.mobEggModels
import net.minecraft.client.data.models.BlockModelGenerators
import net.minecraft.client.data.models.ItemModelGenerators
import net.minecraft.client.data.models.ItemModelOutput
import net.minecraft.client.data.models.ModelProvider
import net.minecraft.client.data.models.model.ItemModelUtils
import net.minecraft.client.renderer.item.ClientItem
import net.minecraft.client.renderer.item.ItemModel
import net.minecraft.core.Holder
import net.minecraft.data.PackOutput
import net.minecraft.world.item.Item
import net.minecraft.world.level.block.Block
import java.util.stream.Stream

/** Block states, models and client items that are simpler to generate than to hand-write. */
private val contributors: List<(BlockModelGenerators, ItemModelGenerators) -> Unit> = listOf(
    ::coreBlockModels, ::coreItemModels, ::marsModels, ::asteroidModels, ::gsMachineModels, ::gsDecorationModels,
    ::barnardsModels, ::mobEggModels, ::creatureEggModels, ::bossEggModels,
)

/**
 * Runs the [contributors]. Every item they do not describe, and that has no hand-written `items/<id>.json`, gets a
 * client item showing the model `item/<id>`.
 */
class Models(output: PackOutput) : ModelProvider(output, Foundation.ID) {

    override fun registerModels(blockModels: BlockModelGenerators, itemModels: ItemModelGenerators) {
        val described = mutableSetOf<Item>()
        val output = object : ItemModelOutput by itemModels.itemModelOutput {
            override fun accept(item: Item, model: ItemModel.Unbaked, properties: ClientItem.Properties) {
                described += item
                itemModels.itemModelOutput.accept(item, model, properties)
            }
        }
        val blocks = BlockModelGenerators(blockModels.blockStateOutput, output, blockModels.modelOutput)
        val items = ItemModelGenerators(output, itemModels.modelOutput)
        contributors.forEach { it(blocks, items) }
        Modules.all.flatMap { module -> module.items.map { it.holder } + module.blocks.mapNotNull { it.item } }
            .filter { it.get() !in described && DataGen.existing.getResource(Foundation.id("items/${it.id.path}.json")).isEmpty }
            .forEach { itemModels.itemModelOutput.accept(it.get(), ItemModelUtils.plainModel(Foundation.id("item/${it.id.path}"))) }
    }

    override fun getKnownBlocks(): Stream<out Holder<Block>> = Stream.empty()
    override fun getKnownItems(): Stream<out Holder<Item>> = Stream.empty()
}
