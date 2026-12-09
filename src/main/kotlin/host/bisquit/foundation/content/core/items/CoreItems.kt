package host.bisquit.foundation.content.core.items

import host.bisquit.foundation.content.OxygenTankItem
import host.bisquit.foundation.content.armorMaterial
import host.bisquit.foundation.content.description
import host.bisquit.foundation.content.equipmentAsset
import host.bisquit.foundation.content.repairsArmor
import host.bisquit.foundation.content.toolMaterial
import host.bisquit.foundation.content.gs.exo.yellowFruitFood
import host.bisquit.foundation.core.registry.ContentModule
import host.bisquit.foundation.core.registry.SpaceRarity
import host.bisquit.foundation.core.registry.Tab
import host.bisquit.foundation.energy.BatteryItem
import host.bisquit.foundation.energy.InfiniteBatteryItem
import host.bisquit.foundation.fluid.CanisterItem
import host.bisquit.foundation.fluid.SpaceFluids
import host.bisquit.foundation.gadget.FlagItem
import host.bisquit.foundation.gadget.MeteorChunkItem
import host.bisquit.foundation.rocket.RocketItem
import host.bisquit.foundation.rocket.RocketTier
import host.bisquit.foundation.tool.DungeonFinderItem
import host.bisquit.foundation.tool.FrequencyModuleItem
import host.bisquit.foundation.tool.PrelaunchChecklistItem
import host.bisquit.foundation.tool.SensorGlassesItem
import host.bisquit.foundation.tool.StandardWrenchItem
import host.bisquit.foundation.utility.EmergencyKitItem
import host.bisquit.foundation.vehicle.VehicleItem
import host.bisquit.foundation.vehicle.VehicleKind
import net.minecraft.ChatFormatting
import net.minecraft.client.data.models.BlockModelGenerators
import net.minecraft.client.data.models.ItemModelGenerators
import net.minecraft.client.data.models.model.ModelTemplates
import net.minecraft.core.component.DataComponents
import net.minecraft.network.chat.Component
import net.minecraft.sounds.SoundEvents
import net.minecraft.tags.BlockTags
import net.minecraft.world.food.FoodProperties
import net.minecraft.world.food.Foods
import net.minecraft.world.item.BucketItem
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemInstance
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.ItemStackTemplate
import net.minecraft.world.item.Items
import net.minecraft.world.item.TooltipFlag
import net.minecraft.world.item.component.Consumable
import net.minecraft.world.item.component.Consumables
import net.minecraft.world.item.component.TooltipDisplay
import net.minecraft.world.item.equipment.ArmorType
import net.minecraft.world.item.equipment.Equippable
import java.util.function.Consumer

val coreItemModules: List<ContentModule> = listOf(CoreItems, RawOres, MusicDiscs)

object CoreItems : ContentModule("core_items") {
    private val steelArmor = armorMaterial("steel", 30, listOf(3, 8, 6, 3), 9, toughness = 1f, repair = repairsArmor("steel"))
    private val steelTools = toolMaterial(BlockTags.INCORRECT_FOR_DIAMOND_TOOL, 768, 5f, 2f, 8)

