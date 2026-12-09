package host.bisquit.foundation.mob

import host.bisquit.foundation.Foundation
import net.minecraft.client.data.models.ItemModelGenerators
import net.minecraft.client.data.models.model.ItemModelUtils
import net.minecraft.client.resources.model.sprite.Material
import net.minecraft.world.entity.EntityType
import net.minecraft.world.item.Item
import net.minecraft.world.item.SpawnEggItem
import java.util.function.Supplier

/**
 * The mod's spawn eggs keep their 1.12 look: one two-layer egg model, its shell and spots tinted per egg. Eggs are
 * registered after entity types, so [item] can resolve its type at construction.
 */
internal object SpawnEggs {
    private val MODEL = Foundation.id("item/spawn_egg")

    fun item(type: Supplier<out EntityType<*>>) = SpawnEggItem(Item.Properties().spawnEgg(type.get()))

    /** Writes the shared model; one module calls this once. */
    fun model(items: ItemModelGenerators) {
        items.generateLayeredItem(MODEL, Material(Foundation.id("item/spawn_egg")), Material(Foundation.id("item/spawn_egg_overlay")))
    }

    fun tint(items: ItemModelGenerators, egg: Item, shell: Int, spots: Int) = items.itemModelOutput.accept(egg,
        ItemModelUtils.tintedModel(MODEL, ItemModelUtils.constantTint(shell), ItemModelUtils.constantTint(spots)))
}
