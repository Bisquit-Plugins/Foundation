package host.bisquit.space.recipe

import host.bisquit.space.BisquitSpace
import host.bisquit.space.content.ContentTags
import host.bisquit.space.core.Feature
import host.bisquit.space.core.datagen.ExtraTags
import host.bisquit.space.recipe.test.RecipeGameTests
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceLocation
import net.minecraft.tags.TagKey
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.registries.DeferredRegister

object RecipeFeature : Feature {
    private val serializers = DeferredRegister.create(Registries.RECIPE_SERIALIZER, BisquitSpace.ID)
    val OXYGEN_REFILL = serializers.register("oxygen_refill") { -> SimpleCraftingRecipeSerializer(::OxygenRefillRecipe) }
    override val gameTests = listOf(RecipeGameTests::class.java)

    override fun register(modBus: IEventBus) {
        serializers.register(modBus)
        ContentTags.register()
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("bisquitspace:food_cheese")),
            "bisquitspace:cheese_curd",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("bisquitspace:item_silicon")),
            "bisquitspace:raw_silicon",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("bisquitspace:wafer_advanced")),
            "bisquitspace:advanced_wafer",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("bisquitspace:wafer_basic")),
            "bisquitspace:basic_wafer",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("bisquitspace:wafer_solar")),
            "bisquitspace:solar_wafer",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("bisquitspace:wafer_solar_thin")),
            "bisquitspace:thin_solar_wafer",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ingots/aluminum")),
            "bisquitspace:aluminum_ingot",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ingots/cobalt")),
            "bisquitspace:cobaltum_ingot",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ingots/copper")),
            "bisquitspace:copper_ingot",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ingots/lead")),
            "bisquitspace:lead_ingot",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ingots/magnesium")),
            "bisquitspace:magnesium_ingot",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ingots/nickel")),
            "bisquitspace:nickel_ingot",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ingots/tin")),
            "bisquitspace:tin_ingot",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/cheese")),
            "bisquitspace:moon_cheese_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/coal")),
            "bisquitspace:barnarda_c_coal_ore",
            "bisquitspace:enceladus_coal_ore",
            "bisquitspace:mars_coal_ore",
            "bisquitspace:proxima_b_coal_ore",
            "bisquitspace:titan_coal_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/desh")),
            "bisquitspace:mars_desh_ore",
            "bisquitspace:phobos_desh_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/diamond")),
            "bisquitspace:barnarda_c_diamond_ore",
            "bisquitspace:mars_diamond_ore",
            "bisquitspace:miranda_diamond_ore",
            "bisquitspace:proxima_b_diamond_ore",
            "bisquitspace:titan_diamond_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/gold")),
            "bisquitspace:barnarda_c_gold_ore",
            "bisquitspace:mars_gold_ore",
            "bisquitspace:proxima_b_gold_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/ilmenite")),
            "bisquitspace:asteroid_ilmenite_ore",
            "bisquitspace:ganymede_titanium_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/lapis")),
            "bisquitspace:barnarda_c_lapis_ore",
            "bisquitspace:titan_lapis_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/redstone")),
            "bisquitspace:barnarda_c_redstone_ore",
            "bisquitspace:mars_redstone_ore",
            "bisquitspace:titan_redstone_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:plates/aluminum")),
            "bisquitspace:compressed_aluminum",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:plates/bronze")),
            "bisquitspace:compressed_bronze",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:plates/cobalt")),
            "bisquitspace:compressed_cobaltum",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:plates/copper")),
            "bisquitspace:compressed_copper",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:plates/desh")),
            "bisquitspace:compressed_desh",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:plates/iron")),
            "bisquitspace:compressed_iron",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:plates/magnesium")),
            "bisquitspace:compressed_magnesium",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:plates/meteoric_iron")),
            "bisquitspace:compressed_meteoric_iron",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:plates/nickel")),
            "bisquitspace:compressed_nickel",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:plates/steel")),
            "bisquitspace:compressed_steel",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:plates/tin")),
            "bisquitspace:compressed_tin",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:plates/titanium")),
            "bisquitspace:compressed_titanium",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:slime_balls")),
            "bisquitspace:barnarda_c_tree_juice",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:stones")),
            "bisquitspace:barnarda_c1_stone",
            "bisquitspace:barnarda_c_stone",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:storage_blocks/copper")),
            "bisquitspace:copper_block",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("minecraft:dirt")),
            "bisquitspace:barnarda_c_dirt",
            "bisquitspace:barnarda_c_dirt_1",
        )
    }
}
