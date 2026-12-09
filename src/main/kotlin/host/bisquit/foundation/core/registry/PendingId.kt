package host.bisquit.foundation.core.registry

import net.minecraft.resources.ResourceKey
import net.minecraft.world.item.Item
import net.minecraft.world.level.block.Block

/**
 * The id of the block or item a [ContentModule] factory is constructing. Blocks and items need their id in their
 * properties; the properties mixins read it from here, so factories can pass shared properties without `setId`.
 */
object PendingId {
    private val block = ThreadLocal<ResourceKey<Block>>()
    private val item = ThreadLocal<ResourceKey<Item>>()

    @JvmStatic fun block(): ResourceKey<Block>? = block.get()
    @JvmStatic fun item(): ResourceKey<Item>? = item.get()

    internal fun <T> block(key: ResourceKey<Block>, create: () -> T): T = with(block, key, create)
    internal fun <T> item(key: ResourceKey<Item>, create: () -> T): T = with(item, key, create)

    private fun <K, T> with(local: ThreadLocal<K>, key: K, create: () -> T): T {
        val previous = local.get()
        local.set(key)
        try {
            return create()
        } finally {
            local.set(previous)
        }
    }
}
