package host.bisquit.foundation.recipe

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.content.ContentTags
import host.bisquit.foundation.core.Feature
import host.bisquit.foundation.core.datagen.ExtraTags
import host.bisquit.foundation.recipe.test.RecipeGameTests
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceLocation
import net.minecraft.tags.TagKey
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.registries.DeferredRegister

object RecipeFeature : Feature {
    private val serializers = DeferredRegister.create(Registries.RECIPE_SERIALIZER, Foundation.ID)
    val OXYGEN_REFILL = serializers.register("oxygen_refill") { -> SimpleCraftingRecipeSerializer(::OxygenRefillRecipe) }
    override val gameTests = listOf(RecipeGameTests::class.java)

    override fun register(modBus: IEventBus) {
        serializers.register(modBus)
        ContentTags.register()
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("foundation:food_cheese")),
            "foundation:cheese_curd",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("foundation:item_silicon")),
            "foundation:raw_silicon",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("foundation:wafer_advanced")),
            "foundation:advanced_wafer",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("foundation:wafer_basic")),
            "foundation:basic_wafer",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("foundation:wafer_solar")),
            "foundation:solar_wafer",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("foundation:wafer_solar_thin")),
            "foundation:thin_solar_wafer",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ingots/aluminum")),
            "foundation:aluminum_ingot",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ingots/cobalt")),
            "foundation:cobaltum_ingot",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ingots/copper")),
            "foundation:copper_ingot",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ingots/lead")),
            "foundation:lead_ingot",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ingots/magnesium")),
            "foundation:magnesium_ingot",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ingots/nickel")),
            "foundation:nickel_ingot",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ingots/tin")),
            "foundation:tin_ingot",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/cheese")),
            "foundation:moon_cheese_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/coal")),
            "foundation:barnarda_c_coal_ore",
            "foundation:enceladus_coal_ore",
            "foundation:mars_coal_ore",
            "foundation:proxima_b_coal_ore",
            "foundation:titan_coal_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/desh")),
            "foundation:mars_desh_ore",
            "foundation:phobos_desh_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/diamond")),
            "foundation:barnarda_c_diamond_ore",
            "foundation:mars_diamond_ore",
            "foundation:miranda_diamond_ore",
            "foundation:proxima_b_diamond_ore",
            "foundation:titan_diamond_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/gold")),
            "foundation:barnarda_c_gold_ore",
            "foundation:mars_gold_ore",
            "foundation:proxima_b_gold_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/ilmenite")),
            "foundation:asteroid_ilmenite_ore",
            "foundation:ganymede_titanium_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/lapis")),
            "foundation:barnarda_c_lapis_ore",
            "foundation:titan_lapis_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/redstone")),
            "foundation:barnarda_c_redstone_ore",
            "foundation:mars_redstone_ore",
            "foundation:titan_redstone_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:plates/aluminum")),
            "foundation:compressed_aluminum",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:plates/bronze")),
            "foundation:compressed_bronze",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:plates/cobalt")),
            "foundation:compressed_cobaltum",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:plates/copper")),
            "foundation:compressed_copper",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:plates/desh")),
            "foundation:compressed_desh",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:plates/iron")),
            "foundation:compressed_iron",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:plates/magnesium")),
            "foundation:compressed_magnesium",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:plates/meteoric_iron")),
            "foundation:compressed_meteoric_iron",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:plates/nickel")),
            "foundation:compressed_nickel",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:plates/steel")),
            "foundation:compressed_steel",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:plates/tin")),
            "foundation:compressed_tin",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:plates/titanium")),
            "foundation:compressed_titanium",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:slime_balls")),
            "foundation:barnarda_c_tree_juice",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:stones")),
            "foundation:barnarda_c1_stone",
            "foundation:barnarda_c_stone",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:storage_blocks/copper")),
            "foundation:copper_block",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("minecraft:dirt")),
            "foundation:barnarda_c_dirt",
            "foundation:barnarda_c_dirt_1",
        )
    }
}
