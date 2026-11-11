package host.bisquit.space.content.mars

import host.bisquit.space.core.block.FacingBlock
import host.bisquit.space.core.registry.Tab
import host.bisquit.space.core.registry.ToolLevel
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.SoundType
import net.minecraft.world.level.block.state.BlockBehaviour.Properties
import net.minecraft.world.level.material.MapColor

object MarsBlocks : MarsBlockModule("mars_blocks") {
    val CAVERNOUS_VINE = marsBlock("mars_cavernous_vine") { CavernousVineBlock() }
    val RED_SLIMELING_EGG = marsBlock("red_slimeling_egg") { host.bisquit.space.creature.SlimelingEggBlock(0xff0000) }.pickaxe(ToolLevel.DIAMOND)
    val BLUE_SLIMELING_EGG = marsBlock("blue_slimeling_egg") { host.bisquit.space.creature.SlimelingEggBlock(0x0000ff) }.pickaxe(ToolLevel.DIAMOND)
    val YELLOW_SLIMELING_EGG = marsBlock("yellow_slimeling_egg") { host.bisquit.space.creature.SlimelingEggBlock(0xffff00) }.pickaxe(ToolLevel.DIAMOND)
    val CREEPER_EGG = marsBlock("mars_creeper_egg") { CreeperEggBlock() }
    val TREASURE_CHEST = marsBlock("tier_2_treasure_chest") {
        host.bisquit.space.dungeon.DungeonChestBlock(host.bisquit.space.dungeon.DungeonTier.MARS)
    }

    private fun machine() = Properties.of().mapColor(MapColor.METAL).strength(1.8f).sound(SoundType.METAL)
    val TERRAFORMER = marsBlock("terraformer", Tab.MACHINES) { FacingBlock(machine().noOcclusion()) }
    val CRYOGENIC_CHAMBER = marsBlock("cryogenic_chamber", Tab.MACHINES) { FacingBlock(machine().noOcclusion()) }
    val LAUNCH_CONTROLLER = marsBlock("launch_controller", Tab.MACHINES) { host.bisquit.space.logistics.LaunchControllerBlock(machine().noOcclusion()) }
    val GAS_LIQUEFIER = marsBlock("gas_liquefier", Tab.MACHINES) { FacingBlock(machine()) }
    val METHANE_SYNTHESIZER = marsBlock("methane_synthesizer", Tab.MACHINES) { FacingBlock(machine()) }
    val ELECTROLYZER = marsBlock("water_electrolyzer", Tab.MACHINES) { FacingBlock(machine()) }
    val BOSS_SPAWNER = marsBlock("mars_boss_spawner") { host.bisquit.space.dungeon.DungeonSpawnerBlock(host.bisquit.space.dungeon.DungeonTier.MARS) }.dropsNothing()
}
