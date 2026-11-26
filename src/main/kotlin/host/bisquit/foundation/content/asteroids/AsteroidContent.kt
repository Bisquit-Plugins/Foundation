package host.bisquit.foundation.content.asteroids

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.beam.BeamMachineBlock
import host.bisquit.foundation.beam.BeamNodeBlock
import host.bisquit.foundation.beam.TelepadPartBlock
import host.bisquit.foundation.content.core.blocks.CoreBlocks
import host.bisquit.foundation.content.core.blocks.decorationLadder
import host.bisquit.foundation.content.core.blocks.decorationShapes
import host.bisquit.foundation.content.core.blocks.ladder
import host.bisquit.foundation.content.core.blocks.ladderOf
import host.bisquit.foundation.content.core.blocks.stairs
import host.bisquit.foundation.content.core.blocks.stairsOf
import host.bisquit.foundation.content.core.blocks.wall
import host.bisquit.foundation.content.core.blocks.wallOf
import host.bisquit.foundation.content.core.items.dropsRaw
import host.bisquit.foundation.content.description
import host.bisquit.foundation.core.registry.ContentModule
import host.bisquit.foundation.core.registry.Drops
import host.bisquit.foundation.core.registry.SpaceRarity
import host.bisquit.foundation.core.registry.Tab
import host.bisquit.foundation.core.registry.ToolLevel
import host.bisquit.foundation.fixture.DenseIceBlock
import host.bisquit.foundation.fixture.WalkwayPipeBlock
import host.bisquit.foundation.fixture.WalkwayWireBlock
import host.bisquit.foundation.fluid.CanisterItem
import host.bisquit.foundation.fluid.SpaceFluids
import host.bisquit.foundation.gadget.GrappleItem
import host.bisquit.foundation.miner.AstroMinerItem
import host.bisquit.foundation.miner.MinerBaseBlock
import host.bisquit.foundation.miner.MinerBaseSingleBlock
import host.bisquit.foundation.rocket.RocketItem
import host.bisquit.foundation.rocket.RocketTier
import host.bisquit.foundation.tool.TitaniumAxeItem
import host.bisquit.foundation.tool.TitaniumSwordItem
import net.minecraft.core.registries.Registries
import net.minecraft.data.recipes.RecipeOutput
import net.minecraft.sounds.SoundEvents
import net.minecraft.util.valueproviders.UniformInt
import net.minecraft.world.item.*
import net.minecraft.world.item.crafting.Ingredient
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.DropExperienceBlock
import net.minecraft.world.level.block.SoundType
import net.minecraft.world.level.block.state.BlockBehaviour.Properties
import net.minecraft.world.level.material.MapColor
import net.neoforged.neoforge.client.model.generators.BlockStateProvider
import net.neoforged.neoforge.event.RegisterGameTestsEvent
import thedarkcolour.kotlinforforge.neoforge.forge.MOD_BUS

