package host.bisquit.foundation.content.core.items

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.registry.BlockEntry
import host.bisquit.foundation.core.registry.ContentModule
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.ResourceLocation
import net.minecraft.tags.ItemTags
import net.neoforged.neoforge.common.Tags
import java.util.function.Supplier

/**
 * Raw items for the metals vanilla has none for. Textures, models and cooking recipes come from `tools/raw_ores.py`,
 * which keeps the same metal list.
 */
object RawOres : ContentModule("raw_ores") {
    internal val METALS = listOf("tin", "aluminum", "cobalt", "nickel", "magnesium", "lead")

    val RAW_METALS = METALS.map { metal ->
        item("raw_$metal").tag(Tags.Items.RAW_MATERIALS, ItemTags.create(ResourceLocation.parse("c:raw_materials/$metal")))
    }
}

/** The raw item an ore drops: `mars_iron_ore` drops `minecraft:raw_iron`, `venus_galena_ore` drops `foundation:raw_lead`. */
fun rawItemId(ore: String): ResourceLocation = when (val metal = ore.removeSuffix("_ore").substringAfterLast('_')) {
    "iron", "copper", "gold" -> ResourceLocation.withDefaultNamespace("raw_$metal")
    "galena" -> Foundation.id("raw_lead")
    else -> Foundation.id("raw_$metal")
}

/** Drops this ore's raw item (fortune applies), or the ore itself under silk touch. */
fun <T : BlockEntry<*>> T.dropsRaw() = apply {
    val raw = rawItemId(id.path)
    dropsOre(Supplier { BuiltInRegistries.ITEM.get(raw) })
}
