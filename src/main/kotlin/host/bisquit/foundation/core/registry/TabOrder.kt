package host.bisquit.foundation.core.registry

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.dungeon.DungeonChestBlock
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.item.ArmorItem
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.BucketItem
import net.minecraft.world.item.CreativeModeTab.TabVisibility
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.SpawnEggItem
import net.minecraft.world.item.TieredItem
import net.minecraft.world.level.block.BushBlock
import net.minecraft.world.level.block.CactusBlock
import net.minecraft.world.level.block.LeavesBlock
import net.minecraft.world.level.block.SlabBlock
import net.minecraft.world.level.block.StairBlock
import net.minecraft.world.level.block.VineBlock
import net.minecraft.world.level.block.WallBlock
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent

/**
 * Groups the entries of each of this mod's creative tabs by kind (ores together, ingots together, armor together, ...).
 * JEI lists items in creative tab order, so this is its order too. Entries of one kind keep declaration order, which
 * follows the bodies from the Overworld outwards. Runs after every other listener, so items they add are sorted too.
 */
internal object TabOrder {
    private enum class Kind {
        TERRAIN, ORE, STORAGE_BLOCK, BUILDING, SLAB, STAIRS, WALL, GLASS, LIGHT, PLANT, SPECIAL_BLOCK, TREASURE_CHEST,
        GENERATOR, ENERGY_STORAGE, CABLE, PROCESSING, OXYGEN, LAUNCH_PAD, LOGISTICS, OTHER_MACHINE,
        RAW, INGOT, PLATE, CIRCUIT, PART, CANISTER, BUCKET, CELL, BATTERY, FOOD, CANNED_FOOD, SCHEMATIC, KEY, OTHER_ITEM, SPAWN_EGG,
        TOOL, ARMOR, OXYGEN_GEAR, ROCKET, VEHICLE, PARACHUTE, OTHER_GEAR,
    }

    fun sort(event: BuildCreativeModeTabContentsEvent) {
        val key = event.tabKey.location()
        if (key.namespace != Foundation.ID) return
        val tab = Tab.entries.find { it.name.lowercase() == key.path } ?: return
        val parent = event.parentEntries
        val search = event.searchEntries
        val entries = parent.toList() + search.filterNot(parent::contains)
        entries.sortedWith(compareBy({ kind(tab, it) }, { rank(it) })).forEach { stack ->
            val visibility = when {
                stack !in search -> TabVisibility.PARENT_TAB_ONLY
                stack !in parent -> TabVisibility.SEARCH_TAB_ONLY
                else -> TabVisibility.PARENT_AND_SEARCH_TABS
            }
            event.remove(stack, TabVisibility.PARENT_AND_SEARCH_TABS)
            event.accept(stack, visibility)
        }
    }

    private val pads = listOf("landing_pad", "advanced_landing_pad", "buggy_fueling_pad")

    /** Ids that go first or last in their kind, in this order; the rest stay in declaration order between them. */
    private val leading = pads + listOf("blank_schematic")
    private val trailing = listOf("license_t4", "license_t5", "license_t6", "schematic_box")

    /** Order inside a kind where declaration order is wrong: chests by dungeon tier, then [leading] and [trailing]. */
    private fun rank(stack: ItemStack): Int {
        val chest = ((stack.item as? BlockItem)?.block as? DungeonChestBlock)
        if (chest != null) return chest.tier.ordinal
        val id = BuiltInRegistries.ITEM.getKey(stack.item).path
        return when (id) {
            in leading -> leading.indexOf(id)
            in trailing -> leading.size + 1 + trailing.indexOf(id)
            else -> leading.size
        }
    }

    private fun String.has(vararg parts: String) = parts.any { it in this }