internal object AsteroidContent : ContentModule("asteroids") {
    init {
        MOD_BUS.addListener { event: RegisterGameTestsEvent ->
            event.register(AsteroidGameTests::class.java)
        }
    }
    private val armorMaterials = registry(Registries.ARMOR_MATERIAL)
    val TITANIUM_ARMOR = armorMaterials.register("titanium") { ->
        ArmorMaterial(mapOf(ArmorItem.Type.BOOTS to 5, ArmorItem.Type.LEGGINGS to 7,
            ArmorItem.Type.CHESTPLATE to 10, ArmorItem.Type.HELMET to 5), 20, SoundEvents.ARMOR_EQUIP_IRON,
            { Ingredient.of(COMPRESSED_TITANIUM) }, listOf(ArmorMaterial.Layer(Foundation.id("titanium"))), 1f, 0f)
    }
    val ASTEROID_ROCK = rareBlock("asteroid_rock", Properties.of().mapColor(MapColor.STONE).strength(3f,
        0f).requiresCorrectToolForDrops()).pickaxe(ToolLevel.ANY)
    val ASTEROID_ROCK_1 = rareBlock("asteroid_rock_1", Properties.of().mapColor(MapColor.STONE).strength(3f,
        0f).requiresCorrectToolForDrops()).pickaxe(ToolLevel.ANY)
    val ASTEROID_ROCK_2 = rareBlock("asteroid_rock_2", Properties.of().mapColor(MapColor.STONE).strength(3f,
        0f).requiresCorrectToolForDrops()).pickaxe(ToolLevel.ANY)
    val ASTEROID_ALUMINUM_ORE = rareBlock("asteroid_aluminum_ore", Properties.of().mapColor(MapColor.STONE).strength(3f,
        0f).requiresCorrectToolForDrops()).pickaxe(ToolLevel.IRON).dropsRaw()
    val ASTEROID_ILMENITE_ORE = rareBlock("asteroid_ilmenite_ore") { DropExperienceBlock(UniformInt.of(2, 3),
        Properties.of().mapColor(MapColor.STONE).strength(3f,
        0f).requiresCorrectToolForDrops()) }.pickaxe(ToolLevel.DIAMOND).drops(Drops.WithLookup { block, lookup -> AsteroidLoot(lookup).ilmenite(block) })
    val ASTEROID_IRON_ORE = rareBlock("asteroid_iron_ore", Properties.of().mapColor(MapColor.STONE).strength(3f,
        0f).requiresCorrectToolForDrops()).pickaxe(ToolLevel.IRON).dropsRaw()
    val STEEL_DECORATION_BLOCK = rareBlock("steel_decoration_block", Properties.of().mapColor(MapColor.STONE).strength(3f,
        0f).requiresCorrectToolForDrops()).pickaxe(ToolLevel.ANY)
    val STEEL_DECORATION_STAIRS = rareBlock("steel_decoration_stairs") { stairsOf(STEEL_DECORATION_BLOCK) }.pickaxe().stairs()
    val STEEL_DECORATION_WALL = rareBlock("steel_decoration_wall") { wallOf(STEEL_DECORATION_BLOCK) }.pickaxe().wall()
    val STEEL_DECORATION_LADDER = rareBlock("steel_decoration_ladder") { ladderOf(STEEL_DECORATION_BLOCK) }.pickaxe().ladder()
    val TITANIUM_BLOCK = rareBlock("titanium_block", Properties.of().mapColor(MapColor.STONE).strength(3f,
        0f).requiresCorrectToolForDrops()).pickaxe(ToolLevel.ANY)
    val WALKWAY = rareBlock("walkway",
        Tab.MACHINES) { WalkwayBlock(Properties.of().mapColor(MapColor.METAL).strength(1f).sound(SoundType.METAL).requiresCorrectToolForDrops()
        .noOcclusion()) }.pickaxe()
    val HEAVY_ALUMINUM_WIRE_WALKWAY = rareBlock("heavy_aluminum_wire_walkway",
        Tab.MACHINES) { WalkwayWireBlock(Properties.of().mapColor(MapColor.METAL).strength(1f).sound(SoundType.METAL).requiresCorrectToolForDrops()
        .noOcclusion()) }.pickaxe()
    val FLUID_PIPE_WALKWAY = rareBlock("fluid_pipe_walkway",
        Tab.MACHINES) { WalkwayPipeBlock(Properties.of().mapColor(MapColor.METAL).strength(1f).sound(SoundType.METAL).requiresCorrectToolForDrops()
        .noOcclusion()) }.pickaxe()
    val BEAM_REFLECTOR = rareBlock("beam_reflector", Tab.MACHINES) { BeamNodeBlock(Properties.of().mapColor(MapColor.METAL).strength(0f,
        0f).sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion(), false) }.pickaxe()
    val BEAM_RECEIVER = rareBlock("beam_receiver", Tab.MACHINES) { BeamNodeBlock(Properties.of().mapColor(MapColor.METAL).strength(0f,
        0f).sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion(), true) }.pickaxe()
    val SHORT_RANGE_TELEPAD = rareBlock("short_range_telepad", Tab.MACHINES) { BeamMachineBlock(Properties.of().mapColor(MapColor.METAL).strength(3f,
        0f).sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion(), true) }.pickaxe()
    val SHORT_RANGE_TELEPAD_PART = rareBlock("short_range_telepad_part", null,
        null) { TelepadPartBlock(Properties.of().mapColor(MapColor.METAL).strength(0f,
        600000000000000f).sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion()) }.dropsNothing()
    val DENSE_ICE = rareBlock("dense_ice") { DenseIceBlock(Properties.of().mapColor(MapColor.ICE).strength(0.5f).friction(0.98f).sound(SoundType.GLASS)
        .noOcclusion()) }.pickaxe().dropsWithSilkTouch()
    val MINER_BASE = rareBlock("miner_base", Tab.MACHINES) { MinerBaseSingleBlock(Properties.of().mapColor(MapColor.STONE).strength(3f,
        0f).sound(SoundType.METAL).requiresCorrectToolForDrops()) }.pickaxe(ToolLevel.ANY)
    val MINER_BASE_FULL = rareBlock("miner_base_full", null, null) { MinerBaseBlock(Properties.of().mapColor(MapColor.STONE).strength(3f,
        21f).sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion()) }.pickaxe().drops(Drops.Custom { AsteroidLoot.counted(MINER_BASE, 8f) })
    val SPACE_WART = rareBlock("space_wart", null,
        null) { SpaceWartBlock(Properties.of().mapColor(MapColor.PLANT).noCollission().instabreak()
        .sound(SoundType.NETHER_WART)) }.drops(Drops.WithLookup { block, lookup -> AsteroidLoot(lookup).wart(block) })
    val TITANIUM_INGOT = item("titanium_ingot", Item.Properties().rarity(SpaceRarity.SPACE), Tab.ITEMS)
    val TIER_3_ROCKET_ENGINE = item("tier_3_rocket_engine", Item.Properties().rarity(SpaceRarity.SPACE), Tab.ITEMS)
    val TIER_3_ROCKET_FINS = item("tier_3_rocket_fins", Item.Properties().rarity(SpaceRarity.SPACE), Tab.ITEMS)
    val IRON_SHARD = item("iron_shard", Item.Properties().rarity(SpaceRarity.SPACE), Tab.ITEMS)
    val TITANIUM_SHARD = item("titanium_shard", Item.Properties().rarity(SpaceRarity.SPACE), Tab.ITEMS)
    val TIER_3_HEAVY_DUTY_PLATE = item("tier_3_heavy_duty_plate", Item.Properties().rarity(SpaceRarity.SPACE).description("tier3"), Tab.ITEMS)
    val COMPRESSED_TITANIUM = item("compressed_titanium", Item.Properties().rarity(SpaceRarity.SPACE), Tab.ITEMS)
    val THERMAL_CLOTH = item("thermal_cloth", Item.Properties().rarity(SpaceRarity.SPACE), Tab.ITEMS)
    val BEAM_CORE = item("beam_core", Item.Properties().rarity(SpaceRarity.SPACE), Tab.ITEMS)
    val TITANIUM_DUST = item("titanium_dust", Item.Properties().rarity(SpaceRarity.SPACE), Tab.ITEMS)
    val THERMAL_PADDING_HELMET = item("thermal_padding_helmet", Item.Properties().rarity(SpaceRarity.SPACE).stacksTo(1), Tab.GEAR)
    val THERMAL_PADDING_CHESTPLATE = item("thermal_padding_chestplate", Item.Properties().rarity(SpaceRarity.SPACE).stacksTo(1), Tab.GEAR)
    val THERMAL_PADDING_LEGGINGS = item("thermal_padding_leggings", Item.Properties().rarity(SpaceRarity.SPACE).stacksTo(1), Tab.GEAR)
    val THERMAL_PADDING_BOOTS = item("thermal_padding_boots", Item.Properties().rarity(SpaceRarity.SPACE).stacksTo(1), Tab.GEAR)
    val GRAPPLE = item("grapple", Tab.GEAR) { GrappleItem(Item.Properties().rarity(SpaceRarity.SPACE).stacksTo(1)) }
    val ASTRO_MINER = item("astro_miner", Tab.GEAR) { AstroMinerItem(Item.Properties().rarity(SpaceRarity.SPACE).stacksTo(1)) }
    val TIER_3_ROCKET = item("tier_3_rocket", Tab.GEAR) { RocketItem(RocketTier.TIER_3, properties = Item.Properties().rarity(SpaceRarity.SPACE)) }
    val TIER_3_CARGO_ROCKET = item("tier_3_cargo_rocket", Tab.GEAR) { RocketItem(RocketTier.TIER_3, cargoOnly = true,
        properties = Item.Properties().rarity(SpaceRarity.SPACE)) }
    val TIER_3_ROCKET_PREFUELED = item("tier_3_rocket_prefueled", Tab.GEAR) { RocketItem(RocketTier.TIER_3, prefueled = true,
        properties = Item.Properties().rarity(SpaceRarity.SPACE)) }
    val METHANE_CANISTER = item("methane_canister", Tab.ITEMS) { CanisterItem(SpaceFluids.METHANE, Item.Properties().rarity(SpaceRarity.SPACE)) }
    val LIQUID_OXYGEN_CANISTER = item("liquid_oxygen_canister", Tab.ITEMS) { CanisterItem(SpaceFluids.LIQUID_OXYGEN,
        Item.Properties().rarity(SpaceRarity.SPACE)) }
    val LIQUID_NITROGEN_CANISTER = item("liquid_nitrogen_canister", Tab.ITEMS) { CanisterItem(SpaceFluids.LIQUID_NITROGEN,
        Item.Properties().rarity(SpaceRarity.SPACE)) }
    val ATMOSPHERIC_VALVE = item("atmospheric_valve", Item.Properties().rarity(SpaceRarity.SPACE), Tab.ITEMS)
    val HEAVY_NOSE_CONE = item("heavy_nose_cone", Item.Properties().rarity(SpaceRarity.SPACE), Tab.ITEMS)
    val ORION_DRIVE = item("orion_drive", Item.Properties().rarity(SpaceRarity.SPACE), Tab.ITEMS)
    val TITANIUM_HELMET = item("titanium_helmet", Tab.GEAR) { TitaniumArmor(TITANIUM_ARMOR, ArmorItem.Type.HELMET,
        Item.Properties().rarity(SpaceRarity.SPACE).durability(ArmorItem.Type.HELMET.getDurability(26))) }
    val TITANIUM_CHESTPLATE = item("titanium_chestplate", Tab.GEAR) { TitaniumArmor(TITANIUM_ARMOR, ArmorItem.Type.CHESTPLATE,
        Item.Properties().rarity(SpaceRarity.SPACE).durability(ArmorItem.Type.CHESTPLATE.getDurability(26))) }
    val TITANIUM_LEGGINGS = item("titanium_leggings", Tab.GEAR) { TitaniumArmor(TITANIUM_ARMOR, ArmorItem.Type.LEGGINGS,
        Item.Properties().rarity(SpaceRarity.SPACE).durability(ArmorItem.Type.LEGGINGS.getDurability(26))) }
    val TITANIUM_BOOTS = item("titanium_boots", Tab.GEAR) { TitaniumArmor(TITANIUM_ARMOR, ArmorItem.Type.BOOTS,
        Item.Properties().rarity(SpaceRarity.SPACE).durability(ArmorItem.Type.BOOTS.getDurability(26))) }
    val TITANIUM_AXE = item("titanium_axe", Tab.GEAR) { TitaniumAxeItem(TitaniumAxeTier,
        Item.Properties().rarity(SpaceRarity.SPACE).attributes(DiggerItem.createAttributes(TitaniumAxeTier, 4f, -3f))) }
    val TITANIUM_PICKAXE = item("titanium_pickaxe", Tab.GEAR) { PickaxeItem(TitaniumTier,
        Item.Properties().rarity(SpaceRarity.SPACE).attributes(DiggerItem.createAttributes(TitaniumTier, 1f, -2.8f))) }
    val TITANIUM_SHOVEL = item("titanium_shovel", Tab.GEAR) { ShovelItem(TitaniumTier,
        Item.Properties().rarity(SpaceRarity.SPACE).attributes(DiggerItem.createAttributes(TitaniumTier, 1.5f, -3f))) }
    val TITANIUM_HOE = item("titanium_hoe", Tab.GEAR) { HoeItem(TitaniumTier,
        Item.Properties().rarity(SpaceRarity.SPACE).attributes(DiggerItem.createAttributes(TitaniumTier, -4f, 1f))) }
    val TITANIUM_SWORD = item("titanium_sword", Tab.GEAR) { TitaniumSwordItem(TitaniumTier,
        Item.Properties().rarity(SpaceRarity.SPACE).attributes(SwordItem.createAttributes(TitaniumTier, 5f, -2.8f))) }
    val STRANGE_SEED = item("strange_seed", Item.Properties().rarity(SpaceRarity.SPACE), Tab.WIP)
    val STRANGE_SEED_1 = item("strange_seed_1", Item.Properties().rarity(SpaceRarity.SPACE), Tab.WIP)

    override fun recipes(output: RecipeOutput) {
        output.decorationShapes(STEEL_DECORATION_BLOCK, CoreBlocks.STEEL_DECORATION_SLAB, STEEL_DECORATION_STAIRS, STEEL_DECORATION_WALL)
        output.decorationLadder(STEEL_DECORATION_LADDER, STEEL_DECORATION_BLOCK)
    }

    override fun blockStates(provider: BlockStateProvider) {
        provider.decorationShapes(Foundation.id("block/asteroids/asteroid_deco_model"), STEEL_DECORATION_STAIRS, STEEL_DECORATION_WALL)
        provider.decorationLadder(STEEL_DECORATION_LADDER)
    }

    private fun rareBlock(id: String, properties: Properties, tab: Tab? = Tab.BLOCKS) =
        rareBlock(id, tab) { Block(properties) }

    private fun <T : Block> rareBlock(
        id: String,
        tab: Tab? = Tab.BLOCKS,
        blockItem: ((T, Item.Properties) -> BlockItem)? = { block, properties -> BlockItem(block, properties.rarity(SpaceRarity.SPACE)) },
        factory: () -> T,
    ) = block(id, tab, blockItem, factory)
}