    val SINGLE_SOLAR_MODULE = item("single_solar_module", properties())
    val FULL_SOLAR_PANEL = item("full_solar_panel", properties())
    val RAW_SILICON = item("raw_silicon", properties())
    val COPPER_INGOT = item("copper_ingot", properties())
    val TIN_INGOT = item("tin_ingot", properties())
    val ALUMINUM_INGOT = item("aluminum_ingot", properties())
    val COMPRESSED_COPPER = item("compressed_copper", properties())
    val COMPRESSED_TIN = item("compressed_tin", properties())
    val COMPRESSED_ALUMINUM = item("compressed_aluminum", properties())
    val COMPRESSED_STEEL = item("compressed_steel", properties()).tag(repairsArmor("steel"), repairsArmor("cobalt"))
    val COMPRESSED_BRONZE = item("compressed_bronze", properties())
    val COMPRESSED_IRON = item("compressed_iron", properties())
    val SOLAR_WAFER = item("solar_wafer", properties())
    val BASIC_WAFER = item("basic_wafer", properties())
    val ADVANCED_WAFER = item("advanced_wafer", properties())
    val FREQUENCY_MODULE = item("frequency_module", Tab.GEAR) { FrequencyModuleItem(properties()) }
    val AMBIENT_THERMAL_CONTROLLER = item("ambient_thermal_controller", properties())
    val METEORIC_IRON_INGOT = item("meteoric_iron_ingot", properties())
    val COMPRESSED_METEORIC_IRON = item("compressed_meteoric_iron", properties())
    val LUNAR_SAPPHIRE = item("lunar_sapphire", properties().description("lunar_sapphire"))
    val RAW_METEORIC_IRON = item("raw_meteoric_iron", properties())
    val TIN_CANISTER = item("tin_canister", properties())
    val COPPER_CANISTER = item("copper_canister", properties())
    val OXYGEN_VENT = item("oxygen_vent", properties())
    val OXYGEN_FAN = item("oxygen_fan", properties())
    val OXYGEN_CONCENTRATOR = item("oxygen_concentrator", properties())
    val HEAVY_PLATING = item("heavy_plating", properties().description("tier1"))
    val TIER_1_ROCKET_ENGINE = item("tier_1_rocket_engine", properties())
    val TIER_1_BOOSTER = item("tier_1_booster", properties())
    val RCS_THRUSTER = item("rcs_thruster", properties())
    val ROCKET_FINS = item("rocket_fins", properties())
    val NOSE_CONE = item("nose_cone", properties())
    val SENSOR_LENS = item("sensor_lens", properties())
    val STEEL_POLE = item("steel_pole", properties())
    val CANVAS = item("canvas", properties())
    val BUGGY_WHEEL = item("buggy_wheel", properties().stacksTo(1))
    val BUGGY_SEAT = item("buggy_seat", properties().stacksTo(1))
    val BUGGY_STORAGE = item("buggy_storage", properties().stacksTo(1))

    private val cheeseSlice = food(2, 0.1f)
    private val burgerBun = food(4, 0.8f)
    private val cookedBeefPatty = food(4, 0.6f)
    private val cheeseburger = food(14, 1f)
    private val cheeseCurd = food(1, 0.1f)

    val DEHYDRATED_APPLE = food("dehydrated_apple", food(8, 0.3f), canned = true)
    val DEHYDRATED_CARROT = food("dehydrated_carrot", food(8, 0.6f), canned = true)
    val DEHYDRATED_MELON = food("dehydrated_melon", food(4, 0.3f), canned = true)
    val DEHYDRATED_POTATO = food("dehydrated_potato", food(2, 0.3f), canned = true)
    val CHEESE_SLICE = food("cheese_slice", cheeseSlice)
    val BURGER_BUN = food("burger_bun", burgerBun)
    val RAW_BEEF_PATTY = food("raw_beef_patty", food(2, 0.3f))
    val COOKED_BEEF_PATTY = food("cooked_beef_patty", cookedBeefPatty)
    val CHEESEBURGER = food("cheeseburger", cheeseburger)
    val CANNED_BEEF = food("canned_beef", food(8, 0.6f), canned = true)
    val CHEESE_CURD = food("cheese_curd", cheeseCurd)

