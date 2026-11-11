package host.bisquit.space.content

import host.bisquit.space.core.datagen.ExtraTags
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceLocation
import net.minecraft.tags.TagKey

/** Material memberships from the legacy ore dictionary, including tags not used by recipes. */
object ContentTags {
    fun register() {
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("bisquitspace:cobblestone")),
            "bisquitspace:barnarda_c_cobblestone",
            "bisquitspace:haumea_cobblestone",
            "bisquitspace:mars_cobblestone",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("bisquitspace:sand")),
            "bisquitspace:barnarda_c_sand",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("bisquitspace:sandstone")),
            "bisquitspace:barnarda_c_sandstone",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("bisquitspace:turf_moon")),
            "bisquitspace:moon_turf",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores")),
            "bisquitspace:aluminum_ore",
            "bisquitspace:asteroid_aluminum_ore",
            "bisquitspace:asteroid_ilmenite_ore",
            "bisquitspace:asteroid_iron_ore",
            "bisquitspace:barnarda_c1_copper_ore",
            "bisquitspace:barnarda_c1_iron_ore",
            "bisquitspace:barnarda_c1_onyx_ore",
            "bisquitspace:barnarda_c1_tin_ore",
            "bisquitspace:barnarda_c_aluminum_ore",
            "bisquitspace:barnarda_c_coal_ore",
            "bisquitspace:barnarda_c_cobalt_ore",
            "bisquitspace:barnarda_c_copper_ore",
            "bisquitspace:barnarda_c_diamond_ore",
            "bisquitspace:barnarda_c_gold_ore",
            "bisquitspace:barnarda_c_iron_ore",
            "bisquitspace:barnarda_c_lapis_ore",
            "bisquitspace:barnarda_c_nickel_ore",
            "bisquitspace:barnarda_c_quartz_ore",
            "bisquitspace:barnarda_c_redstone_ore",
            "bisquitspace:barnarda_c_silicon_ore",
            "bisquitspace:barnarda_c_tin_ore",
            "bisquitspace:ceres_dolomite_ore",
            "bisquitspace:ceres_meteoriciron_ore",
            "bisquitspace:cobalt_ore",
            "bisquitspace:copper_ore",
            "bisquitspace:enceladus_coal_ore",
            "bisquitspace:europa_aluminum_ore",
            "bisquitspace:europa_emerald_ore",
            "bisquitspace:europa_silicon_ore",
            "bisquitspace:ganymede_magnesium_ore",
            "bisquitspace:ganymede_titanium_ore",
            "bisquitspace:haumea_aluminum_ore",
            "bisquitspace:io_copper_ore",
            "bisquitspace:io_sulfur_ore",
            "bisquitspace:io_volcanic_ore",
            "bisquitspace:mars_aluminum_ore",
            "bisquitspace:mars_coal_ore",
            "bisquitspace:mars_copper_ore",
            "bisquitspace:mars_desh_ore",
            "bisquitspace:mars_diamond_ore",
            "bisquitspace:mars_gold_ore",
            "bisquitspace:mars_iron_ore",
            "bisquitspace:mars_redstone_ore",
            "bisquitspace:mars_silicon_ore",
            "bisquitspace:mars_tin_ore",
            "bisquitspace:mercury_iron_ore",
            "bisquitspace:mercury_magnesium_ore",
            "bisquitspace:mercury_nickel_ore",
            "bisquitspace:miranda_cobalt_ore",
            "bisquitspace:miranda_diamond_ore",
            "bisquitspace:miranda_dolomite_ore",
            "bisquitspace:miranda_iron_ore",
            "bisquitspace:miranda_nickel_ore",
            "bisquitspace:miranda_quartz_ore",
            "bisquitspace:moon_cheese_ore",
            "bisquitspace:moon_copper_ore",
            "bisquitspace:moon_sapphire_ore",
            "bisquitspace:moon_tin_ore",
            "bisquitspace:nickel_ore",
            "bisquitspace:phobos_desh_ore",
            "bisquitspace:phobos_iron_ore",
            "bisquitspace:phobos_meteoriciron_ore",
            "bisquitspace:phobos_nickel_ore",
            "bisquitspace:proxima_b_coal_ore",
            "bisquitspace:proxima_b_copper_ore",
            "bisquitspace:proxima_b_diamond_ore",
            "bisquitspace:proxima_b_gold_ore",
            "bisquitspace:proxima_b_silicon_ore",
            "bisquitspace:proxima_b_tin_ore",
            "bisquitspace:silicon_ore",
            "bisquitspace:tin_ore",
            "bisquitspace:titan_coal_ore",
            "bisquitspace:titan_diamond_ore",
            "bisquitspace:titan_emerald_ore",
            "bisquitspace:titan_lapis_ore",
            "bisquitspace:titan_redstone_ore",
            "bisquitspace:titan_sapphire_ore",
            "bisquitspace:uranium_ore",
            "bisquitspace:venus_aluminum_ore",
            "bisquitspace:venus_copper_ore",
            "bisquitspace:venus_galena_ore",
            "bisquitspace:venus_quartz_ore",
            "bisquitspace:venus_silicon_ore",
            "bisquitspace:venus_solar_ore",
            "bisquitspace:venus_tin_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/aluminum")),
            "bisquitspace:aluminum_ore",
            "bisquitspace:asteroid_aluminum_ore",
            "bisquitspace:barnarda_c_aluminum_ore",
            "bisquitspace:europa_aluminum_ore",
            "bisquitspace:haumea_aluminum_ore",
            "bisquitspace:mars_aluminum_ore",
            "bisquitspace:venus_aluminum_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/cheese")),
            "bisquitspace:moon_cheese_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/coal")),
            "bisquitspace:barnarda_c_coal_ore",
            "bisquitspace:enceladus_coal_ore",
            "bisquitspace:mars_coal_ore",
            "bisquitspace:proxima_b_coal_ore",
            "bisquitspace:titan_coal_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/cobalt")),
            "bisquitspace:barnarda_c_cobalt_ore",
            "bisquitspace:cobalt_ore",
            "bisquitspace:miranda_cobalt_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/copper")),
            "bisquitspace:barnarda_c1_copper_ore",
            "bisquitspace:barnarda_c_copper_ore",
            "bisquitspace:copper_ore",
            "bisquitspace:io_copper_ore",
            "bisquitspace:mars_copper_ore",
            "bisquitspace:moon_copper_ore",
            "bisquitspace:proxima_b_copper_ore",
            "bisquitspace:venus_copper_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/desh")),
            "bisquitspace:mars_desh_ore",
            "bisquitspace:phobos_desh_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/diamond")),
            "bisquitspace:barnarda_c_diamond_ore",
            "bisquitspace:mars_diamond_ore",
            "bisquitspace:miranda_diamond_ore",
            "bisquitspace:proxima_b_diamond_ore",
            "bisquitspace:titan_diamond_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/dolomite")),
            "bisquitspace:ceres_dolomite_ore",
            "bisquitspace:miranda_dolomite_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/emerald")),
            "bisquitspace:europa_emerald_ore",
            "bisquitspace:titan_emerald_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/gold")),
            "bisquitspace:barnarda_c_gold_ore",
            "bisquitspace:mars_gold_ore",
            "bisquitspace:proxima_b_gold_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/ilmenite")),
            "bisquitspace:asteroid_ilmenite_ore",
            "bisquitspace:ganymede_titanium_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/iron")),
            "bisquitspace:asteroid_iron_ore",
            "bisquitspace:barnarda_c1_iron_ore",
            "bisquitspace:barnarda_c_iron_ore",
            "bisquitspace:mars_iron_ore",
            "bisquitspace:mercury_iron_ore",
            "bisquitspace:miranda_iron_ore",
            "bisquitspace:phobos_iron_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/lapis")),
            "bisquitspace:barnarda_c_lapis_ore",
            "bisquitspace:titan_lapis_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/lead")),
            "bisquitspace:venus_galena_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/magnesium")),
            "bisquitspace:ganymede_magnesium_ore",
            "bisquitspace:mercury_magnesium_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/meteoric_iron")),
            "bisquitspace:ceres_meteoriciron_ore",
            "bisquitspace:phobos_meteoriciron_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/meteroric_iron")),
            "bisquitspace:ceres_meteoriciron_ore",
            "bisquitspace:phobos_meteoriciron_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/nickel")),
            "bisquitspace:barnarda_c_nickel_ore",
            "bisquitspace:mercury_nickel_ore",
            "bisquitspace:miranda_nickel_ore",
            "bisquitspace:nickel_ore",
            "bisquitspace:phobos_nickel_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/onyx")),
            "bisquitspace:barnarda_c1_onyx_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/quartz")),
            "bisquitspace:barnarda_c_quartz_ore",
            "bisquitspace:miranda_quartz_ore",
            "bisquitspace:venus_quartz_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/redstone")),
            "bisquitspace:barnarda_c_redstone_ore",
            "bisquitspace:mars_redstone_ore",
            "bisquitspace:titan_redstone_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/sapphire")),
            "bisquitspace:moon_sapphire_ore",
            "bisquitspace:titan_sapphire_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/silicon")),
            "bisquitspace:barnarda_c_silicon_ore",
            "bisquitspace:europa_silicon_ore",
            "bisquitspace:mars_silicon_ore",
            "bisquitspace:proxima_b_silicon_ore",
            "bisquitspace:silicon_ore",
            "bisquitspace:venus_silicon_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/solar")),
            "bisquitspace:venus_solar_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/sulfur")),
            "bisquitspace:io_sulfur_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/tin")),
            "bisquitspace:barnarda_c1_tin_ore",
            "bisquitspace:barnarda_c_tin_ore",
            "bisquitspace:mars_tin_ore",
            "bisquitspace:moon_tin_ore",
            "bisquitspace:proxima_b_tin_ore",
            "bisquitspace:tin_ore",
            "bisquitspace:venus_tin_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/titanium")),
            "bisquitspace:ganymede_titanium_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/uranium")),
            "bisquitspace:uranium_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores/volcanic")),
            "bisquitspace:io_volcanic_ore",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:stones")),
            "bisquitspace:barnarda_c1_stone",
            "bisquitspace:barnarda_c_stone",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:storage_blocks")),
            "bisquitspace:aluminum_block",
            "bisquitspace:cobalt_block",
            "bisquitspace:copper_block",
            "bisquitspace:desh_block",
            "bisquitspace:lead_block",
            "bisquitspace:magnesium_block",
            "bisquitspace:meteoric_iron_block",
            "bisquitspace:nickel_block",
            "bisquitspace:silicon_block",
            "bisquitspace:tin_block",
            "bisquitspace:titanium_block",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:storage_blocks/aluminum")),
            "bisquitspace:aluminum_block",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:storage_blocks/cobalt")),
            "bisquitspace:cobalt_block",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:storage_blocks/copper")),
            "bisquitspace:copper_block",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:storage_blocks/desh")),
            "bisquitspace:desh_block",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:storage_blocks/lead")),
            "bisquitspace:lead_block",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:storage_blocks/magnesium")),
            "bisquitspace:magnesium_block",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:storage_blocks/meteoric_iron")),
            "bisquitspace:meteoric_iron_block",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:storage_blocks/nickel")),
            "bisquitspace:nickel_block",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:storage_blocks/silicon")),
            "bisquitspace:silicon_block",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:storage_blocks/tin")),
            "bisquitspace:tin_block",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:storage_blocks/titanium")),
            "bisquitspace:titanium_block",
        )
        ExtraTags.block(
            TagKey.create(Registries.BLOCK, ResourceLocation.parse("minecraft:dirt")),
            "bisquitspace:barnarda_c_dirt",
            "bisquitspace:barnarda_c_dirt_1",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("bisquitspace:charcoal")),
            "minecraft:charcoal",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("bisquitspace:cobblestone")),
            "bisquitspace:barnarda_c_cobblestone",
            "bisquitspace:haumea_cobblestone",
            "bisquitspace:mars_cobblestone",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("bisquitspace:item_charcoal")),
            "minecraft:charcoal",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("bisquitspace:item_coal")),
            "minecraft:coal",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("bisquitspace:sand")),
            "bisquitspace:barnarda_c_sand",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("bisquitspace:sandstone")),
            "bisquitspace:barnarda_c_sandstone",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("bisquitspace:shard_iron")),
            "bisquitspace:iron_shard",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("bisquitspace:shard_titanium")),
            "bisquitspace:titanium_shard",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("bisquitspace:turf_moon")),
            "bisquitspace:moon_turf",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("bisquitspace:wafer_modern")),
            "bisquitspace:wafer_modern",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:dusts/sulfur")),
            "bisquitspace:sulfur",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:dusts/titanium")),
            "bisquitspace:titanium_dust",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ingots/desh")),
            "bisquitspace:desh_ingot",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ingots/meteoric_iron")),
            "bisquitspace:meteoric_iron_ingot",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ingots/titanium")),
            "bisquitspace:titanium_ingot",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores")),
            "bisquitspace:aluminum_ore",
            "bisquitspace:asteroid_aluminum_ore",
            "bisquitspace:asteroid_ilmenite_ore",
            "bisquitspace:asteroid_iron_ore",
            "bisquitspace:barnarda_c1_copper_ore",
            "bisquitspace:barnarda_c1_iron_ore",
            "bisquitspace:barnarda_c1_onyx_ore",
            "bisquitspace:barnarda_c1_tin_ore",
            "bisquitspace:barnarda_c_aluminum_ore",
            "bisquitspace:barnarda_c_coal_ore",
            "bisquitspace:barnarda_c_cobalt_ore",
            "bisquitspace:barnarda_c_copper_ore",
            "bisquitspace:barnarda_c_diamond_ore",
            "bisquitspace:barnarda_c_gold_ore",
            "bisquitspace:barnarda_c_iron_ore",
            "bisquitspace:barnarda_c_lapis_ore",
            "bisquitspace:barnarda_c_nickel_ore",
            "bisquitspace:barnarda_c_quartz_ore",
            "bisquitspace:barnarda_c_redstone_ore",
            "bisquitspace:barnarda_c_silicon_ore",
            "bisquitspace:barnarda_c_tin_ore",
            "bisquitspace:ceres_dolomite_ore",
            "bisquitspace:ceres_meteoriciron_ore",
            "bisquitspace:cobalt_ore",
            "bisquitspace:copper_ore",
            "bisquitspace:enceladus_coal_ore",
            "bisquitspace:europa_aluminum_ore",
            "bisquitspace:europa_emerald_ore",
            "bisquitspace:europa_silicon_ore",
            "bisquitspace:ganymede_magnesium_ore",
            "bisquitspace:ganymede_titanium_ore",
            "bisquitspace:haumea_aluminum_ore",
            "bisquitspace:io_copper_ore",
            "bisquitspace:io_sulfur_ore",
            "bisquitspace:io_volcanic_ore",
            "bisquitspace:mars_aluminum_ore",
            "bisquitspace:mars_coal_ore",
            "bisquitspace:mars_copper_ore",
            "bisquitspace:mars_desh_ore",
            "bisquitspace:mars_diamond_ore",
            "bisquitspace:mars_gold_ore",
            "bisquitspace:mars_iron_ore",
            "bisquitspace:mars_redstone_ore",
            "bisquitspace:mars_silicon_ore",
            "bisquitspace:mars_tin_ore",
            "bisquitspace:mercury_iron_ore",
            "bisquitspace:mercury_magnesium_ore",
            "bisquitspace:mercury_nickel_ore",
            "bisquitspace:miranda_cobalt_ore",
            "bisquitspace:miranda_diamond_ore",
            "bisquitspace:miranda_dolomite_ore",
            "bisquitspace:miranda_iron_ore",
            "bisquitspace:miranda_nickel_ore",
            "bisquitspace:miranda_quartz_ore",
            "bisquitspace:moon_cheese_ore",
            "bisquitspace:moon_copper_ore",
            "bisquitspace:moon_sapphire_ore",
            "bisquitspace:moon_tin_ore",
            "bisquitspace:nickel_ore",
            "bisquitspace:phobos_desh_ore",
            "bisquitspace:phobos_iron_ore",
            "bisquitspace:phobos_meteoriciron_ore",
            "bisquitspace:phobos_nickel_ore",
            "bisquitspace:proxima_b_coal_ore",
            "bisquitspace:proxima_b_copper_ore",
            "bisquitspace:proxima_b_diamond_ore",
            "bisquitspace:proxima_b_gold_ore",
            "bisquitspace:proxima_b_silicon_ore",
            "bisquitspace:proxima_b_tin_ore",
            "bisquitspace:silicon_ore",
            "bisquitspace:tin_ore",
            "bisquitspace:titan_coal_ore",
            "bisquitspace:titan_diamond_ore",
            "bisquitspace:titan_emerald_ore",
            "bisquitspace:titan_lapis_ore",
            "bisquitspace:titan_redstone_ore",
            "bisquitspace:titan_sapphire_ore",
            "bisquitspace:uranium_ore",
            "bisquitspace:venus_aluminum_ore",
            "bisquitspace:venus_copper_ore",
            "bisquitspace:venus_galena_ore",
            "bisquitspace:venus_quartz_ore",
            "bisquitspace:venus_silicon_ore",
            "bisquitspace:venus_solar_ore",
            "bisquitspace:venus_tin_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/aluminum")),
            "bisquitspace:aluminum_ore",
            "bisquitspace:asteroid_aluminum_ore",
            "bisquitspace:barnarda_c_aluminum_ore",
            "bisquitspace:europa_aluminum_ore",
            "bisquitspace:haumea_aluminum_ore",
            "bisquitspace:mars_aluminum_ore",
            "bisquitspace:venus_aluminum_ore",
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
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/cobalt")),
            "bisquitspace:barnarda_c_cobalt_ore",
            "bisquitspace:cobalt_ore",
            "bisquitspace:miranda_cobalt_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/copper")),
            "bisquitspace:barnarda_c1_copper_ore",
            "bisquitspace:barnarda_c_copper_ore",
            "bisquitspace:copper_ore",
            "bisquitspace:io_copper_ore",
            "bisquitspace:mars_copper_ore",
            "bisquitspace:moon_copper_ore",
            "bisquitspace:proxima_b_copper_ore",
            "bisquitspace:venus_copper_ore",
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
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/dolomite")),
            "bisquitspace:ceres_dolomite_ore",
            "bisquitspace:miranda_dolomite_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/emerald")),
            "bisquitspace:europa_emerald_ore",
            "bisquitspace:titan_emerald_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/ilmenite")),
            "bisquitspace:asteroid_ilmenite_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/iron")),
            "bisquitspace:asteroid_iron_ore",
            "bisquitspace:barnarda_c1_iron_ore",
            "bisquitspace:barnarda_c_iron_ore",
            "bisquitspace:mars_iron_ore",
            "bisquitspace:mercury_iron_ore",
            "bisquitspace:miranda_iron_ore",
            "bisquitspace:phobos_iron_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/lapis")),
            "bisquitspace:barnarda_c_lapis_ore",
            "bisquitspace:titan_lapis_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/lead")),
            "bisquitspace:venus_galena_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/magnesium")),
            "bisquitspace:ganymede_magnesium_ore",
            "bisquitspace:mercury_magnesium_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/meteoric_iron")),
            "bisquitspace:ceres_meteoriciron_ore",
            "bisquitspace:phobos_meteoriciron_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/meteroric_iron")),
            "bisquitspace:ceres_meteoriciron_ore",
            "bisquitspace:phobos_meteoriciron_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/nickel")),
            "bisquitspace:barnarda_c_nickel_ore",
            "bisquitspace:mercury_nickel_ore",
            "bisquitspace:miranda_nickel_ore",
            "bisquitspace:nickel_ore",
            "bisquitspace:phobos_nickel_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/onyx")),
            "bisquitspace:barnarda_c1_onyx_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/quartz")),
            "bisquitspace:barnarda_c_quartz_ore",
            "bisquitspace:miranda_quartz_ore",
            "bisquitspace:venus_quartz_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/redstone")),
            "bisquitspace:barnarda_c_redstone_ore",
            "bisquitspace:mars_redstone_ore",
            "bisquitspace:titan_redstone_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/sapphire")),
            "bisquitspace:moon_sapphire_ore",
            "bisquitspace:titan_sapphire_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/silicon")),
            "bisquitspace:barnarda_c_silicon_ore",
            "bisquitspace:europa_silicon_ore",
            "bisquitspace:mars_silicon_ore",
            "bisquitspace:proxima_b_silicon_ore",
            "bisquitspace:silicon_ore",
            "bisquitspace:venus_silicon_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/solar")),
            "bisquitspace:venus_solar_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/sulfur")),
            "bisquitspace:io_sulfur_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/tin")),
            "bisquitspace:barnarda_c1_tin_ore",
            "bisquitspace:barnarda_c_tin_ore",
            "bisquitspace:mars_tin_ore",
            "bisquitspace:moon_tin_ore",
            "bisquitspace:proxima_b_tin_ore",
            "bisquitspace:tin_ore",
            "bisquitspace:venus_tin_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/titanium")),
            "bisquitspace:ganymede_titanium_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/uranium")),
            "bisquitspace:uranium_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/volcanic")),
            "bisquitspace:io_volcanic_ore",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:storage_blocks")),
            "bisquitspace:aluminum_block",
            "bisquitspace:cobalt_block",
            "bisquitspace:copper_block",
            "bisquitspace:desh_block",
            "bisquitspace:lead_block",
            "bisquitspace:magnesium_block",
            "bisquitspace:meteoric_iron_block",
            "bisquitspace:nickel_block",
            "bisquitspace:silicon_block",
            "bisquitspace:tin_block",
            "bisquitspace:titanium_block",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:storage_blocks/aluminum")),
            "bisquitspace:aluminum_block",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:storage_blocks/cobalt")),
            "bisquitspace:cobalt_block",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:storage_blocks/copper")),
            "bisquitspace:copper_block",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:storage_blocks/desh")),
            "bisquitspace:desh_block",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:storage_blocks/lead")),
            "bisquitspace:lead_block",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:storage_blocks/magnesium")),
            "bisquitspace:magnesium_block",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:storage_blocks/meteoric_iron")),
            "bisquitspace:meteoric_iron_block",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:storage_blocks/nickel")),
            "bisquitspace:nickel_block",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:storage_blocks/silicon")),
            "bisquitspace:silicon_block",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:storage_blocks/tin")),
            "bisquitspace:tin_block",
        )
        ExtraTags.item(
            TagKey.create(Registries.ITEM, ResourceLocation.parse("c:storage_blocks/titanium")),
            "bisquitspace:titanium_block",
        )
    }
}
