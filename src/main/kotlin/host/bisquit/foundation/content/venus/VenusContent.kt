package host.bisquit.foundation.content.venus

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.beam.BeamMachineBlock
import host.bisquit.foundation.content.core.items.dropsRaw
import host.bisquit.foundation.content.description
import host.bisquit.foundation.core.registry.ContentModule
import host.bisquit.foundation.core.registry.Drops
import host.bisquit.foundation.core.registry.SpaceRarity
import host.bisquit.foundation.core.registry.Tab
import host.bisquit.foundation.core.registry.ToolLevel
import host.bisquit.foundation.dungeon.DungeonChestBlock
import host.bisquit.foundation.dungeon.DungeonSpawnerBlock
import host.bisquit.foundation.dungeon.DungeonTier
import host.bisquit.foundation.fixture.ScorchedRockBlock
import host.bisquit.foundation.fixture.VaporSpoutBlock
import host.bisquit.foundation.fixture.VenusWebBlock
import host.bisquit.foundation.fluid.SpaceFluids
import host.bisquit.foundation.power.PowerBlock
import host.bisquit.foundation.power.PowerKind
import host.bisquit.foundation.tool.AtomicBatteryItem
import host.bisquit.foundation.tool.VolcanicPickaxeItem
import host.bisquit.foundation.world.settlement.CrashedProbeBlock
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.util.valueproviders.UniformInt
import net.minecraft.world.item.*
import net.minecraft.world.item.BucketItem
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.DropExperienceBlock
import net.minecraft.world.level.block.SoundType
import net.minecraft.world.level.block.state.BlockBehaviour.Properties
import net.minecraft.world.level.material.MapColor
import net.neoforged.neoforge.event.RegisterGameTestsEvent
import java.util.function.Supplier
import thedarkcolour.kotlinforforge.neoforge.forge.MOD_BUS

