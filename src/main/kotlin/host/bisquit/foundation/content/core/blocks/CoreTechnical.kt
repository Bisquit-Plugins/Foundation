package host.bisquit.foundation.content.core.blocks

import host.bisquit.foundation.core.registry.BlockEntry
import host.bisquit.foundation.core.registry.Drops
import host.bisquit.foundation.dungeon.DungeonSpawnerBlock
import host.bisquit.foundation.dungeon.DungeonTier
import host.bisquit.foundation.fixture.OxygenTorchBlock
import host.bisquit.foundation.fixture.OxygenWallTorchBlock
import host.bisquit.foundation.fluid.pipe.FluidPipeBlock
import host.bisquit.foundation.oxygen.AirLockSealBlock
import host.bisquit.foundation.oxygen.OxygenAirBlock
import host.bisquit.foundation.power.PowerPartBlock
import host.bisquit.foundation.rocket.LandingPadFullBlock
import host.bisquit.foundation.rocket.PadKind
import net.minecraft.core.Direction
import net.minecraft.world.item.StandingAndWallBlockItem
import net.minecraft.world.level.block.AirBlock
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.sounds.BlockSoundSets
import net.minecraft.world.level.block.TorchBlock
import net.minecraft.world.level.block.state.BlockBehaviour.Properties
import net.minecraft.world.level.material.MapColor
import net.minecraft.world.level.material.PushReaction
import java.util.function.Supplier

private fun gas(light: Int = 0): Properties =
    Properties.of().strength(0f, 600f).replaceable().noCollision().noLootTable().air().pushReaction(PushReaction.POPPED).lightLevel { light }

private fun torch(light: Int): Properties =
    Properties.of().noCollision().instabreak().sound(BlockSoundSets.WOOD).lightLevel { light }.pushReaction(PushReaction.POPPED)

private fun unbreakable(): Properties = Properties.of().strength(-1f, 0f)

/** Blocks the game places by itself: oxygen, torches in vacuum, multiblock fillers. None are in a creative tab. */
object CoreTechnical : GalacticraftBlocks("core_technical") {
    val BREATHABLE_AIR = spaceBlock("breathable_air", tab = null, blockItem = null) { OxygenAirBlock(gas()) }.dropsNothing()
    val BRIGHT_AIR = spaceBlock("bright_air", tab = null, blockItem = null) { AirBlock(gas(15)) }.dropsNothing()
    val BRIGHT_BREATHABLE_AIR = spaceBlock("bright_breathable_air", tab = null, blockItem = null) { OxygenAirBlock(gas(15)) }.dropsNothing()

    val UNLIT_WALL_TORCH = spaceBlock("unlit_wall_torch", tab = null, blockItem = null) { OxygenWallTorchBlock(false, torch(3)) }
        .dropsOther(Supplier { UNLIT_TORCH_LIT.get() })
    val UNLIT_WALL_TORCH_LIT = spaceBlock("unlit_wall_torch_lit", tab = null, blockItem = null) { OxygenWallTorchBlock(true, torch(14)) }
        .dropsOther(Supplier { UNLIT_TORCH_LIT.get() })
    val UNLIT_TORCH = spaceBlock(
        "unlit_torch",
        tab = null,
        blockItem = { block, properties -> StandingAndWallBlockItem(block, UNLIT_WALL_TORCH.get(), Direction.DOWN, properties) },
    ) { OxygenTorchBlock(false, torch(3)) }.dropsOther(Supplier { UNLIT_TORCH_LIT.get() })
    val UNLIT_TORCH_LIT: BlockEntry<TorchBlock> = spaceBlock(
        "unlit_torch_lit",
        tab = null,
        blockItem = { block, properties -> StandingAndWallBlockItem(block, UNLIT_WALL_TORCH_LIT.get(), Direction.DOWN, properties) },
    ) { OxygenTorchBlock(true, torch(14)) }

    val LANDING_PAD_FULL = spaceBlock("landing_pad_full", tab = null, blockItem = null) {
        LandingPadFullBlock(PadKind.STANDARD, metal(1f, 6f).noOcclusion())
    }.pickaxe().drops(Drops.Custom { fixedLoot(CoreMachines.LANDING_PAD, 9) })
    val BUGGY_FUELING_PAD_FULL = spaceBlock("buggy_fueling_pad_full", tab = null, blockItem = null) {
        ShapedBlock(metal(1f, 6f).noOcclusion(), Block.box(0.0, 0.0, 0.0, 16.0, 3.0, 16.0))
    }.pickaxe().drops(Drops.Custom { fixedLoot(CoreMachines.BUGGY_FUELING_PAD, 9) })

    val MULTIBLOCK_PART = spaceBlock("multiblock_part", tab = null, blockItem = null) {
        PowerPartBlock(Properties.of().mapColor(MapColor.METAL).strength(1f, 600000000000000f).sound(BlockSoundSets.METAL).noOcclusion())
    }.dropsNothing()
    val SPACE_STATION_BASE = spaceBlock("space_station_base", tab = null,
        blockItem = null) { Block(unbreakable().mapColor(MapColor.STONE).noOcclusion()) }.dropsNothing()
    val BOSS_SPAWNER = spaceBlock("boss_spawner", tab = null, blockItem = null) { DungeonSpawnerBlock(DungeonTier.MOON) }.dropsNothing()
    val AIR_LOCK_SEAL = spaceBlock("air_lock_seal", tab = null, blockItem = null) {
        AirLockSealBlock(Properties.of().mapColor(MapColor.METAL).strength(1000f, 1000f).sound(BlockSoundSets.METAL).noOcclusion())
    }.dropsNothing()
    val PULL_FLUID_PIPE = spaceBlock("pull_fluid_pipe", tab = null, blockItem = null) { FluidPipeBlock(fluidPipe(), pull = true) }
        .dropsOther(CoreMachines.FLUID_PIPE)
}
