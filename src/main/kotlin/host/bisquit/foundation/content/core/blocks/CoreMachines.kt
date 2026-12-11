package host.bisquit.foundation.content.core.blocks

import host.bisquit.foundation.core.block.FacingBlock
import host.bisquit.foundation.core.registry.Tab
import host.bisquit.foundation.crafting.Fabricators
import host.bisquit.foundation.crafting.WorkbenchBlock
import host.bisquit.foundation.display.DisplayBlock
import host.bisquit.foundation.dungeon.DungeonChestBlock
import host.bisquit.foundation.dungeon.DungeonTier
import host.bisquit.foundation.energy.wire.WireBlock
import host.bisquit.foundation.energy.wire.WireTier
import host.bisquit.foundation.fixture.DishBlock
import host.bisquit.foundation.fixture.EnclosedWireBlock
import host.bisquit.foundation.fixture.FixtureMachines
import host.bisquit.foundation.fluid.pipe.FluidPipeBlock
import host.bisquit.foundation.fluid.tank.FluidTankBlock
import host.bisquit.foundation.logistics.LogisticsMachines
import host.bisquit.foundation.machine.MachineBlock
import host.bisquit.foundation.machine.compressor.Compressors
import host.bisquit.foundation.machine.furnace.Furnaces
import host.bisquit.foundation.machine.generator.Generators
import host.bisquit.foundation.machine.storage.EnergyStorageBlock
import host.bisquit.foundation.machine.storage.EnergyStorageMachines
import host.bisquit.foundation.oxygen.AirLockControllerBlock
import host.bisquit.foundation.oxygen.AirLockFrameBlock
import host.bisquit.foundation.oxygen.OxygenDetectorBlock
import host.bisquit.foundation.oxygen.OxygenMachines
import host.bisquit.foundation.oxygen.OxygenStorageBlock
import host.bisquit.foundation.power.PowerBlock
import host.bisquit.foundation.power.PowerKind
import host.bisquit.foundation.refining.ProcessingBlock
import host.bisquit.foundation.refining.RefiningMachines
import host.bisquit.foundation.rocket.LandingPadBlock
import host.bisquit.foundation.rocket.PadKind
import host.bisquit.foundation.utility.ArcLampBlock
import host.bisquit.foundation.utility.CubeArcLampBlock
import host.bisquit.foundation.utility.EmergencyPostBlock
import host.bisquit.foundation.utility.HydraulicPlatformBlock
import host.bisquit.foundation.utility.MagneticCraftingBlock
import host.bisquit.foundation.utility.TelemetryBlock
import host.bisquit.foundation.utility.UtilityMachines
import host.bisquit.foundation.vehicle.BuggyFuelingPad
import host.bisquit.foundation.world.travel.ParachestBlock
import net.minecraft.world.level.block.sounds.BlockSoundSets
import net.minecraft.world.level.block.state.BlockBehaviour.Properties
import net.minecraft.world.level.material.MapColor

/** Machine casing that any tool, or none, can break. */
private fun machine(): Properties = Properties.of().mapColor(MapColor.METAL).strength(1f).sound(BlockSoundSets.METAL)

private fun wire(): Properties = Properties.of().strength(0.075f, 0.12f).sound(BlockSoundSets.WOOL).noOcclusion()

internal fun fluidPipe(): Properties = Properties.of().strength(0.3f).sound(BlockSoundSets.GLASS).noOcclusion()

private fun sealable(): Properties = Properties.of().mapColor(MapColor.CLAY).strength(0.4f)

/** Galacticraft core machines and other functional blocks. Their logic lives elsewhere; these are the blocks. */
object CoreMachines : GalacticraftBlocks("core_machines") {
    private fun machine(id: String, properties: Properties = machine()) = spaceBlock(id, Tab.MACHINES) { FacingBlock(properties) }.pickaxe()

