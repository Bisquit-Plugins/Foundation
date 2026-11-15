package host.bisquit.foundation.content.core.items

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.content.OxygenTankItem
import host.bisquit.foundation.content.description
import host.bisquit.foundation.content.gs.exo.yellowFruitFood
import host.bisquit.foundation.core.registry.ContentModule
import host.bisquit.foundation.core.registry.ItemEntry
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
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.Registries
import net.minecraft.network.chat.Component
import net.minecraft.sounds.SoundEvents
import net.minecraft.tags.BlockTags
import net.minecraft.world.food.FoodProperties
import net.minecraft.world.food.Foods
import net.minecraft.world.item.ArmorItem
import net.minecraft.world.item.ArmorMaterial
import net.minecraft.world.item.AxeItem
import net.minecraft.world.item.BucketItem
import net.minecraft.world.item.DiggerItem
import net.minecraft.world.item.HoeItem
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.PickaxeItem
import net.minecraft.world.item.ShovelItem
import net.minecraft.world.item.SwordItem
import net.minecraft.world.item.TooltipFlag
import net.minecraft.world.item.crafting.Ingredient
import net.neoforged.neoforge.client.model.generators.ItemModelProvider
import net.neoforged.neoforge.common.SimpleTier
import java.util.Optional

val coreItemModules: List<ContentModule> = listOf(CoreItems, RawOres)

object CoreItems : ContentModule("core_items") {
    private val armorMaterials = registry(Registries.ARMOR_MATERIAL)
    private val steelArmor = armorMaterials.register("steel") { ->
        ArmorMaterial(
            mapOf(
                ArmorItem.Type.BOOTS to 3,
                ArmorItem.Type.LEGGINGS to 6,
                ArmorItem.Type.CHESTPLATE to 8,
                ArmorItem.Type.HELMET to 3,
            ),
            9, SoundEvents.ARMOR_EQUIP_IRON, { Ingredient.of(COMPRESSED_STEEL) },
            listOf(ArmorMaterial.Layer(Foundation.id("steel"))), 1f, 0f,
        )
    }
    private val sensorArmor = armorMaterials.register("sensor_glasses") { ->
        ArmorMaterial(
            mapOf(ArmorItem.Type.HELMET to 0), 0, SoundEvents.ARMOR_EQUIP_IRON,
            { Ingredient.EMPTY }, listOf(ArmorMaterial.Layer(Foundation.id("sensor_glasses"))), 0f, 0f,
        )
    }
    private val steelTier = SimpleTier(BlockTags.INCORRECT_FOR_DIAMOND_TOOL, 768, 5f, 2f, 8) { Ingredient.EMPTY }

    val SINGLE_SOLAR_MODULE = item("single_solar_module", properties())
    val FULL_SOLAR_PANEL = item("full_solar_panel", properties())
    val RAW_SILICON = item("raw_silicon", properties())
    val COPPER_INGOT = item("copper_ingot", properties())
    val TIN_INGOT = item("tin_ingot", properties())
    val ALUMINUM_INGOT = item("aluminum_ingot", properties())
    val COMPRESSED_COPPER = item("compressed_copper", properties())
    val COMPRESSED_TIN = item("compressed_tin", properties())
    val COMPRESSED_ALUMINUM = item("compressed_aluminum", properties())
    val COMPRESSED_STEEL = item("compressed_steel", properties())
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
    val ROCKET_FINS = item("rocket_fins", properties())
    val NOSE_CONE = item("nose_cone", properties())
    val SENSOR_LENS = item("sensor_lens", properties())
    val STEEL_POLE = item("steel_pole", properties())
    val CANVAS = item("canvas", properties())
    val BUGGY_WHEEL = item("buggy_wheel", properties().stacksTo(1))
    val BUGGY_SEAT = item("buggy_seat", properties().stacksTo(1))
    val BUGGY_STORAGE = item("buggy_storage", properties().stacksTo(1))

    val DEHYDRATED_APPLE = food("dehydrated_apple", 8, 0.3f, canned = true)
    val DEHYDRATED_CARROT = food("dehydrated_carrot", 8, 0.6f, canned = true)
    val DEHYDRATED_MELON = food("dehydrated_melon", 4, 0.3f, canned = true)
    val DEHYDRATED_POTATO = food("dehydrated_potato", 2, 0.3f, canned = true)
    val CHEESE_SLICE = food("cheese_slice", 2, 0.1f)
    val BURGER_BUN = food("burger_bun", 4, 0.8f)
    val RAW_BEEF_PATTY = food("raw_beef_patty", 2, 0.3f)
    val COOKED_BEEF_PATTY = food("cooked_beef_patty", 4, 0.6f)
    val CHEESEBURGER = food("cheeseburger", 14, 1f)
    val CANNED_BEEF = food("canned_beef", 8, 0.6f, canned = true)
    val CHEESE_CURD = food("cheese_curd", 1, 0.1f)

