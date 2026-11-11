package host.bisquit.space.content.core.blocks

import host.bisquit.space.core.block.FacingBlock
import host.bisquit.space.core.registry.ContentModule
import host.bisquit.space.core.registry.Tab
import host.bisquit.space.energy.wire.WireBlock
import host.bisquit.space.energy.wire.WireTier
import host.bisquit.space.machine.MachineBlock
import host.bisquit.space.machine.compressor.Compressors
import host.bisquit.space.machine.furnace.Furnaces
import host.bisquit.space.machine.generator.Generators
import host.bisquit.space.machine.storage.EnergyStorageBlock
import host.bisquit.space.machine.storage.EnergyStorageMachines
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.SoundType
import net.minecraft.world.level.block.state.BlockBehaviour.Properties
import net.minecraft.world.level.material.MapColor

/** Machine casing that any tool, or none, can break. */
private fun machine(): Properties = Properties.of().mapColor(MapColor.METAL).strength(1f, 1.5f).sound(SoundType.METAL)

private fun wire(): Properties = Properties.of().strength(0.075f, 0.12f).sound(SoundType.WOOL).noOcclusion()

internal fun fluidPipe(): Properties = Properties.of().strength(0.3f, 1.5f).sound(SoundType.GLASS).noOcclusion()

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
    val CIRCUIT_FABRICATOR = spaceBlock("circuit_fabricator", Tab.MACHINES) { MachineBlock(machine(), host.bisquit.space.crafting.Fabricators.BASIC) }.pickaxe()
    val OXYGEN_STORAGE_MODULE = spaceBlock("oxygen_storage_module", Tab.MACHINES) { host.bisquit.space.oxygen.OxygenStorageBlock(machine(), host.bisquit.space.oxygen.OxygenMachines.STORAGE) }.pickaxe()
    val DECONSTRUCTOR = spaceBlock("deconstructor", Tab.MACHINES) { MachineBlock(machine(), host.bisquit.space.utility.UtilityMachines.DECONSTRUCTOR) }.pickaxe()
    val CHROMATIC_APPLICATOR = spaceBlock("chromatic_applicator", Tab.MACHINES) { MachineBlock(machine(), host.bisquit.space.utility.UtilityMachines.PAINTER) }.pickaxe()
    val ADVANCED_COMPRESSOR = machine("advanced_compressor")

    val OXYGEN_DISTRIBUTOR = spaceBlock("oxygen_distributor", Tab.MACHINES) { MachineBlock(metal(1f, 1.5f).noOcclusion(), host.bisquit.space.oxygen.OxygenMachines.DISTRIBUTOR) }.pickaxe()
    val OXYGEN_COLLECTOR = spaceBlock("oxygen_collector", Tab.MACHINES) { MachineBlock(metal(1f, 1.5f), host.bisquit.space.oxygen.OxygenMachines.COLLECTOR) }.pickaxe()
    val OXYGEN_COMPRESSOR = spaceBlock("oxygen_compressor", Tab.MACHINES) { MachineBlock(metal(1f, 1.5f), host.bisquit.space.oxygen.OxygenMachines.COMPRESSOR) }.pickaxe()
    val OXYGEN_DECOMPRESSOR = spaceBlock("oxygen_decompressor", Tab.MACHINES) { MachineBlock(metal(1f, 1.5f), host.bisquit.space.oxygen.OxygenMachines.DECOMPRESSOR) }.pickaxe()
    val OXYGEN_SEALER = spaceBlock("oxygen_sealer", Tab.MACHINES) { MachineBlock(metal(1f, 1.5f), host.bisquit.space.oxygen.OxygenMachines.SEALER) }.pickaxe()
    val REFINERY = spaceBlock("refinery", Tab.MACHINES) { host.bisquit.space.refining.ProcessingBlock(metal(1f, 1.5f), host.bisquit.space.refining.RefiningMachines.REFINERY, refinery = true) }.pickaxe()
    val FUEL_LOADER = spaceBlock("fuel_loader", Tab.MACHINES) { MachineBlock(metal(1f, 1.5f), host.bisquit.space.refining.RefiningMachines.FUEL_LOADER) }.pickaxe()
    val CARGO_LOADER = spaceBlock("cargo_loader", Tab.MACHINES) { MachineBlock(metal(1f, 1.5f), host.bisquit.space.logistics.LogisticsMachines.LOADER) }.pickaxe()
    val CARGO_UNLOADER = spaceBlock("cargo_unloader", Tab.MACHINES) { MachineBlock(metal(1f, 1.5f), host.bisquit.space.logistics.LogisticsMachines.UNLOADER) }.pickaxe()
    val BASIC_SOLAR_PANEL = spaceBlock("basic_solar_panel", Tab.MACHINES) { host.bisquit.space.power.PowerBlock(metal(1f, 1.5f).noOcclusion(), host.bisquit.space.power.PowerKind.BASIC_SOLAR) }.pickaxe()
    val ADVANCED_SOLAR_PANEL = spaceBlock("advanced_solar_panel", Tab.MACHINES) { host.bisquit.space.power.PowerBlock(metal(1f, 1.5f).noOcclusion(), host.bisquit.space.power.PowerKind.ADVANCED_SOLAR) }.pickaxe()
    val COMPACT_NASA_WORKBENCH = spaceBlock("compact_nasa_workbench", Tab.MACHINES) { host.bisquit.space.crafting.WorkbenchBlock(metal(2.5f, 2.5f).noOcclusion(), compact = true) }.pickaxe()

    val PARACHEST = spaceBlock("parachest", Tab.MACHINES) { host.bisquit.space.world.travel.ParachestBlock(Properties.of().mapColor(MapColor.WOOD).strength(3f).sound(SoundType.WOOD).noOcclusion()) }.axe()
    val TIER_1_TREASURE_CHEST = spaceBlock("tier_1_treasure_chest", Tab.MACHINES) {
        host.bisquit.space.dungeon.DungeonChestBlock(host.bisquit.space.dungeon.DungeonTier.MOON)
    }.pickaxe()

