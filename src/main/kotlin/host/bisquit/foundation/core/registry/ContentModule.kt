package host.bisquit.foundation.core.registry

import host.bisquit.foundation.Foundation
import net.minecraft.client.data.models.BlockModelGenerators
import net.minecraft.client.data.models.ItemModelGenerators
import net.minecraft.core.Registry
import net.minecraft.core.registries.Registries
import net.minecraft.data.recipes.RecipeOutput
import net.minecraft.resources.ResourceKey
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.Item
import net.minecraft.world.level.ItemLike
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.state.BlockBehaviour
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.registries.DeferredRegister
import java.util.EnumMap

/**
 * One slice of the mod's content (for example everything on Mars). Subclass it as an `object`,
 * declare blocks and items as properties, and list the object in [host.bisquit.foundation.content.Modules].
 * Every module owns its own registers, so modules never touch a shared file.
 */
abstract class ContentModule(val name: String) {
    private val blockRegister = DeferredRegister.createBlocks(Foundation.ID)
    private val itemRegister = DeferredRegister.createItems(Foundation.ID)
    private val otherRegisters = mutableListOf<DeferredRegister<*>>()

    private val _blocks = mutableListOf<BlockEntry<*>>()
    private val _items = mutableListOf<ItemEntry<*>>()
    private val tabContents = EnumMap<Tab, MutableList<ItemLike>>(Tab::class.java)

    val blocks: List<BlockEntry<*>> get() = _blocks
    val items: List<ItemEntry<*>> get() = _items

    /** Items listed under [tab], in declaration order. */
    fun tabContents(tab: Tab): List<ItemLike> = tabContents[tab].orEmpty()

    /**
     * Registers a block and, unless [blockItem] is null, its item. [tab] null keeps it out of the creative menu.
     * Loot defaults to dropping itself; chain [BlockEntry] calls to change loot and add tags.
     */
    protected fun <T : Block> block(
        id: String,
        tab: Tab? = Tab.BLOCKS,
        blockItem: ((T, Item.Properties) -> BlockItem)? = ::BlockItem,
        factory: () -> T,
    ): BlockEntry<T> {
        val holder = blockRegister.register(id) { key -> PendingId.block(ResourceKey.create(Registries.BLOCK, key), factory) }
        val item = blockItem?.let { create ->
            itemRegister.register(id) { key ->
                PendingId.item(ResourceKey.create(Registries.ITEM, key)) { create(holder.get(), Item.Properties().useBlockDescriptionPrefix()) }
            }
        }
        val entry = BlockEntry(holder, item)
        _blocks += entry
        if (item != null && tab != null) tabContents.getOrPut(tab, ::mutableListOf) += entry
        return entry
    }

    protected fun block(id: String, properties: BlockBehaviour.Properties, tab: Tab? = Tab.BLOCKS): BlockEntry<Block> =
        block(id, tab) { Block(properties) }

    protected fun <T : Item> item(id: String, tab: Tab? = Tab.ITEMS, factory: () -> T): ItemEntry<T> {
        val entry = ItemEntry(itemRegister.register(id) { key -> PendingId.item(ResourceKey.create(Registries.ITEM, key), factory) })
        _items += entry
        if (tab != null) tabContents.getOrPut(tab, ::mutableListOf) += entry
        return entry
    }

    protected fun item(id: String, properties: Item.Properties = Item.Properties(), tab: Tab? = Tab.ITEMS): ItemEntry<Item> =
        item(id, tab) { Item(properties) }

    /** A register for any other registry (block entity types, entity types, menus, sounds, fluids, ...). */
    protected fun <R : Any> registry(key: ResourceKey<out Registry<R>>): DeferredRegister<R> =
        DeferredRegister.create(key, Foundation.ID).also { otherRegisters += it }

    fun register(bus: IEventBus) {
        blockRegister.register(bus)
        itemRegister.register(bus)
        otherRegisters.forEach { it.register(bus) }
    }


    open fun recipes(output: RecipeOutput) {}

    /**
     * For block states, models and client items that are simpler to generate than to hand-write. Items left out
     * get a client item showing `item/<id>` unless `assets/foundation/items/<id>.json` exists.
     */
    open fun models(blocks: BlockModelGenerators, items: ItemModelGenerators) {}
}