    /** Canned vanilla and space foods: twice as filling as the food inside, with the same effects, leaving a tin canister. */
    val CANNED_FOODS = listOf(
        Triple("mushroom_stew", Foods.MUSHROOM_STEW, Consumables.DEFAULT_FOOD), Triple("bread", Foods.BREAD, Consumables.DEFAULT_FOOD),
        Triple("porkchop", Foods.PORKCHOP, Consumables.DEFAULT_FOOD), Triple("cooked_porkchop", Foods.COOKED_PORKCHOP, Consumables.DEFAULT_FOOD),
        Triple("golden_apple", Foods.GOLDEN_APPLE, Consumables.GOLDEN_APPLE),
        Triple("enchanted_golden_apple", Foods.ENCHANTED_GOLDEN_APPLE, Consumables.ENCHANTED_GOLDEN_APPLE),
        Triple("cod", Foods.COD, Consumables.DEFAULT_FOOD), Triple("cooked_cod", Foods.COOKED_COD, Consumables.DEFAULT_FOOD),
        Triple("salmon", Foods.SALMON, Consumables.DEFAULT_FOOD), Triple("cooked_salmon", Foods.COOKED_SALMON, Consumables.DEFAULT_FOOD),
        Triple("tropical_fish", Foods.TROPICAL_FISH, Consumables.DEFAULT_FOOD), Triple("pufferfish", Foods.PUFFERFISH, Consumables.PUFFERFISH),
        Triple("cookie", Foods.COOKIE, Consumables.DEFAULT_FOOD), Triple("dried_kelp", Foods.DRIED_KELP, Consumables.DRIED_KELP),
        Triple("cooked_beef", Foods.COOKED_BEEF, Consumables.DEFAULT_FOOD),
        Triple("chicken", Foods.CHICKEN, Consumables.CHICKEN), Triple("cooked_chicken", Foods.COOKED_CHICKEN, Consumables.DEFAULT_FOOD),
        Triple("rotten_flesh", Foods.ROTTEN_FLESH, Consumables.ROTTEN_FLESH), Triple("spider_eye", Foods.SPIDER_EYE, Consumables.SPIDER_EYE),
        Triple("baked_potato", Foods.BAKED_POTATO, Consumables.DEFAULT_FOOD),
        Triple("poisonous_potato", Foods.POISONOUS_POTATO, Consumables.POISONOUS_POTATO),
        Triple("golden_carrot", Foods.GOLDEN_CARROT, Consumables.DEFAULT_FOOD), Triple("pumpkin_pie", Foods.PUMPKIN_PIE, Consumables.DEFAULT_FOOD),
        Triple("rabbit", Foods.RABBIT, Consumables.DEFAULT_FOOD), Triple("cooked_rabbit", Foods.COOKED_RABBIT, Consumables.DEFAULT_FOOD),
        Triple("rabbit_stew", Foods.RABBIT_STEW, Consumables.DEFAULT_FOOD),
        Triple("mutton", Foods.MUTTON, Consumables.DEFAULT_FOOD), Triple("cooked_mutton", Foods.COOKED_MUTTON, Consumables.DEFAULT_FOOD),
        Triple("beetroot", Foods.BEETROOT, Consumables.DEFAULT_FOOD), Triple("beetroot_soup", Foods.BEETROOT_SOUP, Consumables.DEFAULT_FOOD),
        Triple("sweet_berries", Foods.SWEET_BERRIES, Consumables.DEFAULT_FOOD), Triple("glow_berries", Foods.GLOW_BERRIES, Consumables.DEFAULT_FOOD),
        Triple("honey_bottle", Foods.HONEY_BOTTLE, Consumables.HONEY_BOTTLE),
        Triple("cheese_slice", cheeseSlice, Consumables.DEFAULT_FOOD), Triple("cheese_curd", cheeseCurd, Consumables.DEFAULT_FOOD),
        Triple("burger_bun", burgerBun, Consumables.DEFAULT_FOOD), Triple("cooked_beef_patty", cookedBeefPatty, Consumables.DEFAULT_FOOD),
        Triple("cheeseburger", cheeseburger, Consumables.DEFAULT_FOOD), Triple("barnarda_c_yellow_fruits", yellowFruitFood, Consumables.DEFAULT_FOOD),
    ).map { (food, base, consumable) -> canned("canned_$food", glint = food == "enchanted_golden_apple", base, consumable) }

    val STEEL_PICKAXE = item("steel_pickaxe", Tab.GEAR) { Item(properties().pickaxe(steelTools, 1f, -2.8f)) }
    val STEEL_AXE = item("steel_axe", Tab.GEAR) { Item(properties().axe(steelTools, 4f, -3f)) }
    val STEEL_SHOVEL = item("steel_shovel", Tab.GEAR) { Item(properties().shovel(steelTools, 1.5f, -3f)) }
    val STEEL_HOE = item("steel_hoe", Tab.GEAR) { Item(properties().hoe(steelTools, -2f, 0f)) }
    val STEEL_SWORD = item("steel_sword", Tab.GEAR) { Item(properties().sword(steelTools, 3f, -2.4f)) }
    val STEEL_HELMET = item("steel_helmet", Tab.GEAR) { Item(properties().humanoidArmor(steelArmor, ArmorType.HELMET)) }
    val STEEL_CHESTPLATE = item("steel_chestplate", Tab.GEAR) { Item(properties().humanoidArmor(steelArmor, ArmorType.CHESTPLATE)) }
    val STEEL_LEGGINGS = item("steel_leggings", Tab.GEAR) { Item(properties().humanoidArmor(steelArmor, ArmorType.LEGGINGS)) }
    val STEEL_BOOTS = item("steel_boots", Tab.GEAR) { Item(properties().humanoidArmor(steelArmor, ArmorType.BOOTS)) }