<<<<<<< HEAD
    val OXYGEN_DETECTOR = spaceBlock("oxygen_detector", Tab.MACHINES) { host.bisquit.space.oxygen.OxygenDetectorBlock(metal(1f, 1f)) }.pickaxe()
    val COMMUNICATIONS_DISH = spaceBlock("communications_dish", metal(1f, 1.5f).noOcclusion(), Tab.MACHINES).pickaxe()
    val TELEMETRY_UNIT = spaceBlock("telemetry_unit", Tab.MACHINES) { host.bisquit.space.utility.TelemetryBlock(metal(1f, 1.5f)) }.pickaxe()
    val DISPLAY_SCREEN = spaceBlock("display_screen", Tab.MACHINES) {
        ScreenBlock(Properties.of().strength(0.1f, 1.5f).sound(SoundType.GLASS).noOcclusion())
=======
    val OXYGEN_DETECTOR = block("oxygen_detector", Tab.MACHINES) { host.bisquit.space.oxygen.OxygenDetectorBlock(metal(1f, 1f)) }.pickaxe()
    val COMMUNICATIONS_DISH = block("communications_dish", metal(1f, 1.5f).noOcclusion(), Tab.MACHINES).pickaxe()
    val TELEMETRY_UNIT = block("telemetry_unit", Tab.MACHINES) { host.bisquit.space.utility.TelemetryBlock(metal(1f, 1.5f)) }.pickaxe()
    val DISPLAY_SCREEN = block("display_screen", Tab.MACHINES) {
        host.bisquit.space.display.DisplayBlock(Properties.of().strength(0.1f, 1.5f).sound(SoundType.GLASS).noOcclusion())
>>>>>>> t3/display-screen-feature
    }
    val SPIN_THRUSTER = spaceBlock("spin_thruster", Tab.MACHINES) {
        SpinThrusterBlock(Properties.of().strength(0.1f, 1.5f).sound(SoundType.METAL).noOcclusion())
    }
    val NASA_WORKBENCH = spaceBlock("nasa_workbench", Tab.MACHINES) { host.bisquit.space.crafting.WorkbenchBlock(metal(2.5f, 2.5f).noOcclusion(), compact = false) }.pickaxe()
    val MAGNETIC_CRAFTING_TABLE = spaceBlock("magnetic_crafting_table", Tab.MACHINES) { host.bisquit.space.utility.MagneticCraftingBlock(metal(0.6f, 1.5f)) }.pickaxe()
    val FLUID_TANK = spaceBlock("fluid_tank", Tab.MACHINES) {
        host.bisquit.space.fluid.tank.FluidTankBlock(Properties.of().strength(3f, 4.8f).sound(SoundType.GLASS).noOcclusion())
    }
    val LANDING_PAD = spaceBlock("landing_pad", Tab.MACHINES) { host.bisquit.space.rocket.LandingPadBlock(host.bisquit.space.rocket.PadKind.STANDARD, metal(1f, 6f)) }.pickaxe()
    val BUGGY_FUELING_PAD = spaceBlock("buggy_fueling_pad", Tab.MACHINES) {
        host.bisquit.space.vehicle.BuggyFuelingPad(metal(1f, 6f))
    }.pickaxe()
    val AIR_LOCK_FRAME = spaceBlock("air_lock_frame", Tab.MACHINES) { host.bisquit.space.oxygen.AirLockFrameBlock(metal(1f, 1.5f)) }.pickaxe()
    val AIR_LOCK_CONTROLLER = spaceBlock("air_lock_controller", Tab.MACHINES) { host.bisquit.space.oxygen.AirLockControllerBlock(metal(1f, 1.5f)) }.pickaxe()
    val EMERGENCY_POST = spaceBlock("emergency_post", Tab.MACHINES) { host.bisquit.space.utility.EmergencyPostBlock(metal(4f, 42f).lightLevel { 15 }.noOcclusion()) }.pickaxe()
    val HYDRAULIC_PLATFORM = spaceBlock("hydraulic_platform", Tab.MACHINES) { host.bisquit.space.utility.HydraulicPlatformBlock(metal(1f, 6f).noOcclusion()) }.pickaxe()
    val ARC_LAMP = spaceBlock("arc_lamp", Tab.MACHINES) {
        host.bisquit.space.utility.ArcLampBlock(Properties.of().strength(0.1f, 1.5f).sound(SoundType.METAL).lightLevel { if (it.getValue(host.bisquit.space.utility.ArcLampBlock.POWERED)) 0 else 13 }.noOcclusion())
    }

    val ALUMINUM_WIRE = spaceBlock("aluminum_wire", Tab.MACHINES) { WireBlock(WireTier.ALUMINUM, false, wire()) }
    val HEAVY_ALUMINUM_WIRE = spaceBlock("heavy_aluminum_wire", Tab.MACHINES) { WireBlock(WireTier.HEAVY, false, wire()) }
    val SWITCHABLE_ALUMINUM_WIRE = spaceBlock("switchable_aluminum_wire", Tab.MACHINES) { WireBlock(WireTier.ALUMINUM, true, wire()) }
    val SWITCHABLE_HEAVY_ALUMINUM_WIRE = spaceBlock("switchable_heavy_aluminum_wire", Tab.MACHINES) { WireBlock(WireTier.HEAVY, true, wire()) }
    val FLUID_PIPE = spaceBlock("fluid_pipe", Tab.MACHINES) { host.bisquit.space.fluid.pipe.FluidPipeBlock(fluidPipe()) }

    val SEALABLE_ALUMINUM_WIRE = spaceBlock("sealable_aluminum_wire", sealable(), Tab.MACHINES)
    val SEALABLE_HEAVY_ALUMINUM_WIRE = spaceBlock("sealable_heavy_aluminum_wire", sealable(), Tab.MACHINES)
    val SEALABLE_FLUID_PIPE = spaceBlock("sealable_fluid_pipe", Tab.MACHINES) { host.bisquit.space.fluid.pipe.FluidPipeBlock(sealable(), enclosed = true) }
}
