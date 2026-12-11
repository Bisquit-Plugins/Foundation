package host.bisquit.foundation.content.mars

import host.bisquit.foundation.core.registry.Tab
import host.bisquit.foundation.dungeon.DungeonChestBlock
import host.bisquit.foundation.dungeon.DungeonSpawnerBlock
import host.bisquit.foundation.dungeon.DungeonTier
import host.bisquit.foundation.fixture.CreeperEggBlock
import host.bisquit.foundation.logistics.LaunchControllerBlock
import host.bisquit.foundation.machine.MachineBlock
import host.bisquit.foundation.refining.ProcessingBlock
import host.bisquit.foundation.refining.RefiningMachines
import host.bisquit.foundation.utility.CryogenicBlock
import net.minecraft.world.level.block.sounds.BlockSoundSets
import net.minecraft.world.level.block.state.BlockBehaviour.Properties
import net.minecraft.world.level.material.MapColor

object MarsBlocks : MarsBlockModule("mars_blocks") {
    val CAVERNOUS_VINE = marsBlock("mars_cavernous_vine") { CavernousVineBlock() }
    val CREEPER_EGG = marsBlock("mars_creeper_egg") { CreeperEggBlock() }
    val TREASURE_CHEST = marsBlock("tier_2_treasure_chest") {
        DungeonChestBlock(DungeonTier.MARS)
    }

    private fun machine() = Properties.of().mapColor(MapColor.METAL).strength(1.8f).sound(BlockSoundSets.METAL)
    val TERRAFORMER = marsBlock("terraformer", Tab.MACHINES) { MachineBlock(machine().noOcclusion(), RefiningMachines.TERRAFORMER) }
    val CRYOGENIC_CHAMBER = marsBlock("cryogenic_chamber", Tab.MACHINES) { CryogenicBlock(machine().noOcclusion()) }
    val LAUNCH_CONTROLLER = marsBlock("launch_controller", Tab.MACHINES) { LaunchControllerBlock(machine().noOcclusion()) }
    val GAS_LIQUEFIER = marsBlock("gas_liquefier", Tab.MACHINES) { ProcessingBlock(machine(), RefiningMachines.LIQUEFIER, refinery = false) }
    val METHANE_SYNTHESIZER = marsBlock("methane_synthesizer", Tab.MACHINES) { MachineBlock(machine(), RefiningMachines.SYNTHESIZER) }
    val ELECTROLYZER = marsBlock("water_electrolyzer", Tab.MACHINES) { MachineBlock(machine(), RefiningMachines.ELECTROLYZER) }
    val BOSS_SPAWNER = block("mars_boss_spawner", tab = null) { DungeonSpawnerBlock(DungeonTier.MARS) }.dropsNothing()
}