    /** A helmet without armor points that is never enchanted or repaired. */
    val SENSOR_GLASSES = item("sensor_glasses", Tab.GEAR) {
        SensorGlassesItem(properties().durability(2200).component(DataComponents.EQUIPPABLE, Equippable.builder(ArmorType.HELMET.slot)
            .setEquipSound(SoundEvents.ARMOR_EQUIP_IRON).setAsset(equipmentAsset("sensor_glasses")).build()))
    }

    val OXYGEN_MASK = item("oxygen_mask", properties(), Tab.GEAR)
    val OXYGEN_GEAR = item("oxygen_gear", properties(), Tab.GEAR)
    val LIGHT_OXYGEN_TANK = item("light_oxygen_tank", Tab.GEAR) { OxygenTankItem(properties().durability(900)) }
    val MEDIUM_OXYGEN_TANK = item("medium_oxygen_tank", Tab.GEAR) { OxygenTankItem(properties().durability(1800)) }
    val HEAVY_OXYGEN_TANK = item("heavy_oxygen_tank", Tab.GEAR) { OxygenTankItem(properties().durability(2700)) }
    val INFINITE_OXYGEN = item("infinite_oxygen", Tab.GEAR) {
        object : Item(properties().durability(1001).setNoCombineRepair()
            .description("infinite", color = ChatFormatting.DARK_GREEN)
            .component(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true)) {
            override fun getCraftingRemainder(instance: ItemInstance) = ItemStackTemplate(OIL_CANISTER.get())
            override fun appendHoverText(stack: ItemStack, context: TooltipContext, display: TooltipDisplay, tooltip: Consumer<Component>,
                flag: TooltipFlag) {
                tooltip.accept(Component.translatable("gui.foundation.creative_only").withStyle(ChatFormatting.RED, ChatFormatting.ITALIC))
            }
        }
    }
    val STANDARD_WRENCH = item("standard_wrench", Tab.GEAR) { StandardWrenchItem(properties().durability(256)) }
    val OIL_CANISTER = item("oil_canister") { CanisterItem(SpaceFluids.OIL, properties()) }
    val FUEL_CANISTER = item("fuel_canister") { CanisterItem(SpaceFluids.FUEL, properties()) }
    val OIL_BUCKET = item("oil_bucket") { BucketItem(SpaceFluids.OIL.source.get(), properties().stacksTo(1).craftRemainder(Items.BUCKET)) }
    val FUEL_BUCKET = item("fuel_bucket") { BucketItem(SpaceFluids.FUEL.source.get(), properties().stacksTo(1).craftRemainder(Items.BUCKET)) }
    val BATTERY = item("battery") { BatteryItem(properties().stacksTo(4)) }
    val INFINITE_BATTERY = item("infinite_battery") { InfiniteBatteryItem(properties()
        .component(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true)) }
    val METEOR_CHUNK = item("meteor_chunk") { MeteorChunkItem(properties().stacksTo(16), false) }
    val HOT_METEOR_CHUNK = item("hot_meteor_chunk") { MeteorChunkItem(properties().stacksTo(16), true) }
    val TIER_1_DUNGEON_KEY = item("tier_1_dungeon_key", properties().stacksTo(1))
    val BUGGY_SCHEMATIC = item("buggy_schematic", properties().description("buggy_schematic").stacksTo(1))
    val TIER_2_ROCKET_SCHEMATIC = item("tier_2_rocket_schematic", properties().description("tier_2_rocket_schematic").stacksTo(1))
    val PRELAUNCH_CHECKLIST = item("prelaunch_checklist") { PrelaunchChecklistItem(properties().stacksTo(1)) }
    val DUNGEON_FINDER = item("dungeon_finder", Tab.WIP) { DungeonFinderItem(properties()) }
    val EMERGENCY_KIT = item("emergency_kit") { EmergencyKitItem(properties().stacksTo(1)) }
    val FLAG = item("flag", Tab.GEAR) { FlagItem(properties().stacksTo(1)) }
    val TIER_1_ROCKET = item("tier_1_rocket", Tab.GEAR) { RocketItem(RocketTier.TIER_1, properties = properties()) }
    val TIER_1_CARGO_ROCKET = item("tier_1_cargo_rocket", Tab.GEAR) { RocketItem(RocketTier.TIER_1, cargoOnly = true, properties = properties()) }
    val PREFUELED_TIER_1_ROCKET = item("prefueled_tier_1_rocket", Tab.GEAR) { RocketItem(RocketTier.TIER_1, prefueled = true, properties = properties()) }
    val BUGGY = item("buggy", Tab.GEAR) { VehicleItem(properties().stacksTo(1), VehicleKind.BUGGY) }
    val PARACHUTE = item("parachute", properties().stacksTo(1), Tab.GEAR)
    val BLACK_PARACHUTE = item("black_parachute", properties().stacksTo(1), Tab.GEAR)
    val LIGHT_BLUE_PARACHUTE = item("light_blue_parachute", properties().stacksTo(1), Tab.GEAR)
    val LIME_PARACHUTE = item("lime_parachute", properties().stacksTo(1), Tab.GEAR)
    val BROWN_PARACHUTE = item("brown_parachute", properties().stacksTo(1), Tab.GEAR)
    val BLUE_PARACHUTE = item("blue_parachute", properties().stacksTo(1), Tab.GEAR)
    val GRAY_PARACHUTE = item("gray_parachute", properties().stacksTo(1), Tab.GEAR)
    val GREEN_PARACHUTE = item("green_parachute", properties().stacksTo(1), Tab.GEAR)
    val LIGHT_GRAY_PARACHUTE = item("light_gray_parachute", properties().stacksTo(1), Tab.GEAR)
    val MAGENTA_PARACHUTE = item("magenta_parachute", properties().stacksTo(1), Tab.GEAR)
    val ORANGE_PARACHUTE = item("orange_parachute", properties().stacksTo(1), Tab.GEAR)
    val PINK_PARACHUTE = item("pink_parachute", properties().stacksTo(1), Tab.GEAR)
    val PURPLE_PARACHUTE = item("purple_parachute", properties().stacksTo(1), Tab.GEAR)
    val RED_PARACHUTE = item("red_parachute", properties().stacksTo(1), Tab.GEAR)
    val CYAN_PARACHUTE = item("cyan_parachute", properties().stacksTo(1), Tab.GEAR)
    val YELLOW_PARACHUTE = item("yellow_parachute", properties().stacksTo(1), Tab.GEAR)

    private fun properties() = Item.Properties().rarity(SpaceRarity.SPACE)

    private fun food(nutrition: Int, saturation: Float) = FoodProperties.Builder().nutrition(nutrition).saturationModifier(saturation).build()

    private fun canned(id: String, glint: Boolean, base: FoodProperties, consumable: Consumable) = item(id) {
        val properties = properties().food(FoodProperties(base.nutrition * 2, base.saturation * 2, base.canAlwaysEat), consumable)
            .usingConvertsTo(TIN_CANISTER.get())
        Item(if (glint) properties.component(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true) else properties)
    }

    override fun models(blocks: BlockModelGenerators, items: ItemModelGenerators) {
        CANNED_FOODS.forEach { items.generateFlatItem(it.get(), ModelTemplates.FLAT_ITEM) }
    }

    private fun food(id: String, food: FoodProperties, canned: Boolean = false) = item(id) {
        val properties = properties().food(food).apply {
            if (id.startsWith("dehydrated_") || id == "cheeseburger") description(id, color = ChatFormatting.GREEN)
        }
        Item(if (canned) properties.usingConvertsTo(TIN_CANISTER.get()) else properties)
    }
}
