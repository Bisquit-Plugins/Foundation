package host.bisquit.foundation.content.gs.items

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.admin.ConfiguredOxygenTank
import host.bisquit.foundation.content.description
import host.bisquit.foundation.core.registry.ContentModule
import host.bisquit.foundation.core.registry.SpaceRarity
import host.bisquit.foundation.core.registry.Tab
import host.bisquit.foundation.energy.BatteryItem
import host.bisquit.foundation.energy.gj
import host.bisquit.foundation.fluid.CanisterItem
import host.bisquit.foundation.fluid.SpaceFluids
import host.bisquit.foundation.rocket.RocketItem
import host.bisquit.foundation.rocket.RocketTier
import host.bisquit.foundation.suit.AnimalCageItem
import host.bisquit.foundation.suit.EmergencyTeleportItem
import host.bisquit.foundation.suit.FanItem
import host.bisquit.foundation.suit.GasExtractorItem
import host.bisquit.foundation.suit.GeologicalScannerItem
import host.bisquit.foundation.suit.GuideBookItem
import host.bisquit.foundation.suit.JetpackItem
import host.bisquit.foundation.suit.Kit
import host.bisquit.foundation.suit.KitItem
import host.bisquit.foundation.suit.PlasmaAxeItem
import host.bisquit.foundation.suit.PlasmaPickaxeItem
import host.bisquit.foundation.suit.PlasmaSwordItem
import host.bisquit.foundation.suit.ShieldControllerItem
import host.bisquit.foundation.suit.SpaceSuitItem
import host.bisquit.foundation.suit.TabletsItem
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.sounds.SoundEvents
import net.minecraft.tags.BlockTags
import net.minecraft.world.item.*
import net.minecraft.world.item.crafting.Ingredient
import net.minecraft.world.item.crafting.RecipeType
import net.neoforged.neoforge.common.SimpleTier
import java.util.function.Supplier

object GsGeneralItems : ContentModule("gs_general_items") {
    private val armorMaterials = registry(Registries.ARMOR_MATERIAL)
    private val suit = armorMaterials.register("space_suit", Supplier { armorMaterial(6, 13, 11, 6, 0) })
    private val light = armorMaterials.register("space_suit_light", Supplier { armorMaterial(3, 6, 7, 3, 0) })
    private val armorCobalt = armorMaterials.register("cobalt", Supplier {
        armorMaterial(2, 5, 6, 2, 9, listOf(ArmorMaterial.Layer(Foundation.id("cobalt")))) {
            Ingredient.of(BuiltInRegistries.ITEM.get(Foundation.id("compressed_steel")))
        }
    })
    private val cobaltTier = SimpleTier(BlockTags.INCORRECT_FOR_IRON_TOOL, 250, 6f, 2f, 14) { Ingredient.EMPTY }
    private val plasmaTier = SimpleTier(BlockTags.INCORRECT_FOR_DIAMOND_TOOL, 1500, 8f, 8f, 0) { Ingredient.EMPTY }

    private fun armorMaterial(
        boots: Int, legs: Int, chest: Int, head: Int, enchantment: Int,
        layers: List<ArmorMaterial.Layer> = emptyList(), repair: () -> Ingredient = { Ingredient.EMPTY },
    ) = ArmorMaterial(
        mapOf(ArmorItem.Type.BOOTS to boots, ArmorItem.Type.LEGGINGS to legs, ArmorItem.Type.CHESTPLATE to chest, ArmorItem.Type.HELMET to head),
        enchantment, SoundEvents.ARMOR_EQUIP_IRON, repair, layers, 0f, 0f,
    )

