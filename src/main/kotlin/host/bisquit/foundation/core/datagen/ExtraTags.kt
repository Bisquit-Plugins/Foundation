package host.bisquit.foundation.core.datagen

import host.bisquit.foundation.Foundation
import net.minecraft.resources.Identifier
import net.minecraft.tags.TagKey
import net.minecraft.world.entity.EntityType
import net.minecraft.world.item.Item
import net.minecraft.world.level.block.Block

/**
 * Tags added by id, for a feature that tags content it does not own (for example material tags used by
 * recipes). Call from `Feature.register`. Content you own is tagged on its entry instead, with
 * `BlockEntry.tag` or `ItemEntry.tag`. Both end up in the same generated tag files, so never hand-write
 * a tag JSON that these could also produce.
 */
object ExtraTags {
    internal val items = linkedMapOf<TagKey<Item>, MutableSet<Identifier>>()
    internal val blocks = linkedMapOf<TagKey<Block>, MutableSet<Identifier>>()
    internal val entities = linkedMapOf<TagKey<EntityType<*>>, MutableSet<Identifier>>()

    /** [ids] are paths in this mod's namespace, or full ids containing a colon. With none, the tag is written empty. */
    fun item(tag: TagKey<Item>, vararg ids: String) {
        items.getOrPut(tag, ::linkedSetOf) += ids.map(::resolve)
    }

    fun block(tag: TagKey<Block>, vararg ids: String) {
        blocks.getOrPut(tag, ::linkedSetOf) += ids.map(::resolve)
    }

    /** Entity type tags always go through here: the data generator allows only one entity tag provider per mod. */
    fun entity(tag: TagKey<EntityType<*>>, vararg ids: String) {
        entities.getOrPut(tag, ::linkedSetOf) += ids.map(::resolve)
    }

    private fun resolve(id: String) = if (':' in id) Identifier.parse(id) else Foundation.id(id)
}