    val COAL_GENERATOR = spaceBlock("coal_generator", Tab.MACHINES) { MachineBlock(machine(), Generators.COAL_GENERATOR) }.pickaxe()
    val COMPRESSOR = spaceBlock("compressor", Tab.MACHINES) { MachineBlock(machine(), Compressors.COMPRESSOR) }.pickaxe()
    val ENERGY_STORAGE_MODULE = spaceBlock("energy_storage_module", Tab.MACHINES) { EnergyStorageBlock(machine(), EnergyStorageMachines.MODULE) }.pickaxe()
    val ELECTRIC_FURNACE = spaceBlock("electric_furnace", Tab.MACHINES) { MachineBlock(machine(), Furnaces.ELECTRIC_FURNACE) }.pickaxe()
    val ENERGY_STORAGE_CLUSTER = spaceBlock("energy_storage_cluster", Tab.MACHINES) { EnergyStorageBlock(machine(), EnergyStorageMachines.CLUSTER) }.pickaxe()
    val ELECTRIC_ARC_FURNACE = spaceBlock("electric_arc_furnace", Tab.MACHINES) { MachineBlock(machine(), Furnaces.ARC_FURNACE) }.pickaxe()
    val ELECTRIC_COMPRESSOR = spaceBlock("electric_compressor", Tab.MACHINES) { MachineBlock(machine(), Compressors.ELECTRIC_COMPRESSOR) }.pickaxe()
    val CIRCUIT_FABRICATOR = spaceBlock("circuit_fabricator", Tab.MACHINES) { MachineBlock(machine(), Fabricators.BASIC) }.pickaxe()
    val OXYGEN_STORAGE_MODULE = spaceBlock("oxygen_storage_module", Tab.MACHINES) { OxygenStorageBlock(machine(), OxygenMachines.STORAGE) }.pickaxe()
    val DECONSTRUCTOR = spaceBlock("deconstructor", Tab.MACHINES) { MachineBlock(machine(), UtilityMachines.DECONSTRUCTOR) }.pickaxe()
    val CHROMATIC_APPLICATOR = spaceBlock("chromatic_applicator", Tab.MACHINES) { MachineBlock(machine(), UtilityMachines.PAINTER) }.pickaxe()
    val ADVANCED_COMPRESSOR = spaceBlock("advanced_compressor", Tab.MACHINES) { MachineBlock(metal(1f, 1f), FixtureMachines.COMPRESSOR) }.pickaxe()

    val OXYGEN_DISTRIBUTOR = spaceBlock("oxygen_distributor", Tab.MACHINES) { MachineBlock(rock(1f, 1f).sound(BlockSoundSets.METAL).noOcclusion(),
        OxygenMachines.DISTRIBUTOR) }.pickaxe()
    val OXYGEN_COLLECTOR = spaceBlock("oxygen_collector", Tab.MACHINES) { MachineBlock(rock(1f, 1f).sound(BlockSoundSets.METAL),
        OxygenMachines.COLLECTOR) }.pickaxe()
    val OXYGEN_COMPRESSOR = spaceBlock("oxygen_compressor", Tab.MACHINES) { MachineBlock(rock(1f, 1f).sound(BlockSoundSets.METAL),
        OxygenMachines.COMPRESSOR) }.pickaxe()
    val OXYGEN_DECOMPRESSOR = spaceBlock("oxygen_decompressor", Tab.MACHINES) { MachineBlock(rock(1f, 1f).sound(BlockSoundSets.METAL),
        OxygenMachines.DECOMPRESSOR) }.pickaxe()
    val OXYGEN_SEALER = spaceBlock("oxygen_sealer", Tab.MACHINES) { MachineBlock(rock(1f, 1f).sound(BlockSoundSets.METAL), OxygenMachines.SEALER) }.pickaxe()
    val REFINERY = spaceBlock("refinery", Tab.MACHINES) { ProcessingBlock(rock(1f, 1f).sound(BlockSoundSets.METAL), RefiningMachines.REFINERY,
        refinery = true) }.pickaxe()
    val FUEL_LOADER = spaceBlock("fuel_loader", Tab.MACHINES) { MachineBlock(rock(1f, 1f).sound(BlockSoundSets.METAL), RefiningMachines.FUEL_LOADER) }.pickaxe()
    val CARGO_LOADER = spaceBlock("cargo_loader", Tab.MACHINES) { MachineBlock(rock(1f, 1f).sound(BlockSoundSets.METAL), LogisticsMachines.LOADER) }.pickaxe()
    val CARGO_UNLOADER = spaceBlock("cargo_unloader", Tab.MACHINES) { MachineBlock(rock(1f, 1f).sound(BlockSoundSets.METAL), LogisticsMachines.UNLOADER) }.pickaxe()
    val BASIC_SOLAR_PANEL = spaceBlock("basic_solar_panel", Tab.MACHINES) { PowerBlock(metal(1f, 1f).noOcclusion(), PowerKind.BASIC_SOLAR) }.pickaxe()
    val ADVANCED_SOLAR_PANEL = spaceBlock("advanced_solar_panel", Tab.MACHINES) { PowerBlock(metal(1f, 1f).noOcclusion(), PowerKind.ADVANCED_SOLAR) }.pickaxe()
    val COMPACT_ROCKET_ASSEMBLER = spaceBlock("compact_rocket_assembler", Tab.MACHINES) { WorkbenchBlock(metal(2.5f, 2.5f).noOcclusion(),
        compact = true) }.pickaxe()

    val PARACHEST = spaceBlock("parachest",
        Tab.MACHINES) { ParachestBlock(Properties.of().mapColor(MapColor.WOOD).strength(3f).sound(BlockSoundSets.WOOD).noOcclusion()) }.axe()
    val TIER_1_TREASURE_CHEST = spaceBlock("tier_1_treasure_chest", Tab.BLOCKS) {
        DungeonChestBlock(DungeonTier.MOON)
    }.pickaxe()

