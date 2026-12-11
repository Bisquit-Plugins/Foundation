package host.bisquit.foundation.content.gs.solar

import host.bisquit.foundation.content.core.items.dropsRaw
import host.bisquit.foundation.core.registry.ContentModule
import host.bisquit.foundation.core.registry.SpaceRarity
import host.bisquit.foundation.core.registry.Tab
import host.bisquit.foundation.core.registry.ToolLevel
import host.bisquit.foundation.vehicle.VehicleItem
import host.bisquit.foundation.vehicle.VehicleKind
import net.minecraft.world.item.Item
import net.minecraft.world.level.block.sounds.BlockSoundSets
import net.minecraft.world.level.block.state.BlockBehaviour.Properties
import net.minecraft.world.level.material.MapColor

object MarsContent : ContentModule("gs_mars") {
    val MARS_DIAMOND_ORE = block("mars_diamond_ore") { SolarDropBlock(Properties.of().mapColor(MapColor.STONE).strength(2f,
        2f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops(), "minecraft:diamond", fortune = true) }.drops(solarDrops).pickaxe(ToolLevel.IRON)
    val MARS_GOLD_ORE = block("mars_gold_ore", Properties.of().mapColor(MapColor.STONE).strength(2f,
        2f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops()).pickaxe(ToolLevel.IRON).dropsRaw()
    val MARS_COAL_ORE = block("mars_coal_ore") { SolarDropBlock(Properties.of().mapColor(MapColor.STONE).strength(2f,
        2f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops(), "minecraft:coal", fortune = true) }.drops(solarDrops).pickaxe(ToolLevel.IRON)
    val MARS_REDSTONE_ORE = block("mars_redstone_ore") { SolarDropBlock(Properties.of().mapColor(MapColor.STONE).strength(2f,
        2f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops(), "minecraft:redstone", bonus = 4, fortune = true) }.drops(solarDrops).pickaxe(ToolLevel.IRON)
    val MARS_SILICON_ORE = block("mars_silicon_ore") { SolarDropBlock(Properties.of().mapColor(MapColor.STONE).strength(2f,
        2f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops(), "foundation:raw_silicon", bonus = 2,
        fortune = true) }.drops(solarDrops).pickaxe(ToolLevel.IRON)
    val MARS_ALUMINUM_ORE = block("mars_aluminum_ore", Properties.of().mapColor(MapColor.STONE).strength(2f,
        2f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops()).pickaxe(ToolLevel.IRON).dropsRaw()
    val MARS_ROVER = item("mars_rover", Tab.GEAR) { VehicleItem(Item.Properties().stacksTo(1).rarity(SpaceRarity.SPACE), VehicleKind.MARS_ROVER) }
    val MARS_ROVER_PREFUELED = item("mars_rover_prefueled", Tab.GEAR) {
        VehicleItem(Item.Properties().stacksTo(1).rarity(SpaceRarity.SPACE), VehicleKind.MARS_ROVER, prefueled = true)
    }
}