    val CANNED_FOODS = listOf(
        "mushroom_stew" to { Foods.MUSHROOM_STEW }, "bread" to { Foods.BREAD },
        "porkchop" to { Foods.PORKCHOP }, "cooked_porkchop" to { Foods.COOKED_PORKCHOP },
        "golden_apple" to { Foods.GOLDEN_APPLE }, "enchanted_golden_apple" to { Foods.ENCHANTED_GOLDEN_APPLE },
        "cod" to { Foods.COD }, "cooked_cod" to { Foods.COOKED_COD },
        "salmon" to { Foods.SALMON }, "cooked_salmon" to { Foods.COOKED_SALMON },
        "tropical_fish" to { Foods.TROPICAL_FISH }, "pufferfish" to { Foods.PUFFERFISH },
        "cookie" to { Foods.COOKIE }, "dried_kelp" to { Foods.DRIED_KELP }, "cooked_beef" to { Foods.COOKED_BEEF },
        "chicken" to { Foods.CHICKEN }, "cooked_chicken" to { Foods.COOKED_CHICKEN },
        "rotten_flesh" to { Foods.ROTTEN_FLESH }, "spider_eye" to { Foods.SPIDER_EYE },
        "baked_potato" to { Foods.BAKED_POTATO }, "poisonous_potato" to { Foods.POISONOUS_POTATO },
        "golden_carrot" to { Foods.GOLDEN_CARROT }, "pumpkin_pie" to { Foods.PUMPKIN_PIE },
        "rabbit" to { Foods.RABBIT }, "cooked_rabbit" to { Foods.COOKED_RABBIT }, "rabbit_stew" to { Foods.RABBIT_STEW },
        "mutton" to { Foods.MUTTON }, "cooked_mutton" to { Foods.COOKED_MUTTON },
        "beetroot" to { Foods.BEETROOT }, "beetroot_soup" to { Foods.BEETROOT_SOUP },
        "sweet_berries" to { Foods.SWEET_BERRIES }, "glow_berries" to { Foods.GLOW_BERRIES },
        "honey_bottle" to { Foods.HONEY_BOTTLE },
        "cheese_slice" to { CHEESE_SLICE.food() }, "cheese_curd" to { CHEESE_CURD.food() },
        "burger_bun" to { BURGER_BUN.food() }, "cooked_beef_patty" to { COOKED_BEEF_PATTY.food() },
        "cheeseburger" to { CHEESEBURGER.food() }, "barnarda_c_yellow_fruits" to { yellowFruitFood },
    ).map { (food, base) -> canned("canned_$food", glint = food == "enchanted_golden_apple", base) }

    val STEEL_PICKAXE = item("steel_pickaxe", Tab.GEAR) {
        PickaxeItem(steelTier, properties().attributes(DiggerItem.createAttributes(steelTier, 1f, -2.8f)))
    }
    val STEEL_AXE = item("steel_axe", Tab.GEAR) {
        AxeItem(steelTier, properties().attributes(DiggerItem.createAttributes(steelTier, 4f, -3f)))
    }
    val STEEL_SHOVEL = item("steel_shovel", Tab.GEAR) {
        ShovelItem(steelTier, properties().attributes(DiggerItem.createAttributes(steelTier, 1.5f, -3f)))
    }
    val STEEL_HOE = item("steel_hoe", Tab.GEAR) {
        HoeItem(steelTier, properties().attributes(DiggerItem.createAttributes(steelTier, -2f, 0f)))
    }
    val STEEL_SWORD = item("steel_sword", Tab.GEAR) {
        SwordItem(steelTier, properties().attributes(SwordItem.createAttributes(steelTier, 3, -2.4f)))
    }
    val STEEL_HELMET = item("steel_helmet", Tab.GEAR) {
        CoreArmorItem(steelArmor, ArmorItem.Type.HELMET, properties().durability(330), "steel_1")
    }
    val STEEL_CHESTPLATE = item("steel_chestplate", Tab.GEAR) {
        CoreArmorItem(steelArmor, ArmorItem.Type.CHESTPLATE, properties().durability(480), "steel_2")
    }
    val STEEL_LEGGINGS = item("steel_leggings", Tab.GEAR) {
        CoreArmorItem(steelArmor, ArmorItem.Type.LEGGINGS, properties().durability(450), "steel_3")
    }
    val STEEL_BOOTS = item("steel_boots", Tab.GEAR) {
        CoreArmorItem(steelArmor, ArmorItem.Type.BOOTS, properties().durability(390), "steel_2")
    }
    val SENSOR_GLASSES = item("sensor_glasses", Tab.GEAR) {
        SensorGlassesItem(sensorArmor, properties().durability(2200))
    }

