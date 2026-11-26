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
import net.minecraft.world.level.block.LadderBlock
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
        TERRAIN, ORE, STORAGE_BLOCK, BUILDING, SLAB, STAIRS, WALL, LADDER, GLASS, LIGHT, PLANT, SPECIAL_BLOCK, TREASURE_CHEST,
        GENERATOR, ENERGY_STORAGE, CABLE, PROCESSING, OXYGEN, LAUNCH_PAD, LOGISTICS, OTHER_MACHINE,
        RAW, INGOT, PLATE, CIRCUIT, PART, CANISTER, BUCKET, CELL, BATTERY, FOOD, CANNED_FOOD, SCHEMATIC, KEY, MUSIC_DISC, OTHER_ITEM, SPAWN_EGG,
        TOOL, ARMOR, OXYGEN_GEAR, ROCKET, VEHICLE, PARACHUTE, OTHER_GEAR,
    }

    fun sort(event: BuildCreativeModeTabContentsEvent) {
        val key = event.tabKey.location()
        if (key.namespace != Foundation.ID) return
        val tab = Tab.entries.find { it.name.lowercase() == key.path } ?: return
        val parent = event.parentEntries
        val search = event.searchEntries
        val entries = parent.toList() + search.filterNot(parent::contains)
        val first = HashMap<String, Int>()
        entries.forEachIndexed { index, stack -> first.putIfAbsent(family(id(stack)), index) }
        val order = compareBy<ItemStack>({ kind(tab, it) }, { layout(kind(tab, it), id(it)) }, { rank(it) }, { first[family(id(it))] })
        entries.sortedWith(order).forEach { stack ->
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
    private val leading = pads + listOf("blank_schematic", "module_base")
    private val trailing = listOf("license_t4", "license_t5", "license_t6", "schematic_box", "atomic_battery", "infinite_battery", "infinite_oxygen")

    /** Order inside a kind where declaration order is wrong: chests by dungeon tier, then [leading] and [trailing]. */
    private fun rank(stack: ItemStack): Int {
        val chest = ((stack.item as? BlockItem)?.block as? DungeonChestBlock)
        if (chest != null) return chest.tier.ordinal
        val id = id(stack)
        return when (id) {
            in leading -> leading.indexOf(id)
            in trailing -> leading.size + 1 + trailing.indexOf(id)
            else -> leading.size
        }
    }

    /** Bodies from Earth (no prefix) outwards, matched by id prefix. */
    private val bodies = listOf("moon", "mars", "phobos", "asteroid", "venus", "mercury", "ceres", "io", "europa",
        "ganymede", "callisto", "enceladus", "titan", "miranda", "triton", "pluto", "haumea", "barnarda_c", "barnarda_c1",
        "proxima_b", "tauceti_f")
    private val decorationMetals = listOf("tin", "steel", "desh", "aluminum", "copper", "cobalt", "magnesium", "nickel")

    private fun body(id: String) = bodies.indexOfFirst { id.startsWith("${it}_") } + 1

    private val toolMaterials = listOf("steel", "desh", "titanium", "volcanic", "cobalt", "plasma")
    private val toolTypes = listOf(listOf("shovel", "spade"), listOf("pickaxe"), listOf("axe"), listOf("hoe"), listOf("sword"))

    private fun id(stack: ItemStack) = BuiltInRegistries.ITEM.getKey(stack.item).path

    /** Entries that belong next to another one declared elsewhere; stacks sharing an id always stay together. */
    private fun family(id: String) = when (id) {
        "hydroponic_farm" -> "hydroponic_base"
        "temp_shield_control" -> "shield_controller"
        else -> id
    }

    /** Subgroups inside a kind, for kinds whose entries come from several modules declared out of order. */
    private fun layout(kind: Kind, id: String): Int = when (kind) {
        Kind.ORE, Kind.BUILDING, Kind.SLAB, Kind.STAIRS, Kind.WALL, Kind.LADDER -> {
            val metal = decorationMetals.indexOfFirst { id.startsWith("${it}_decoration") }
            when {
                metal >= 0 -> metal
                id.endsWith("machine_frame") -> decorationMetals.size
                else -> decorationMetals.size + 1 + body(id)
            }
        }
        Kind.RAW -> when {
            id.has("plastic") -> 2
            id.startsWith("raw_") -> 0
            else -> 1
        }
        Kind.INGOT -> if (id.has("nugget")) 1 else 0
        Kind.PLATE -> if (id.startsWith("compressed_")) 0 else 1
        Kind.PART -> when {
            id.startsWith("rocket_") && id.has("_tier_") -> 1
            id.has("rocket_engine", "booster", "fins", "nose_cone", "thruster") -> 0
            id.has("ion_engine", "plasma_engine", "sublight_engine", "blackhole_engine", "orion_drive") -> 2
            id.startsWith("buggy_") -> 3
            id.has("solar") -> 4
            id.startsWith("oxygen_") -> 5
            id.endsWith("_fan") -> 6
            id.startsWith("thermal_cloth") -> 7
            id == "thermal_fabric" -> 8
            id == "module_base" || id.startsWith("module_") && id.has("expander", "stabiliser", "speed", "energy") -> 13
            id == "module_smallcanister" -> 11
            id.startsWith("module_") -> 10
            else -> 9
        }
        Kind.TOOL -> toolMaterials.indexOfFirst { id.has(it) } * toolTypes.size + toolTypes.indexOfFirst { names -> names.any { id.has(it) } }
        Kind.ARMOR -> when {
            id.has("sensor_glasses", "jetpack") -> 3
            id.startsWith("space_suit") -> 2
            id.has("thermal") -> 1
            else -> 0
        }
        Kind.GENERATOR -> if (id.has("solar") || id == "panel_controller") 1 else 0
        Kind.ENERGY_STORAGE -> if (id.has("storage")) 0 else 1
        Kind.OXYGEN -> if (id.has("storage_module")) 0 else 1
        Kind.PROCESSING -> when {
            id.has("compressor") -> 0
            id.has("furnace") -> 1
            id.has("fabricator") -> 2
            id.has("refinery", "liquefier", "synthesizer", "electrolyzer", "extractor", "separator") -> 3
            id.has("deconstructor", "recycler") -> 4
            else -> 5
        }
        else -> 0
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
                    block is LadderBlock -> Kind.LADDER
                    id.has("egg", "geyser", "spout", "concealed", "fallen_meteor") -> Kind.SPECIAL_BLOCK
                    id.has("glass") -> Kind.GLASS
                    id.has("lighting_panel", "torch") -> Kind.LIGHT
                    id.endsWith("_ore") -> Kind.ORE
                    id.endsWith("_block") && !id.has("decoration") -> Kind.STORAGE_BLOCK
                    block is BushBlock || block is LeavesBlock || block is CactusBlock || block is VineBlock ||
                        id.has("_log", "leaves", "sapling", "vine", "coral", "algae", "flower", "fern", "tallgrass",
                            "tall_grass", "glow_plant", "light_balls", "web_string", "reeds", "water_grass") -> Kind.PLANT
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
                id.startsWith("music_disc_") -> Kind.MUSIC_DISC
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
                    "sulfur", "onyx", "dolomite", "volcanic_stone", "strange_seed", "tree_juice") || id == "plastic" -> Kind.RAW
                id.has("engine", "booster", "thruster", "fins", "cone", "rocket_", "fan", "vent", "concentrator", "lens", "pole",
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
            Tab.WIP -> when {
                item is BlockItem -> Kind.TERRAIN
                item is TieredItem -> Kind.TOOL
                id.startsWith("music_disc_") -> Kind.MUSIC_DISC
                else -> Kind.OTHER_ITEM
            }
        }
    }
}
