package host.bisquit.foundation.content

import host.bisquit.foundation.core.datagen.ExtraTags
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceLocation
import net.minecraft.tags.TagKey

/** Material memberships, including tags not used by recipes. */
object ContentTags {
    fun register() {
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("foundation:cobblestone")),
            "foundation:barnarda_c_cobblestone",
            "foundation:haumea_cobblestone",
            "foundation:mars_cobblestone",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("foundation:sand")),
            "foundation:barnarda_c_sand",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("foundation:sandstone")),
            "foundation:barnarda_c_sandstone",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("foundation:turf_moon")),
            "foundation:moon_turf",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores")),
            "foundation:aluminum_ore",
            "foundation:deepslate_aluminum_ore",
            "foundation:asteroid_aluminum_ore",
            "foundation:asteroid_ilmenite_ore",
            "foundation:asteroid_iron_ore",
            "foundation:barnarda_c1_copper_ore",
            "foundation:barnarda_c1_iron_ore",
            "foundation:barnarda_c1_onyx_ore",
            "foundation:barnarda_c1_tin_ore",
            "foundation:barnarda_c_aluminum_ore",
            "foundation:barnarda_c_coal_ore",
            "foundation:barnarda_c_cobalt_ore",
            "foundation:barnarda_c_copper_ore",
            "foundation:barnarda_c_diamond_ore",
            "foundation:barnarda_c_gold_ore",
            "foundation:barnarda_c_iron_ore",
            "foundation:barnarda_c_lapis_ore",
            "foundation:barnarda_c_nickel_ore",
            "foundation:barnarda_c_quartz_ore",
            "foundation:barnarda_c_redstone_ore",
            "foundation:barnarda_c_silicon_ore",
            "foundation:barnarda_c_tin_ore",
            "foundation:callisto_cobalt_ore",
            "foundation:ceres_dolomite_ore",
            "foundation:ceres_meteoriciron_ore",
            "foundation:cobalt_ore",
            "foundation:enceladus_coal_ore",
            "foundation:europa_aluminum_ore",
            "foundation:europa_emerald_ore",
            "foundation:europa_silicon_ore",
            "foundation:ganymede_magnesium_ore",
            "foundation:ganymede_titanium_ore",
            "foundation:haumea_aluminum_ore",
            "foundation:io_copper_ore",
            "foundation:io_sulfur_ore",
            "foundation:io_volcanic_ore",
            "foundation:mars_aluminum_ore",
            "foundation:mars_coal_ore",
            "foundation:mars_copper_ore",
            "foundation:mars_desh_ore",
            "foundation:mars_diamond_ore",
            "foundation:mars_gold_ore",
            "foundation:mars_iron_ore",
            "foundation:mars_redstone_ore",
            "foundation:mars_silicon_ore",
            "foundation:mars_tin_ore",
            "foundation:mercury_iron_ore",
            "foundation:mercury_magnesium_ore",
            "foundation:mercury_nickel_ore",
            "foundation:miranda_cobalt_ore",
            "foundation:miranda_diamond_ore",
            "foundation:miranda_dolomite_ore",
            "foundation:miranda_iron_ore",
            "foundation:miranda_nickel_ore",
            "foundation:miranda_quartz_ore",
            "foundation:moon_cheese_ore",
            "foundation:moon_copper_ore",
            "foundation:moon_sapphire_ore",
            "foundation:moon_tin_ore",
            "foundation:nickel_ore",
            "foundation:phobos_desh_ore",
            "foundation:phobos_iron_ore",
            "foundation:phobos_meteoriciron_ore",
            "foundation:phobos_nickel_ore",
            "foundation:proxima_b_coal_ore",
            "foundation:proxima_b_copper_ore",
            "foundation:proxima_b_diamond_ore",
            "foundation:proxima_b_gold_ore",
            "foundation:proxima_b_silicon_ore",
            "foundation:proxima_b_tin_ore",
            "foundation:silicon_ore",
            "foundation:deepslate_silicon_ore",
            "foundation:tin_ore",
            "foundation:deepslate_tin_ore",
            "foundation:titan_coal_ore",
            "foundation:titan_diamond_ore",
            "foundation:titan_emerald_ore",
            "foundation:titan_lapis_ore",
            "foundation:titan_redstone_ore",
            "foundation:titan_sapphire_ore",
            "foundation:uranium_ore",
            "foundation:venus_aluminum_ore",
            "foundation:venus_copper_ore",
            "foundation:venus_galena_ore",
            "foundation:venus_quartz_ore",
            "foundation:venus_silicon_ore",
            "foundation:venus_solar_ore",
            "foundation:venus_tin_ore",
        )
        ExtraTags.block(TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores_in_ground/deepslate")), "foundation:deepslate_aluminum_ore", "foundation:deepslate_silicon_ore", "foundation:deepslate_tin_ore")
        ExtraTags.item(TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores_in_ground/deepslate")), "foundation:deepslate_aluminum_ore", "foundation:deepslate_silicon_ore", "foundation:deepslate_tin_ore")
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/aluminum")),
            "foundation:aluminum_ore",
            "foundation:deepslate_aluminum_ore",
            "foundation:asteroid_aluminum_ore",
            "foundation:barnarda_c_aluminum_ore",
            "foundation:europa_aluminum_ore",
            "foundation:haumea_aluminum_ore",
            "foundation:mars_aluminum_ore",
            "foundation:venus_aluminum_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/cheese")),
            "foundation:moon_cheese_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/coal")),
            "foundation:barnarda_c_coal_ore",
            "foundation:enceladus_coal_ore",
            "foundation:mars_coal_ore",
            "foundation:proxima_b_coal_ore",
            "foundation:titan_coal_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/cobalt")),
            "foundation:barnarda_c_cobalt_ore",
            "foundation:callisto_cobalt_ore",
            "foundation:cobalt_ore",
            "foundation:miranda_cobalt_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/copper")),
            "foundation:barnarda_c1_copper_ore",
            "foundation:barnarda_c_copper_ore",
            "foundation:io_copper_ore",
            "foundation:mars_copper_ore",
            "foundation:moon_copper_ore",
            "foundation:proxima_b_copper_ore",
            "foundation:venus_copper_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/desh")),
            "foundation:mars_desh_ore",
            "foundation:phobos_desh_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/diamond")),
            "foundation:barnarda_c_diamond_ore",
            "foundation:mars_diamond_ore",
            "foundation:miranda_diamond_ore",
            "foundation:proxima_b_diamond_ore",
            "foundation:titan_diamond_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/dolomite")),
            "foundation:ceres_dolomite_ore",
            "foundation:miranda_dolomite_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/emerald")),
            "foundation:europa_emerald_ore",
            "foundation:titan_emerald_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/gold")),
            "foundation:barnarda_c_gold_ore",
            "foundation:mars_gold_ore",
            "foundation:proxima_b_gold_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/ilmenite")),
            "foundation:asteroid_ilmenite_ore",
            "foundation:ganymede_titanium_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/iron")),
            "foundation:asteroid_iron_ore",
            "foundation:barnarda_c1_iron_ore",
            "foundation:barnarda_c_iron_ore",
            "foundation:mars_iron_ore",
            "foundation:mercury_iron_ore",
            "foundation:miranda_iron_ore",
            "foundation:phobos_iron_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/lapis")),
            "foundation:barnarda_c_lapis_ore",
            "foundation:titan_lapis_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/lead")),
            "foundation:venus_galena_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/magnesium")),
            "foundation:ganymede_magnesium_ore",
            "foundation:mercury_magnesium_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/meteoric_iron")),
            "foundation:ceres_meteoriciron_ore",
            "foundation:phobos_meteoriciron_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/meteroric_iron")),
            "foundation:ceres_meteoriciron_ore",
            "foundation:phobos_meteoriciron_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/nickel")),
            "foundation:barnarda_c_nickel_ore",
            "foundation:mercury_nickel_ore",
            "foundation:miranda_nickel_ore",
            "foundation:nickel_ore",
            "foundation:phobos_nickel_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/onyx")),
            "foundation:barnarda_c1_onyx_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/quartz")),
            "foundation:barnarda_c_quartz_ore",
            "foundation:miranda_quartz_ore",
            "foundation:venus_quartz_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/redstone")),
            "foundation:barnarda_c_redstone_ore",
            "foundation:mars_redstone_ore",
            "foundation:titan_redstone_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/sapphire")),
            "foundation:moon_sapphire_ore",
            "foundation:titan_sapphire_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/silicon")),
            "foundation:barnarda_c_silicon_ore",
            "foundation:europa_silicon_ore",
            "foundation:mars_silicon_ore",
            "foundation:proxima_b_silicon_ore",
            "foundation:silicon_ore",
            "foundation:deepslate_silicon_ore",
            "foundation:venus_silicon_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/solar")),
            "foundation:venus_solar_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/sulfur")),
            "foundation:io_sulfur_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/tin")),
            "foundation:barnarda_c1_tin_ore",
            "foundation:barnarda_c_tin_ore",
            "foundation:mars_tin_ore",
            "foundation:moon_tin_ore",
            "foundation:proxima_b_tin_ore",
            "foundation:tin_ore",
            "foundation:deepslate_tin_ore",
            "foundation:venus_tin_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/titanium")),
            "foundation:ganymede_titanium_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/uranium")),
            "foundation:uranium_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/volcanic")),
            "foundation:io_volcanic_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:stones")),
            "foundation:barnarda_c1_stone",
            "foundation:barnarda_c_stone",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:storage_blocks")),
            "foundation:aluminum_block",
            "foundation:cobalt_block",
            "foundation:copper_block",
            "foundation:desh_block",
            "foundation:lead_block",
            "foundation:magnesium_block",
            "foundation:meteoric_iron_block",
            "foundation:nickel_block",
            "foundation:silicon_block",
            "foundation:tin_block",
            "foundation:titanium_block",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:storage_blocks/aluminum")),
            "foundation:aluminum_block",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:storage_blocks/cobalt")),
            "foundation:cobalt_block",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:storage_blocks/copper")),
            "foundation:copper_block",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:storage_blocks/desh")),
            "foundation:desh_block",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:storage_blocks/lead")),
            "foundation:lead_block",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:storage_blocks/magnesium")),
            "foundation:magnesium_block",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:storage_blocks/meteoric_iron")),
            "foundation:meteoric_iron_block",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:storage_blocks/nickel")),
            "foundation:nickel_block",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:storage_blocks/silicon")),
            "foundation:silicon_block",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:storage_blocks/tin")),
            "foundation:tin_block",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:storage_blocks/titanium")),
            "foundation:titanium_block",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("minecraft:dirt")),
            "foundation:barnarda_c_dirt",
            "foundation:barnarda_c_dirt_1",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("foundation:charcoal")),
            "minecraft:charcoal",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("foundation:cobblestone")),
            "foundation:barnarda_c_cobblestone",
            "foundation:haumea_cobblestone",
            "foundation:mars_cobblestone",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("foundation:item_charcoal")),
            "minecraft:charcoal",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("foundation:item_coal")),
            "minecraft:coal",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("foundation:sand")),
            "foundation:barnarda_c_sand",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("foundation:sandstone")),
            "foundation:barnarda_c_sandstone",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("foundation:shard_iron")),
            "foundation:iron_shard",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("foundation:shard_titanium")),
            "foundation:titanium_shard",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("foundation:turf_moon")),
            "foundation:moon_turf",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("foundation:wafer_modern")),
            "foundation:wafer_modern",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:dusts/sulfur")),
            "foundation:sulfur",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:dusts/titanium")),
            "foundation:titanium_dust",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ingots/desh")),
            "foundation:desh_ingot",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ingots/meteoric_iron")),
            "foundation:meteoric_iron_ingot",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ingots/titanium")),
            "foundation:titanium_ingot",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores")),
            "foundation:aluminum_ore",
            "foundation:deepslate_aluminum_ore",
            "foundation:asteroid_aluminum_ore",
            "foundation:asteroid_ilmenite_ore",
            "foundation:asteroid_iron_ore",
            "foundation:barnarda_c1_copper_ore",
            "foundation:barnarda_c1_iron_ore",
            "foundation:barnarda_c1_onyx_ore",
            "foundation:barnarda_c1_tin_ore",
            "foundation:barnarda_c_aluminum_ore",
            "foundation:barnarda_c_coal_ore",
            "foundation:barnarda_c_cobalt_ore",
            "foundation:barnarda_c_copper_ore",
            "foundation:barnarda_c_diamond_ore",
            "foundation:barnarda_c_gold_ore",
            "foundation:barnarda_c_iron_ore",
            "foundation:barnarda_c_lapis_ore",
            "foundation:barnarda_c_nickel_ore",
            "foundation:barnarda_c_quartz_ore",
            "foundation:barnarda_c_redstone_ore",
            "foundation:barnarda_c_silicon_ore",
            "foundation:barnarda_c_tin_ore",
            "foundation:callisto_cobalt_ore",
            "foundation:ceres_dolomite_ore",
            "foundation:ceres_meteoriciron_ore",
            "foundation:cobalt_ore",
            "foundation:enceladus_coal_ore",
            "foundation:europa_aluminum_ore",
            "foundation:europa_emerald_ore",
            "foundation:europa_silicon_ore",
            "foundation:ganymede_magnesium_ore",
            "foundation:ganymede_titanium_ore",
            "foundation:haumea_aluminum_ore",
            "foundation:io_copper_ore",
            "foundation:io_sulfur_ore",
            "foundation:io_volcanic_ore",
            "foundation:mars_aluminum_ore",
            "foundation:mars_coal_ore",
            "foundation:mars_copper_ore",
            "foundation:mars_desh_ore",
            "foundation:mars_diamond_ore",
            "foundation:mars_gold_ore",
            "foundation:mars_iron_ore",
            "foundation:mars_redstone_ore",
            "foundation:mars_silicon_ore",
            "foundation:mars_tin_ore",
            "foundation:mercury_iron_ore",
            "foundation:mercury_magnesium_ore",
            "foundation:mercury_nickel_ore",
            "foundation:miranda_cobalt_ore",
            "foundation:miranda_diamond_ore",
            "foundation:miranda_dolomite_ore",
            "foundation:miranda_iron_ore",
            "foundation:miranda_nickel_ore",
            "foundation:miranda_quartz_ore",
            "foundation:moon_cheese_ore",
            "foundation:moon_copper_ore",
            "foundation:moon_sapphire_ore",
            "foundation:moon_tin_ore",
            "foundation:nickel_ore",
            "foundation:phobos_desh_ore",
            "foundation:phobos_iron_ore",
            "foundation:phobos_meteoriciron_ore",
            "foundation:phobos_nickel_ore",
            "foundation:proxima_b_coal_ore",
            "foundation:proxima_b_copper_ore",
            "foundation:proxima_b_diamond_ore",
            "foundation:proxima_b_gold_ore",
            "foundation:proxima_b_silicon_ore",
            "foundation:proxima_b_tin_ore",
            "foundation:silicon_ore",
            "foundation:deepslate_silicon_ore",
            "foundation:tin_ore",
            "foundation:deepslate_tin_ore",
            "foundation:titan_coal_ore",
            "foundation:titan_diamond_ore",
            "foundation:titan_emerald_ore",
            "foundation:titan_lapis_ore",
            "foundation:titan_redstone_ore",
            "foundation:titan_sapphire_ore",
            "foundation:uranium_ore",
            "foundation:venus_aluminum_ore",
            "foundation:venus_copper_ore",
            "foundation:venus_galena_ore",
            "foundation:venus_quartz_ore",
            "foundation:venus_silicon_ore",
            "foundation:venus_solar_ore",
            "foundation:venus_tin_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/aluminum")),
            "foundation:aluminum_ore",
            "foundation:deepslate_aluminum_ore",
            "foundation:asteroid_aluminum_ore",
            "foundation:barnarda_c_aluminum_ore",
            "foundation:europa_aluminum_ore",
            "foundation:haumea_aluminum_ore",
            "foundation:mars_aluminum_ore",
            "foundation:venus_aluminum_ore",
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
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/cobalt")),
            "foundation:barnarda_c_cobalt_ore",
            "foundation:callisto_cobalt_ore",
            "foundation:cobalt_ore",
            "foundation:miranda_cobalt_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/copper")),
            "foundation:barnarda_c1_copper_ore",
            "foundation:barnarda_c_copper_ore",
            "foundation:io_copper_ore",
            "foundation:mars_copper_ore",
            "foundation:moon_copper_ore",
            "foundation:proxima_b_copper_ore",
            "foundation:venus_copper_ore",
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
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/dolomite")),
            "foundation:ceres_dolomite_ore",
            "foundation:miranda_dolomite_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/emerald")),
            "foundation:europa_emerald_ore",
            "foundation:titan_emerald_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/ilmenite")),
            "foundation:asteroid_ilmenite_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/iron")),
            "foundation:asteroid_iron_ore",
            "foundation:barnarda_c1_iron_ore",
            "foundation:barnarda_c_iron_ore",
            "foundation:mars_iron_ore",
            "foundation:mercury_iron_ore",
            "foundation:miranda_iron_ore",
            "foundation:phobos_iron_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/lapis")),
            "foundation:barnarda_c_lapis_ore",
            "foundation:titan_lapis_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/lead")),
            "foundation:venus_galena_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/magnesium")),
            "foundation:ganymede_magnesium_ore",
            "foundation:mercury_magnesium_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/meteoric_iron")),
            "foundation:ceres_meteoriciron_ore",
            "foundation:phobos_meteoriciron_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/meteroric_iron")),
            "foundation:ceres_meteoriciron_ore",
            "foundation:phobos_meteoriciron_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/nickel")),
            "foundation:barnarda_c_nickel_ore",
            "foundation:mercury_nickel_ore",
            "foundation:miranda_nickel_ore",
            "foundation:nickel_ore",
            "foundation:phobos_nickel_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/onyx")),
            "foundation:barnarda_c1_onyx_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/quartz")),
            "foundation:barnarda_c_quartz_ore",
            "foundation:miranda_quartz_ore",
            "foundation:venus_quartz_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/redstone")),
            "foundation:barnarda_c_redstone_ore",
            "foundation:mars_redstone_ore",
            "foundation:titan_redstone_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/sapphire")),
            "foundation:moon_sapphire_ore",
            "foundation:titan_sapphire_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/silicon")),
            "foundation:barnarda_c_silicon_ore",
            "foundation:europa_silicon_ore",
            "foundation:mars_silicon_ore",
            "foundation:proxima_b_silicon_ore",
            "foundation:silicon_ore",
            "foundation:deepslate_silicon_ore",
            "foundation:venus_silicon_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/solar")),
            "foundation:venus_solar_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/sulfur")),
            "foundation:io_sulfur_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/tin")),
            "foundation:barnarda_c1_tin_ore",
            "foundation:barnarda_c_tin_ore",
            "foundation:mars_tin_ore",
            "foundation:moon_tin_ore",
            "foundation:proxima_b_tin_ore",
            "foundation:tin_ore",
            "foundation:deepslate_tin_ore",
            "foundation:venus_tin_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/titanium")),
            "foundation:ganymede_titanium_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/uranium")),
            "foundation:uranium_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/volcanic")),
            "foundation:io_volcanic_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:storage_blocks")),
            "foundation:aluminum_block",
            "foundation:cobalt_block",
            "foundation:copper_block",
            "foundation:desh_block",
            "foundation:lead_block",
            "foundation:magnesium_block",
            "foundation:meteoric_iron_block",
            "foundation:nickel_block",
            "foundation:silicon_block",
            "foundation:tin_block",
            "foundation:titanium_block",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:storage_blocks/aluminum")),
            "foundation:aluminum_block",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:storage_blocks/cobalt")),
            "foundation:cobalt_block",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:storage_blocks/copper")),
            "foundation:copper_block",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:storage_blocks/desh")),
            "foundation:desh_block",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:storage_blocks/lead")),
            "foundation:lead_block",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:storage_blocks/magnesium")),
            "foundation:magnesium_block",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:storage_blocks/meteoric_iron")),
            "foundation:meteoric_iron_block",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:storage_blocks/nickel")),
            "foundation:nickel_block",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:storage_blocks/silicon")),
            "foundation:silicon_block",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:storage_blocks/tin")),
            "foundation:tin_block",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:storage_blocks/titanium")),
            "foundation:titanium_block",
        )
    }
}