    private fun kind(tab: Tab, stack: ItemStack): Kind {
        val item = stack.item
        val id = BuiltInRegistries.ITEM.getKey(item).path
        return when (tab) {
            Tab.BLOCKS -> {
                val block = (item as? BlockItem)?.block
                when {
                    block is DungeonChestBlock -> Kind.TREASURE_CHEST
                    block is SlabBlock -> Kind.SLAB
                    block is StairBlock -> Kind.STAIRS
                    block is WallBlock -> Kind.WALL
                    id.has("egg", "geyser", "spout", "concealed", "fallen_meteor") -> Kind.SPECIAL_BLOCK
                    id.has("glass") -> Kind.GLASS
                    id.has("lighting_panel", "torch") -> Kind.LIGHT
                    id.endsWith("_ore") -> Kind.ORE
                    id.endsWith("_block") && !id.has("decoration") -> Kind.STORAGE_BLOCK
                    block is BushBlock || block is LeavesBlock || block is CactusBlock || block is VineBlock ||
                        id.has("_log", "leaves", "sapling", "vine", "coral", "algae", "flower", "fern", "tallgrass",
                            "tall_grass", "glow_plant", "light_balls", "web_string") -> Kind.PLANT
                    id.has("brick", "decoration", "grating", "frame", "planks", "door", "_top", "_floor") -> Kind.BUILDING
                    else -> Kind.TERRAIN
                }
            }
            Tab.MACHINES -> when {
                id.has("wire", "pipe", "walkway") -> Kind.CABLE
                id.has("oxygen", "air_lock", "terraformer") -> Kind.OXYGEN
                id.has("generator", "solar") || id == "panel_controller" -> Kind.GENERATOR
                id.has("storage_module", "storage_cluster", "energy_pad", "beam_") -> Kind.ENERGY_STORAGE
                id.has("compressor", "furnace", "fabricator", "refinery", "liquefier", "synthesizer", "electrolyzer",
                    "recycler", "assembl", "extractor", "separator", "deconstructor", "workbench", "crafting_table",
                    "applicator", "modification_table") -> Kind.PROCESSING
                id in pads -> Kind.LAUNCH_PAD
                id.has("loader", "fluid_tank", "launch_controller", "parachest", "telepad") -> Kind.LOGISTICS
                else -> Kind.OTHER_MACHINE
            }
            Tab.ITEMS -> when {
                item is SpawnEggItem || id.endsWith("_spawn_egg") -> Kind.SPAWN_EGG
                id.has("schematic", "license_") -> Kind.SCHEMATIC
                id.has("dungeon_key") -> Kind.KEY
                id.has("battery") -> Kind.BATTERY
                id.startsWith("module_") -> Kind.PART
                id.has("canister") -> Kind.CANISTER
                item is BucketItem || id.has("bucket") -> Kind.BUCKET
                id.has("plasma_cell") -> Kind.CELL
                id.startsWith("canned_") || id.startsWith("dehydrated_") -> Kind.CANNED_FOOD
                stack.has(DataComponents.FOOD) -> Kind.FOOD
                id.has("ingot", "nugget") -> Kind.INGOT
                id.startsWith("compressed_") || id.has("heavy_duty_plate", "heavy_plating") -> Kind.PLATE
                id.has("wafer") -> Kind.CIRCUIT
                id.has("raw_", "shard", "fragments", "dust", "crystal", "sapphire", "chunk", "hematite",
                    "sulfur", "onyx", "dolomite", "volcanic_stone", "strange_seed") || id == "plastic" -> Kind.RAW
                id.has("engine", "booster", "fins", "cone", "rocket_", "fan", "vent", "concentrator", "lens", "pole",
                    "canvas", "buggy_", "solar_", "drive", "valve", "core", "cloth", "fabric", "solarflares", "stick") -> Kind.PART
                else -> Kind.OTHER_ITEM
            }
            Tab.GEAR -> when {
                id.has("oxygen") -> Kind.OXYGEN_GEAR
                item is TieredItem || id.has("pickaxe", "axe", "shovel", "spade", "hoe", "sword") -> Kind.TOOL
                item is ArmorItem || id.has("helm", "chestplate", "leggings", "boots") -> Kind.ARMOR
                id.has("rocket") -> Kind.ROCKET
                id.has("buggy", "rover", "astro_miner") -> Kind.VEHICLE
                id.has("parachute") -> Kind.PARACHUTE
                else -> Kind.OTHER_GEAR
            }
        }
    }
}