internal object VenusContent : ContentModule("venus") {
    init {
        MOD_BUS.addListener { event: RegisterGameTestsEvent ->
            event.register(VenusGameTests::class.java)
        }
    }
    val VENUS_SOFT_ROCK = rareBlock("venus_soft_rock", Properties.of().mapColor(MapColor.STONE).strength(0.9f,
        0.5f).requiresCorrectToolForDrops()).pickaxe(ToolLevel.STONE)
    val VENUS_HARD_ROCK = rareBlock("venus_hard_rock", Properties.of().mapColor(MapColor.STONE).strength(1.5f,
        6f).requiresCorrectToolForDrops()).pickaxe(ToolLevel.STONE)
    val VENUS_VOLCANIC_ROCK = rareBlock("venus_volcanic_rock", Properties.of().mapColor(MapColor.STONE).strength(2.2f,
        0.5f).requiresCorrectToolForDrops()).pickaxe(ToolLevel.STONE)
    val VENUS_PUMICE = rareBlock("venus_pumice", Properties.of().mapColor(MapColor.STONE).strength(2.2f,
        0.5f).requiresCorrectToolForDrops()).pickaxe(ToolLevel.STONE)
    val VENUS_DUNGEON_BRICKS_1 = rareBlock("venus_dungeon_bricks_1", Properties.of().mapColor(MapColor.STONE).strength(4f,
        40f).requiresCorrectToolForDrops()).pickaxe(ToolLevel.ANY)
    val VENUS_DUNGEON_BRICKS_2 = rareBlock("venus_dungeon_bricks_2", Properties.of().mapColor(MapColor.STONE).strength(4f,
        40f).requiresCorrectToolForDrops()).pickaxe(ToolLevel.ANY)
    val VENUS_ALUMINUM_ORE = rareBlock("venus_aluminum_ore", Properties.of().mapColor(MapColor.STONE).strength(5f,
        3f).requiresCorrectToolForDrops()).pickaxe(ToolLevel.ANY).dropsRaw()
    val VENUS_COPPER_ORE = rareBlock("venus_copper_ore", Properties.of().mapColor(MapColor.STONE).strength(5f,
        3f).requiresCorrectToolForDrops()).pickaxe(ToolLevel.ANY).dropsRaw()
    val VENUS_GALENA_ORE = rareBlock("venus_galena_ore", Properties.of().mapColor(MapColor.STONE).strength(5f,
        3f).requiresCorrectToolForDrops()).pickaxe(ToolLevel.ANY).dropsRaw()
    val VENUS_QUARTZ_ORE = rareBlock("venus_quartz_ore") { DropExperienceBlock(UniformInt.of(2, 5), Properties.of().mapColor(MapColor.STONE).strength(5f,
        3f).requiresCorrectToolForDrops()) }.pickaxe(ToolLevel.ANY).drops(Drops.WithLookup { block, lookup -> VenusLoot(lookup).mineral(block, Items.QUARTZ) })
    val VENUS_SILICON_ORE = rareBlock("venus_silicon_ore") { DropExperienceBlock(UniformInt.of(2, 5), Properties.of().mapColor(MapColor.STONE).strength(5f,
        3f).requiresCorrectToolForDrops()) }.pickaxe(ToolLevel.ANY).dropsOre(Supplier { BuiltInRegistries.ITEM.get(Foundation.id("raw_silicon")) })
    val VENUS_TIN_ORE = rareBlock("venus_tin_ore", Properties.of().mapColor(MapColor.STONE).strength(5f,
        3f).requiresCorrectToolForDrops()).pickaxe(ToolLevel.ANY).dropsRaw()
    val LEAD_BLOCK = rareBlock("lead_block", Properties.of().mapColor(MapColor.STONE).strength(2.2f, 0.5f).requiresCorrectToolForDrops()).pickaxe(ToolLevel.ANY)
    val VENUS_SOLAR_ORE = rareBlock("venus_solar_ore", Properties.of().mapColor(MapColor.STONE).strength(5f,
        3f).requiresCorrectToolForDrops()).pickaxe(ToolLevel.ANY).drops(Drops.WithLookup { block, lookup -> VenusLoot(lookup).mineral(block, SOLAR_DUST) })
    val VENUS_VAPOR_SPOUT = rareBlock("venus_vapor_spout") { VaporSpoutBlock(Properties.of().mapColor(MapColor.STONE).strength(4.5f,
        0.5f).requiresCorrectToolForDrops()) }.pickaxe(ToolLevel.STONE).dropsOther(VENUS_SOFT_ROCK)
    val VENUS_BOSS_SPAWNER = rareBlock("venus_boss_spawner", null) { DungeonSpawnerBlock(DungeonTier.VENUS) }.dropsNothing()
    val TIER_3_TREASURE_CHEST = rareBlock("tier_3_treasure_chest", Tab.BLOCKS) { DungeonChestBlock(DungeonTier.VENUS) }.pickaxe()
    val VENUS_WEB_STRING = rareBlock("venus_web_string") { VenusWebBlock(Properties.of().mapColor(MapColor.NONE).noCollission().instabreak()
        .lightLevel { 0 }, false) }.drops(Drops.WithLookup { block, lookup -> VenusLoot(lookup).web(block) })
    val VENUS_GLOWING_WEB_STRING = rareBlock("venus_glowing_web_string") { VenusWebBlock(Properties.of().mapColor(MapColor.NONE).noCollission()
        .instabreak().lightLevel { 15 }, true) }.drops(Drops.WithLookup { block, lookup -> VenusLoot(lookup).web(block) })
    val GEOTHERMAL_GENERATOR = rareBlock("geothermal_generator",
        Tab.MACHINES) { PowerBlock(Properties.of().mapColor(MapColor.METAL).strength(2.5f).sound(SoundType.METAL).requiresCorrectToolForDrops(),
        PowerKind.GEOTHERMAL) }.pickaxe()
    val VENUS_CRASHED_PROBE = rareBlock("venus_crashed_probe", Tab.MACHINES) { CrashedProbeBlock() }.pickaxe()
    val VENUS_SCORCHED_ROCK = rareBlock("venus_scorched_rock") { ScorchedRockBlock(Properties.of().mapColor(MapColor.STONE).strength(0.9f,
        0.5f).requiresCorrectToolForDrops()) }.pickaxe(ToolLevel.ANY)
    val SOLAR_ARRAY_MODULE = rareBlock("solar_array_module",
        Tab.MACHINES) { PowerBlock(Properties.of().mapColor(MapColor.METAL).strength(2.5f).sound(SoundType.METAL).requiresCorrectToolForDrops()
        .noOcclusion(), PowerKind.ARRAY_MODULE) }.pickaxe()
    val SOLAR_ARRAY_CONTROLLER = rareBlock("solar_array_controller",
        Tab.MACHINES) { PowerBlock(Properties.of().mapColor(MapColor.METAL).strength(1f).sound(SoundType.METAL).requiresCorrectToolForDrops()
        .noOcclusion(), PowerKind.ARRAY_CONTROLLER) }.pickaxe()
    val LASER_TURRET = rareBlock("laser_turret",
        Tab.MACHINES) { BeamMachineBlock(Properties.of().mapColor(MapColor.METAL).strength(2.5f).sound(SoundType.METAL).requiresCorrectToolForDrops(),
        false) }.pickaxe()
    val SHIELD_CONTROLLER = item("shield_controller", Item.Properties().rarity(SpaceRarity.SPACE), Tab.ITEMS)
    val LEAD_INGOT = item("lead_ingot", Item.Properties().rarity(SpaceRarity.SPACE), Tab.ITEMS)
    val RADIOISOTOPE_CORE = item("radioisotope_core", Item.Properties().rarity(SpaceRarity.SPACE), Tab.ITEMS)
    val THERMAL_FABRIC = item("thermal_fabric", Item.Properties().rarity(SpaceRarity.SPACE), Tab.ITEMS)
    val SOLAR_DUST = item("solar_dust", Item.Properties().rarity(SpaceRarity.SPACE), Tab.ITEMS)
    val SOLAR_MODULE_2 = item("solar_module_2", Item.Properties().rarity(SpaceRarity.SPACE), Tab.ITEMS)
    val THIN_SOLAR_WAFER = item("thin_solar_wafer", Item.Properties().rarity(SpaceRarity.SPACE), Tab.ITEMS)
    val ISOTHERMAL_HELMET = item("isothermal_helmet", Item.Properties().rarity(SpaceRarity.SPACE).stacksTo(1).description("tier2"), Tab.GEAR)
    val ISOTHERMAL_CHESTPLATE = item("isothermal_chestplate", Item.Properties().rarity(SpaceRarity.SPACE).stacksTo(1).description("tier2"), Tab.GEAR)
    val ISOTHERMAL_LEGGINGS = item("isothermal_leggings", Item.Properties().rarity(SpaceRarity.SPACE).stacksTo(1).description("tier2"), Tab.GEAR)
    val ISOTHERMAL_BOOTS = item("isothermal_boots", Item.Properties().rarity(SpaceRarity.SPACE).stacksTo(1).description("tier2"), Tab.GEAR)
    val VOLCANIC_PICKAXE = item("volcanic_pickaxe", Tab.GEAR) { VolcanicPickaxeItem(VolcanicTier,
        Item.Properties().rarity(SpaceRarity.SPACE).attributes(DiggerItem.createAttributes(VolcanicTier, 1f, -2.8f))) }
    val TIER_3_DUNGEON_KEY = item("tier_3_dungeon_key", Item.Properties().rarity(SpaceRarity.SPACE).stacksTo(1), Tab.ITEMS)
    val ATOMIC_BATTERY = item("atomic_battery", Tab.ITEMS) { AtomicBatteryItem(Item.Properties().rarity(SpaceRarity.SPACE)) }
    val SULPHURIC_ACID_BUCKET = item("sulphuric_acid_bucket", Tab.ITEMS) { BucketItem(SpaceFluids.SULPHURIC_ACID.source.get(),
        Item.Properties().rarity(SpaceRarity.SPACE).stacksTo(1).craftRemainder(Items.BUCKET)) }
    private fun rareBlock(id: String, properties: Properties, tab: Tab? = Tab.BLOCKS) =
        rareBlock(id, tab) { Block(properties) }

    private fun <T : Block> rareBlock(
        id: String,
        tab: Tab? = Tab.BLOCKS,
        blockItem: ((T, Item.Properties) -> BlockItem)? = { block, properties -> BlockItem(block, properties.rarity(SpaceRarity.SPACE)) },
        factory: () -> T,
    ) = block(id, tab, blockItem, factory)
}