    val OXYGEN_DETECTOR = spaceBlock("oxygen_detector", Tab.MACHINES) { OxygenDetectorBlock(metal(1f, 1f)) }.pickaxe()
    val COMMUNICATIONS_DISH = spaceBlock("communications_dish", Tab.MACHINES) { DishBlock(metal(1f, 1f).noOcclusion()) }.pickaxe()
    val TELEMETRY_UNIT = spaceBlock("telemetry_unit", Tab.MACHINES) { TelemetryBlock(metal(1f, 1f)) }.pickaxe()
    val DISPLAY_SCREEN = spaceBlock("display_screen", Tab.MACHINES) {
        DisplayBlock(Properties.of().strength(0.1f).sound(BlockSoundSets.GLASS).noOcclusion())
    }
    val ROCKET_ASSEMBLER = spaceBlock("rocket_assembler", Tab.MACHINES) { WorkbenchBlock(metal(2.5f, 2.5f).noOcclusion(), compact = false) }.pickaxe()
    val MAGNETIC_CRAFTING_TABLE = spaceBlock("magnetic_crafting_table", Tab.MACHINES) { MagneticCraftingBlock(metal(0.6f, 0.6f)) }.pickaxe()
    val FLUID_TANK = spaceBlock("fluid_tank", Tab.MACHINES) {
        FluidTankBlock(Properties.of().strength(3f, 4.8f).sound(BlockSoundSets.GLASS).noOcclusion())
    }
    val LANDING_PAD = spaceBlock("landing_pad", Tab.MACHINES) { LandingPadBlock(PadKind.STANDARD, metal(1f, 6f)) }.pickaxe()
    val BUGGY_FUELING_PAD = spaceBlock("buggy_fueling_pad", Tab.MACHINES) {
        BuggyFuelingPad(metal(1f, 6f))
    }.pickaxe()
    val AIR_LOCK_FRAME = spaceBlock("air_lock_frame", Tab.MACHINES) { AirLockFrameBlock(rock(1f, 1f).sound(BlockSoundSets.METAL)) }.pickaxe()
    val AIR_LOCK_CONTROLLER = spaceBlock("air_lock_controller", Tab.MACHINES) { AirLockControllerBlock(rock(1f, 1f).sound(BlockSoundSets.METAL)) }.pickaxe()
    val EMERGENCY_POST = spaceBlock("emergency_post", Tab.MACHINES) { EmergencyPostBlock(metal(4f, 42f).lightLevel { 15 }.noOcclusion()) }.pickaxe()
    val HYDRAULIC_PLATFORM = spaceBlock("hydraulic_platform", Tab.MACHINES) { HydraulicPlatformBlock(metal(1f, 6f).noOcclusion()) }.pickaxe()
    val ARC_LAMP = spaceBlock("arc_lamp", Tab.MACHINES) {
        ArcLampBlock(Properties.of().strength(0.1f).sound(BlockSoundSets.METAL).lightLevel { if (it.getValue(ArcLampBlock.POWERED)) 0 else 13 }.noOcclusion())
    }
    val CUBE_ARC_LAMP = spaceBlock("cube_arc_lamp", Tab.MACHINES) {
        CubeArcLampBlock(Properties.of().strength(0.1f).sound(BlockSoundSets.METAL).lightLevel { if (it.getValue(CubeArcLampBlock.POWERED)) 0 else 15 })
    }

    val ALUMINUM_WIRE = spaceBlock("aluminum_wire", Tab.MACHINES) { WireBlock(WireTier.ALUMINUM, false, wire()) }
    val HEAVY_ALUMINUM_WIRE = spaceBlock("heavy_aluminum_wire", Tab.MACHINES) { WireBlock(WireTier.HEAVY, false, wire()) }
    val SWITCHABLE_ALUMINUM_WIRE = spaceBlock("switchable_aluminum_wire", Tab.MACHINES) { WireBlock(WireTier.ALUMINUM, true, wire()) }
    val SWITCHABLE_HEAVY_ALUMINUM_WIRE = spaceBlock("switchable_heavy_aluminum_wire", Tab.MACHINES) { WireBlock(WireTier.HEAVY, true, wire()) }
    val FLUID_PIPE = spaceBlock("fluid_pipe", Tab.MACHINES) { FluidPipeBlock(fluidPipe()) }

    val SEALABLE_ALUMINUM_WIRE = spaceBlock("sealable_aluminum_wire", Tab.MACHINES) { EnclosedWireBlock(WireTier.ALUMINUM, sealable()) }
    val SEALABLE_HEAVY_ALUMINUM_WIRE = spaceBlock("sealable_heavy_aluminum_wire", Tab.MACHINES) { EnclosedWireBlock(WireTier.HEAVY, sealable()) }
    val SEALABLE_FLUID_PIPE = spaceBlock("sealable_fluid_pipe", Tab.MACHINES) { FluidPipeBlock(sealable(), enclosed = true) }
}
