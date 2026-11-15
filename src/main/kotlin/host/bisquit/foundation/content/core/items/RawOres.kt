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
 * One raw ore item per metal ore block, so every body's ore drops a chunk in that ore's colors.
 * Textures, models and smelting recipes come from `tools/raw_ores.py`, which keeps the same ore list.
 */
object RawOres : ContentModule("raw_ores") {
    /** Ore block id to the metal its raw item smelts into. */
    internal val ORES = mapOf(
        "tin_ore" to "tin", "aluminum_ore" to "aluminum", "cobalt_ore" to "cobalt", "nickel_ore" to "nickel",
        "moon_copper_ore" to "copper", "moon_tin_ore" to "tin",
        "mars_copper_ore" to "copper", "mars_tin_ore" to "tin", "mars_iron_ore" to "iron", "mars_gold_ore" to "gold",
        "mars_aluminum_ore" to "aluminum",
        "asteroid_aluminum_ore" to "aluminum", "asteroid_iron_ore" to "iron",
        "venus_aluminum_ore" to "aluminum", "venus_copper_ore" to "copper", "venus_galena_ore" to "lead",
        "venus_tin_ore" to "tin",
        "mercury_iron_ore" to "iron", "mercury_magnesium_ore" to "magnesium", "mercury_nickel_ore" to "nickel",
        "phobos_nickel_ore" to "nickel",
        "europa_aluminum_ore" to "aluminum", "ganymede_magnesium_ore" to "magnesium", "io_copper_ore" to "copper",
        "haumea_aluminum_ore" to "aluminum",
        "miranda_cobalt_ore" to "cobalt", "miranda_iron_ore" to "iron", "miranda_nickel_ore" to "nickel",
        "proxima_b_copper_ore" to "copper", "proxima_b_gold_ore" to "gold", "proxima_b_tin_ore" to "tin",
        "barnarda_c_aluminum_ore" to "aluminum", "barnarda_c_cobalt_ore" to "cobalt",
        "barnarda_c_copper_ore" to "copper", "barnarda_c_gold_ore" to "gold", "barnarda_c_iron_ore" to "iron",
        "barnarda_c_nickel_ore" to "nickel", "barnarda_c_tin_ore" to "tin",
        "barnarda_c1_copper_ore" to "copper", "barnarda_c1_iron_ore" to "iron", "barnarda_c1_tin_ore" to "tin",
    )

    val RAW_ORES = ORES.map { (ore, metal) ->
        item(rawOreId(ore)).tag(Tags.Items.RAW_MATERIALS, ItemTags.create(ResourceLocation.parse("c:raw_materials/$metal")))
    }
}

/** `mars_iron_ore` -> `mars_raw_iron`, `tin_ore` -> `raw_tin`. */
fun rawOreId(ore: String): String {
    val parts = ore.removeSuffix("_ore").split("_")
    return (parts.dropLast(1) + "raw" + parts.last()).joinToString("_")
}

/** Drops this ore's raw item (fortune applies), or the ore itself under silk touch. */
fun <T : BlockEntry<*>> T.dropsRaw() = apply {
    val raw = Foundation.id(rawOreId(id.path))
    dropsOre(Supplier { BuiltInRegistries.ITEM.get(raw) })
}
