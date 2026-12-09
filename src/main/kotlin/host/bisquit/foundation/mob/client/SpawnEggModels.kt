package host.bisquit.foundation.mob.client

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.mob.MobEggs
import net.minecraft.client.data.models.BlockModelGenerators
import net.minecraft.client.data.models.ItemModelGenerators
import net.minecraft.client.data.models.model.ItemModelUtils
import net.minecraft.client.resources.model.sprite.Material
import net.minecraft.world.item.Item

/** The mod's spawn eggs keep their 1.12 look: one two-layer egg model, its shell and spots tinted per egg. */
object SpawnEggModels {
    private val MODEL = Foundation.id("item/spawn_egg")

    /** Writes the shared model; [mobEggModels] calls this once. */
    fun model(items: ItemModelGenerators) {
        items.generateLayeredItem(MODEL, Material(Foundation.id("item/spawn_egg")), Material(Foundation.id("item/spawn_egg_overlay")))
    }

    fun tint(items: ItemModelGenerators, egg: Item, shell: Int, spots: Int) = items.itemModelOutput.accept(egg,
        ItemModelUtils.tintedModel(MODEL, ItemModelUtils.constantTint(shell), ItemModelUtils.constantTint(spots)))
}

fun mobEggModels(blocks: BlockModelGenerators, items: ItemModelGenerators) {
    SpawnEggModels.model(items)
    MobEggs.colors.forEach { (egg, tint) -> SpawnEggModels.tint(items, egg.get(), tint.first, tint.second) }
}
