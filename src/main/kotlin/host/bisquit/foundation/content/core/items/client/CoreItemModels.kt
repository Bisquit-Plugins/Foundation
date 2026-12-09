package host.bisquit.foundation.content.core.items.client

import host.bisquit.foundation.content.core.items.CoreItems
import net.minecraft.client.data.models.BlockModelGenerators
import net.minecraft.client.data.models.ItemModelGenerators
import net.minecraft.client.data.models.model.ModelTemplates

fun coreItemModels(blocks: BlockModelGenerators, items: ItemModelGenerators) =
    CoreItems.CANNED_FOODS.forEach { items.generateFlatItem(it.get(), ModelTemplates.FLAT_ITEM) }