    val OXYGEN_MASK = item("oxygen_mask", properties(), Tab.GEAR)
    val OXYGEN_GEAR = item("oxygen_gear", properties(), Tab.GEAR)
    val LIGHT_OXYGEN_TANK = item("light_oxygen_tank", Tab.GEAR) { OxygenTankItem(properties().durability(900)) }
    val MEDIUM_OXYGEN_TANK = item("medium_oxygen_tank", Tab.GEAR) { OxygenTankItem(properties().durability(1800)) }
    val HEAVY_OXYGEN_TANK = item("heavy_oxygen_tank", Tab.GEAR) { OxygenTankItem(properties().durability(2700)) }
    val INFINITE_OXYGEN = item("infinite_oxygen", Tab.GEAR) {
        object : Item(properties().durability(1001).setNoRepair()
            .description("infinite", color = ChatFormatting.DARK_GREEN)
            .component(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true)) {
            override fun isEnchantable(stack: ItemStack) = false
            override fun hasCraftingRemainingItem(stack: ItemStack) = true
            override fun getCraftingRemainingItem(stack: ItemStack) = ItemStack(OIL_CANISTER.get())
            override fun appendHoverText(stack: ItemStack, context: TooltipContext, tooltip: MutableList<Component>, flag: TooltipFlag) {
                tooltip += Component.translatable("gui.foundation.creative_only").withStyle(ChatFormatting.RED, ChatFormatting.ITALIC)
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
    val DUNGEON_FINDER = item("dungeon_finder") { DungeonFinderItem(properties()) }
    val EMERGENCY_KIT = item("emergency_kit") { EmergencyKitItem(properties().stacksTo(1)) }
    val FLAG = item("flag", Tab.GEAR) { FlagItem(properties().stacksTo(1)) }
    val TIER_1_ROCKET = item("tier_1_rocket", Tab.GEAR) { RocketItem(RocketTier.TIER_1, properties = properties()) }
    val TIER_1_ROCKET_18_CARGO = item("tier_1_rocket_18_cargo", Tab.GEAR) { RocketItem(RocketTier.TIER_1, 18, properties = properties()) }
    val TIER_1_ROCKET_36_CARGO = item("tier_1_rocket_36_cargo", Tab.GEAR) { RocketItem(RocketTier.TIER_1, 36, properties = properties()) }
    val TIER_1_ROCKET_54_CARGO = item("tier_1_rocket_54_cargo", Tab.GEAR) { RocketItem(RocketTier.TIER_1, 54, properties = properties()) }
    val PREFUELED_TIER_1_ROCKET = item("prefueled_tier_1_rocket", Tab.GEAR) { RocketItem(RocketTier.TIER_1, prefueled = true, properties = properties()) }
    val BUGGY = item("buggy", Tab.GEAR) { VehicleItem(properties().stacksTo(1), VehicleKind.BUGGY, 0) }
    val BUGGY_18_CARGO = item("buggy_18_cargo", Tab.GEAR) { VehicleItem(properties().stacksTo(1), VehicleKind.BUGGY, 1) }
    val BUGGY_36_CARGO = item("buggy_36_cargo", Tab.GEAR) { VehicleItem(properties().stacksTo(1), VehicleKind.BUGGY, 2) }
    val BUGGY_54_CARGO = item("buggy_54_cargo", Tab.GEAR) { VehicleItem(properties().stacksTo(1), VehicleKind.BUGGY, 3) }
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

    private fun ItemEntry<Item>.food() = requireNotNull(get().components().get(DataComponents.FOOD))

    private fun canned(id: String, glint: Boolean, base: () -> FoodProperties) = item(id) {
        val food = base()
        val properties = properties().food(FoodProperties(food.nutrition * 2, food.saturation * 2, food.canAlwaysEat,
            food.eatSeconds, Optional.of(ItemStack(TIN_CANISTER)), food.effects))
        Item(if (glint) properties.component(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true) else properties)
    }

    override fun itemModels(provider: ItemModelProvider) {
        CANNED_FOODS.forEach { provider.basicItem(it.get()) }
    }

    private fun food(id: String, nutrition: Int, saturation: Float, canned: Boolean = false) = item(id) {
        val food = FoodProperties.Builder().nutrition(nutrition).saturationModifier(saturation)
        if (canned) food.usingConvertsTo(TIN_CANISTER)
        Item(properties().food(food.build()).apply {
            if (id.startsWith("dehydrated_") || id == "cheeseburger") description(id, color = ChatFormatting.GREEN)
        })
    }
}