    val MODULE_SMALLCANISTER = item("module_smallcanister")
    val PART_SOLARFLARES = item("part_solarflares")
    val SOLARFLARES = item("solarflares")
    val DOLOMITE_CRYSTAL = item("dolomite_crystal")
    val DOLOMITE_MEAL = item("dolomite_meal") { BoneMealItem(Item.Properties()) }
    val WAFER_MODERN = item("wafer_modern")
    val HEMATITE = item("hematite")
    val SULFUR = item("sulfur")
    val UNKNOW_CRYSTAL = item("unknow_crystal")
    val ANTIRADIATION_TABLETS = item("antiradiation_tablets") { TabletsItem() }
    val SCHEMATIC_BOX = item("schematic_box") { KitItem(Kit.SCHEMATICS) }
    val MODULE_BASE = item("module_base")
    val VOLCANIC_STONE = item("volcanic_stone") {
        object : Item(Item.Properties()) {
            override fun getBurnTime(stack: ItemStack, recipeType: RecipeType<*>?) = 128000
        }
    }
    val METEORIC_IRON_FRAGMENTS = item("meteoric_iron_fragments")
    val BLANK_SCHEMATIC = item("blank_schematic")
    val URANIUM_FRAGMENTS = item("uranium_fragments")
    val TEMP_SHIELD_CONTROL = item("temp_shield_control") { ShieldControllerItem() }
    val ICE_BUCKET = item("ice_bucket", Item.Properties().stacksTo(1))
    val EMERGENCY_PORTABLE_TELEPORT = item("emergency_portable_teleport") { EmergencyTeleportItem() }
    val GUIDE_BOOK = item("guide_book") { GuideBookItem() }
    val ADVANCED_EMERGENCY_KIT = item("advanced_emergency_kit") { KitItem(Kit.EMERGENCY) }
    val THERMAL_CLOTH_T3 = item("thermal_cloth_t3")
    val THERMAL_CLOTH_T4 = item("thermal_cloth_t4")
    val OXYGEN_ICE_CRYSTAL = item("oxygen_ice_crystal")
    val NITROGEN_ICE_CRYSTAL = item("nitrogen_ice_crystal")
    val METHANE_ICE_CRYSTAL = item("methane_ice_crystal")
    val HYDROGEN_ICE_CRYSTAL = item("hydrogen_ice_crystal")
    val DRY_ICE_CRYSTAL = item("dry_ice_crystal")
    val COLONIST_KIT = item("colonist_kit") { KitItem(Kit.COLONIST) }
    val EMPTY_PLASMA_CELL = item("empty_plasma_cell")
    val FILLED_PLASMA_CELL = item("filled_plasma_cell")
    val WOLF_THERMAL_SUIT = item("wolf_thermal_suit", Item.Properties().stacksTo(1))
    val ANIMAL_CAGE = item("animal_cage") { AnimalCageItem() }
    val IRON_FAN = item("iron_fan") { FanItem(600 * 3) }
    val STEEL_FAN = item("steel_fan") { FanItem(1800 * 3) }
    val PLASTIC_FAN = item("plastic_fan") { FanItem(7200 * 3) }
    val CARBON_FAN = item("carbon_fan") { FanItem(21600 * 3) }
    val RAW_PLASTIC = item("raw_plastic")
    val PLASTIC = item("plastic")
    val COBALTUM_INGOT = item("cobaltum_ingot")
    val COBALTUM_NUGGET = item("cobaltum_nugget")
    val MAGNESIUM_INGOT = item("magnesium_ingot")
    val MAGNESIUM_NUGGET = item("magnesium_nugget")
    val NICKEL_INGOT = item("nickel_ingot")
    val NICKEL_NUGGET = item("nickel_nugget")
    val HEAVY_DUTY_PLATE_TIER_4 = item("heavy_duty_plate_tier_4", Item.Properties().description("gs_tier4"))
    val HEAVY_DUTY_PLATE_TIER_5 = item("heavy_duty_plate_tier_5", Item.Properties().description("gs_tier5"))
    val HEAVY_DUTY_PLATE_TIER_6 = item("heavy_duty_plate_tier_6", Item.Properties().description("gs_tier6"))
    val COMPRESSED_COAL = item("compressed_coal")
    val COMPRESSED_COBALTUM = item("compressed_cobaltum")
    val COMPRESSED_MAGNESIUM = item("compressed_magnesium")
    val COMPRESSED_NICKEL = item("compressed_nickel")
    val COMPRESSED_SDHD120 = item("compressed_sdhd120")
    val MODULE_LANDER_1 = item("module_lander_1", Item.Properties().description("module"))
    val MODULE_LANDER_2 = item("module_lander_2", Item.Properties().description("module"))
    val MODULE_LANDER_3 = item("module_lander_3", Item.Properties().description("module"))
    val MODULE_SMALL_FUELCANISTER = item("module_small_fuelcanister", Item.Properties().description("module"))
    val ION_ENGINE = item("ion_engine", Item.Properties().description("module"))
    val PLASMA_ENGINE = item("plasma_engine", Item.Properties().description("module"))
    val SUBLIGHT_ENGINE = item("sublight_engine", Item.Properties().description("module"))
    val BLACKHOLE_ENGINE = item("blackhole_engine", Item.Properties().description("module"))
    val LICENSE_T4 = item("license_t4", Item.Properties().description("module", "gs_tier4"))
    val LICENSE_T5 = item("license_t5", Item.Properties().description("module", "gs_tier5"))
    val LICENSE_T6 = item("license_t6", Item.Properties().description("module", "gs_tier6"))
    val ROCKET_CONE_TIER_3 = item("rocket_cone_tier_3", Item.Properties().description("gs_tier3"))
    val ROCKET_BODY_TIER_3 = item("rocket_body_tier_3", Item.Properties().description("gs_tier3"))
    val ROCKET_ENGINE_TIER_3 = item("rocket_engine_tier_3", Item.Properties().description("gs_tier3"))
    val ROCKET_BOOSTER_TIER_3 = item("rocket_booster_tier_3", Item.Properties().description("gs_tier3"))
    val ROCKET_STABILISER_TIER_3 = item("rocket_stabiliser_tier_3", Item.Properties().description("gs_tier3"))
    val ROCKET_CONE_TIER_4 = item("rocket_cone_tier_4", Item.Properties().description("gs_tier4"))
    val ROCKET_BODY_TIER_4 = item("rocket_body_tier_4", Item.Properties().description("gs_tier4"))
    val ROCKET_ENGINE_TIER_4 = item("rocket_engine_tier_4", Item.Properties().description("gs_tier4"))
    val ROCKET_BOOSTER_TIER_4 = item("rocket_booster_tier_4", Item.Properties().description("gs_tier4"))
    val ROCKET_STABILISER_TIER_4 = item("rocket_stabiliser_tier_4", Item.Properties().description("gs_tier4"))
    val ROCKET_CONE_TIER_5 = item("rocket_cone_tier_5", Item.Properties().description("gs_tier5"))
    val ROCKET_BODY_TIER_5 = item("rocket_body_tier_5", Item.Properties().description("gs_tier5"))
    val ROCKET_ENGINE_TIER_5 = item("rocket_engine_tier_5", Item.Properties().description("gs_tier5"))
    val ROCKET_BOOSTER_TIER_5 = item("rocket_booster_tier_5", Item.Properties().description("gs_tier5"))
    val ROCKET_STABILISER_TIER_5 = item("rocket_stabiliser_tier_5", Item.Properties().description("gs_tier5"))
    val ROCKET_CONE_TIER_6 = item("rocket_cone_tier_6", Item.Properties().description("gs_tier6"))
    val ROCKET_BODY_TIER_6 = item("rocket_body_tier_6", Item.Properties().description("gs_tier6"))
    val ROCKET_ENGINE_TIER_6 = item("rocket_engine_tier_6", Item.Properties().description("gs_tier6"))
    val ROCKET_BOOSTER_TIER_6 = item("rocket_booster_tier_6", Item.Properties().description("gs_tier6"))
    val ROCKET_STABILISER_TIER_6 = item("rocket_stabiliser_tier_6", Item.Properties().description("gs_tier6"))
    val SCHEMATIC_CONE = item("schematic_cone", Item.Properties().rarity(SpaceRarity.SPACE).stacksTo(1).description("schematic_cone"))
    val SCHEMATIC_BODY = item("schematic_body", Item.Properties().rarity(SpaceRarity.SPACE).stacksTo(1).description("schematic_body"))
    val SCHEMATIC_ENGINE = item("schematic_engine", Item.Properties().rarity(SpaceRarity.SPACE).stacksTo(1).description("schematic_engine"))
    val SCHEMATIC_BOOSTER = item("schematic_booster", Item.Properties().rarity(SpaceRarity.SPACE).stacksTo(1).description("schematic_booster"))
    val SCHEMATIC_STABILISER = item("schematic_stabiliser", Item.Properties().rarity(SpaceRarity.SPACE).stacksTo(1).description("schematic_stabiliser"))
    val SCHEMATIC_OXYGEN_TANK = item("schematic_oxygen_tank", Item.Properties().rarity(SpaceRarity.SPACE).stacksTo(1).description("schematic_oxygen_tank"))
    val SCHEMATIC_PORT_NUCLEAR_REACTOR = item("schematic_port_nuclear_reactor",
        Item.Properties().rarity(SpaceRarity.SPACE).stacksTo(1).description("schematic_port_nuclear_reactor"))
    val DUNGEON_KEY_TIER_4 = item("dungeon_key_tier_4", Item.Properties().stacksTo(1).description("gs_tier4"))
    val DUNGEON_KEY_TIER_5 = item("dungeon_key_tier_5", Item.Properties().stacksTo(1).description("gs_tier5"))
    val MODULE_EXPANDER = item("module_expander", Item.Properties().stacksTo(8))
    val MODULE_STABILISER = item("module_stabiliser", Item.Properties().stacksTo(8))
    val MODULE_SPEED = item("module_speed", Item.Properties().stacksTo(8))
    val MODULE_ENERGY = item("module_energy", Item.Properties().stacksTo(8))
    val THERMAL_HELM_TIER_3 = item("thermal_helm_tier_3", Item.Properties().stacksTo(1).description("gs_tier3"), Tab.GEAR)
    val THERMAL_CHESTPLATE_TIER_3 = item("thermal_chestplate_tier_3", Item.Properties().stacksTo(1).description("gs_tier3"), Tab.GEAR)
    val THERMAL_LEGGINGS_TIER_3 = item("thermal_leggings_tier_3", Item.Properties().stacksTo(1).description("gs_tier3"), Tab.GEAR)
    val THERMAL_BOOTS_TIER_3 = item("thermal_boots_tier_3", Item.Properties().stacksTo(1).description("gs_tier3"), Tab.GEAR)
    val THERMAL_HELM_TIER_4 = item("thermal_helm_tier_4", Item.Properties().stacksTo(1).description("gs_tier4"), Tab.GEAR)
    val THERMAL_CHESTPLATE_TIER_4 = item("thermal_chestplate_tier_4", Item.Properties().stacksTo(1).description("gs_tier4"), Tab.GEAR)
    val THERMAL_LEGGINGS_TIER_4 = item("thermal_leggings_tier_4", Item.Properties().stacksTo(1).description("gs_tier4"), Tab.GEAR)
    val THERMAL_BOOTS_TIER_4 = item("thermal_boots_tier_4", Item.Properties().stacksTo(1).description("gs_tier4"), Tab.GEAR)
    val ADVANCED_BATTERY = item("advanced_battery") { BatteryItem(Item.Properties().stacksTo(1), gj(60000)) }
    val MODERN_BATTERY = item("modern_battery") { BatteryItem(Item.Properties().stacksTo(1), gj(120000)) }
    val EXTRA_BATTERY = item("extra_battery") { BatteryItem(Item.Properties().stacksTo(1), gj(180000)) }
    val ULTIMATE_BATTERY = item("ultimate_battery") { BatteryItem(Item.Properties().stacksTo(1), gj(300000)) }
    val HYDROGEN_CANISTER = item("hydrogen_canister") { CanisterItem(SpaceFluids.HYDROGEN, Item.Properties()) }
    val ETHANE_CANISTER = item("ethane_canister") { CanisterItem(SpaceFluids.ETHANE, Item.Properties()) }
    val EM_CANISTER = item("em_canister") { CanisterItem(SpaceFluids.LIQUID_ETHANE_METHANE, Item.Properties()) }
    val HELIUM_CANISTER = item("helium_canister") { CanisterItem(SpaceFluids.HELIUM_3, Item.Properties()) }
    val HH_CANISTER = item("hh_canister") { CanisterItem(SpaceFluids.HELIUM_HYDROGEN, Item.Properties()) }
    val NATUREGAS_CANISTER = item("naturegas_canister") { CanisterItem(SpaceFluids.NATURAL_GAS, Item.Properties()) }
    val OXYGEN_TANK_4 = item("oxygen_tank_4") { ConfiguredOxygenTank(Item.Properties().rarity(SpaceRarity.SPACE).durability(3500).setNoRepair(),
        AdminConfig.storageOxygenTankTier4) }
    val OXYGEN_TANK_5 = item("oxygen_tank_5") { ConfiguredOxygenTank(Item.Properties().rarity(SpaceRarity.SPACE).durability(4000).setNoRepair(),
        AdminConfig.storageOxygenTankTier5) }
    val OXYGEN_TANK_6 = item("oxygen_tank_6") { ConfiguredOxygenTank(Item.Properties().rarity(SpaceRarity.SPACE).durability(4500).setNoRepair(),
        AdminConfig.storageOxygenTankTier6) }
    val OXYGEN_TANK_EPP_1 = item("oxygen_tank_epp_1") { ConfiguredOxygenTank(Item.Properties().rarity(SpaceRarity.SPACE).durability(2500).setNoRepair(),
        AdminConfig.storageOxygenTankTierEPP) }
    val GEO_SCANNER = item("geo_scanner") { GeologicalScannerItem() }
    val GAS_EXTRACTOR = item("gas_extractor") { GasExtractorItem() }
    val ROCKET_TIER_4 = item("rocket_tier_4", Tab.GEAR) { RocketItem(RocketTier.TIER_4, properties = Item.Properties().rarity(SpaceRarity.SPACE)) }
    val ROCKET_TIER_4_INVENTORY_27 = item("rocket_tier_4_inventory_27", Tab.GEAR) { RocketItem(RocketTier.TIER_4, 18,
        properties = Item.Properties().rarity(SpaceRarity.SPACE)) }
    val ROCKET_TIER_4_INVENTORY_36 = item("rocket_tier_4_inventory_36", Tab.GEAR) { RocketItem(RocketTier.TIER_4, 36,
        properties = Item.Properties().rarity(SpaceRarity.SPACE)) }
    val ROCKET_TIER_4_INVENTORY_54 = item("rocket_tier_4_inventory_54", Tab.GEAR) { RocketItem(RocketTier.TIER_4, 54,
        properties = Item.Properties().rarity(SpaceRarity.SPACE)) }
    val ROCKET_TIER_4_PREFUELED = item("rocket_tier_4_prefueled", Tab.GEAR) { RocketItem(RocketTier.TIER_4, prefueled = true,
        properties = Item.Properties().rarity(SpaceRarity.SPACE)) }
    val ROCKET_TIER_5 = item("rocket_tier_5", Tab.GEAR) { RocketItem(RocketTier.TIER_5, properties = Item.Properties().rarity(SpaceRarity.SPACE)) }
    val ROCKET_TIER_5_INVENTORY_27 = item("rocket_tier_5_inventory_27", Tab.GEAR) { RocketItem(RocketTier.TIER_5, 18,
        properties = Item.Properties().rarity(SpaceRarity.SPACE)) }
    val ROCKET_TIER_5_INVENTORY_36 = item("rocket_tier_5_inventory_36", Tab.GEAR) { RocketItem(RocketTier.TIER_5, 36,
        properties = Item.Properties().rarity(SpaceRarity.SPACE)) }
    val ROCKET_TIER_5_INVENTORY_54 = item("rocket_tier_5_inventory_54", Tab.GEAR) { RocketItem(RocketTier.TIER_5, 54,
        properties = Item.Properties().rarity(SpaceRarity.SPACE)) }
    val ROCKET_TIER_5_PREFUELED = item("rocket_tier_5_prefueled", Tab.GEAR) { RocketItem(RocketTier.TIER_5, prefueled = true,
        properties = Item.Properties().rarity(SpaceRarity.SPACE)) }
    val ROCKET_TIER_6 = item("rocket_tier_6", Tab.GEAR) { RocketItem(RocketTier.TIER_6, properties = Item.Properties().rarity(SpaceRarity.SPACE)) }
    val ROCKET_TIER_6_INVENTORY_27 = item("rocket_tier_6_inventory_27", Tab.GEAR) { RocketItem(RocketTier.TIER_6, 18,
        properties = Item.Properties().rarity(SpaceRarity.SPACE)) }
    val ROCKET_TIER_6_INVENTORY_36 = item("rocket_tier_6_inventory_36", Tab.GEAR) { RocketItem(RocketTier.TIER_6, 36,
        properties = Item.Properties().rarity(SpaceRarity.SPACE)) }
    val ROCKET_TIER_6_INVENTORY_54 = item("rocket_tier_6_inventory_54", Tab.GEAR) { RocketItem(RocketTier.TIER_6, 54,
        properties = Item.Properties().rarity(SpaceRarity.SPACE)) }
    val ROCKET_TIER_6_PREFUELED = item("rocket_tier_6_prefueled", Tab.GEAR) { RocketItem(RocketTier.TIER_6, prefueled = true,
        properties = Item.Properties().rarity(SpaceRarity.SPACE)) }
    val COBALT_SWORD = item("cobalt_sword", Tab.GEAR) { SwordItem(cobaltTier, Item.Properties().attributes(SwordItem.createAttributes(cobaltTier, 3, -2.4f))) }
    val COBALT_AXE = item("cobalt_axe", Tab.GEAR) { AxeItem(cobaltTier, Item.Properties().attributes(AxeItem.createAttributes(cobaltTier, 2f, -3f))) }
    val COBALT_SPADE = item("cobalt_spade", Tab.GEAR) { ShovelItem(cobaltTier, Item.Properties().attributes(ShovelItem.createAttributes(cobaltTier, 1.5f,
        -3f))) }
    val COBALT_HOE = item("cobalt_hoe", Tab.GEAR) { HoeItem(cobaltTier, Item.Properties().attributes(HoeItem.createAttributes(cobaltTier, -2f, -1f))) }
    val COBALT_PICKAXE = item("cobalt_pickaxe", Tab.GEAR) { PickaxeItem(cobaltTier, Item.Properties().attributes(PickaxeItem.createAttributes(cobaltTier,
        1f, -2.8f))) }
    val PLASMA_SWORD = item("plasma_sword", Tab.GEAR) { PlasmaSwordItem(plasmaTier, Item.Properties().attributes(SwordItem.createAttributes(plasmaTier, 3,
        -2.4f))) }
    val PLASMA_AXE = item("plasma_axe", Tab.GEAR) { PlasmaAxeItem(plasmaTier, Item.Properties().attributes(AxeItem.createAttributes(plasmaTier, 0f, -3f))) }
    val PLASMA_PICKAXE = item("plasma_pickaxe", Tab.GEAR) { PlasmaPickaxeItem(plasmaTier,
        Item.Properties().attributes(PickaxeItem.createAttributes(plasmaTier, 1f, -2.8f))) }
    val SPACE_SUIT_HEAD = item("space_suit_head", Tab.GEAR) { SpaceSuitItem(suit, ArmorItem.Type.HELMET) }
    val SPACE_SUIT_CHEST = item("space_suit_chest", Tab.GEAR) { SpaceSuitItem(suit, ArmorItem.Type.CHESTPLATE) }
    val SPACE_SUIT_LEGS = item("space_suit_legs", Tab.GEAR) { SpaceSuitItem(suit, ArmorItem.Type.LEGGINGS) }
    val SPACE_SUIT_FEET = item("space_suit_feet", Tab.GEAR) { SpaceSuitItem(suit, ArmorItem.Type.BOOTS) }
    val SPACE_SUIT_LIGHT_HEAD = item("space_suit_light_head", Tab.GEAR) { SpaceSuitItem(light, ArmorItem.Type.HELMET, true) }
    val SPACE_SUIT_LIGHT_CHEST = item("space_suit_light_chest", Tab.GEAR) { SpaceSuitItem(light, ArmorItem.Type.CHESTPLATE, true) }
    val SPACE_SUIT_LIGHT_LEGS = item("space_suit_light_legs", Tab.GEAR) { SpaceSuitItem(light, ArmorItem.Type.LEGGINGS, true) }
    val SPACE_SUIT_LIGHT_FEET = item("space_suit_light_feet", Tab.GEAR) { SpaceSuitItem(light, ArmorItem.Type.BOOTS, true) }
    val COBALT_HELMET = item("cobalt_helmet", Tab.GEAR) { ArmorItem(armorCobalt, ArmorItem.Type.HELMET, Item.Properties().durability(143)) }
    val COBALT_CHEST = item("cobalt_chest", Tab.GEAR) { ArmorItem(armorCobalt, ArmorItem.Type.CHESTPLATE, Item.Properties().durability(208)) }
    val COBALT_LEGS = item("cobalt_legs", Tab.GEAR) { ArmorItem(armorCobalt, ArmorItem.Type.LEGGINGS, Item.Properties().durability(195)) }
    val COBALT_BOOTS = item("cobalt_boots", Tab.GEAR) { ArmorItem(armorCobalt, ArmorItem.Type.BOOTS, Item.Properties().durability(169)) }
    val JETPACK = item("jetpack", Tab.GEAR) { JetpackItem(suit) }
}
