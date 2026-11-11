package host.bisquit.space.content.core.blocks

import host.bisquit.space.core.block.FacingBlock
import host.bisquit.space.core.registry.ContentModule
import host.bisquit.space.core.registry.Tab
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
object CoreMachines : ContentModule("core_machines") {
    private fun machine(id: String, properties: Properties = machine()) = block(id, Tab.MACHINES) { FacingBlock(properties) }.pickaxe()

    val COAL_GENERATOR = machine("coal_generator")
    val COMPRESSOR = machine("compressor")
    val ENERGY_STORAGE_MODULE = machine("energy_storage_module")
    val ELECTRIC_FURNACE = machine("electric_furnace")
    val ENERGY_STORAGE_CLUSTER = machine("energy_storage_cluster")
    val ELECTRIC_ARC_FURNACE = machine("electric_arc_furnace")
    val ELECTRIC_COMPRESSOR = machine("electric_compressor")
    val CIRCUIT_FABRICATOR = machine("circuit_fabricator")
    val OXYGEN_STORAGE_MODULE = machine("oxygen_storage_module")
    val DECONSTRUCTOR = machine("deconstructor")
    val CHROMATIC_APPLICATOR = machine("chromatic_applicator")
    val ADVANCED_COMPRESSOR = machine("advanced_compressor")

    val OXYGEN_DISTRIBUTOR = machine("oxygen_distributor", metal(1f, 1.5f).noOcclusion())
    val OXYGEN_COLLECTOR = machine("oxygen_collector", metal(1f, 1.5f))
    val OXYGEN_COMPRESSOR = machine("oxygen_compressor", metal(1f, 1.5f))
    val OXYGEN_DECOMPRESSOR = machine("oxygen_decompressor", metal(1f, 1.5f))
    val OXYGEN_SEALER = machine("oxygen_sealer", metal(1f, 1.5f))
    val REFINERY = machine("refinery", metal(1f, 1.5f))
    val FUEL_LOADER = machine("fuel_loader", metal(1f, 1.5f))
    val CARGO_LOADER = machine("cargo_loader", metal(1f, 1.5f))
    val CARGO_UNLOADER = machine("cargo_unloader", metal(1f, 1.5f))
    val BASIC_SOLAR_PANEL = machine("basic_solar_panel", metal(1f, 1.5f).noOcclusion())
    val ADVANCED_SOLAR_PANEL = machine("advanced_solar_panel", metal(1f, 1.5f).noOcclusion())
    val COMPACT_NASA_WORKBENCH = machine("compact_nasa_workbench", metal(2.5f, 2.5f).noOcclusion())

    val PARACHEST = block("parachest", Tab.MACHINES) {
        ShapedFacingBlock(
            Properties.of().mapColor(MapColor.WOOD).strength(3f).sound(SoundType.WOOD).noOcclusion(),
            horizontalShapes(1.0, 0.0, 1.0, 15.0, 14.0, 15.0),
            facesAway = true,
        )
    }.axe()
    val TIER_1_TREASURE_CHEST = block("tier_1_treasure_chest", Tab.MACHINES) {
        ShapedFacingBlock(rock(100000f, 100000f).noOcclusion(), horizontalShapes(1.0, 0.0, 1.0, 15.0, 14.0, 15.0), facesAway = true)
    }.pickaxe()

    val OXYGEN_DETECTOR = block("oxygen_detector", Tab.MACHINES) { OxygenDetectorBlock(metal(1f, 1f)) }.pickaxe()
    val COMMUNICATIONS_DISH = block("communications_dish", metal(1f, 1.5f).noOcclusion(), Tab.MACHINES).pickaxe()
    val TELEMETRY_UNIT = block("telemetry_unit", metal(1f, 1.5f), Tab.MACHINES).pickaxe()
    val DISPLAY_SCREEN = block("display_screen", Tab.MACHINES) {
        ScreenBlock(Properties.of().strength(0.1f, 1.5f).sound(SoundType.GLASS).noOcclusion())
    }
    val SPIN_THRUSTER = block("spin_thruster", Tab.MACHINES) {
        SpinThrusterBlock(Properties.of().strength(0.1f, 1.5f).sound(SoundType.METAL).noOcclusion())
    }
    val NASA_WORKBENCH = block("nasa_workbench", metal(2.5f, 2.5f).noOcclusion(), Tab.MACHINES).pickaxe()
    val MAGNETIC_CRAFTING_TABLE = block("magnetic_crafting_table", Tab.MACHINES) { OmniFacingBlock(metal(0.6f, 1.5f)) }.pickaxe()
    val FLUID_TANK = block("fluid_tank", Tab.MACHINES) {
        host.bisquit.space.fluid.tank.FluidTankBlock(Properties.of().strength(3f, 4.8f).sound(SoundType.GLASS).noOcclusion())
    }
    val LANDING_PAD = block("landing_pad", Tab.MACHINES) { ShapedBlock(metal(1f, 6f), Block.box(0.0, 0.0, 0.0, 16.0, 3.0, 16.0)) }.pickaxe()
    val BUGGY_FUELING_PAD = block("buggy_fueling_pad", Tab.MACHINES) {
        ShapedBlock(metal(1f, 6f), Block.box(0.0, 0.0, 0.0, 16.0, 3.0, 16.0))
    }.pickaxe()
    val AIR_LOCK_FRAME = block("air_lock_frame", metal(1f, 1.5f), Tab.MACHINES).pickaxe()
    val AIR_LOCK_CONTROLLER = block("air_lock_controller", metal(1f, 1.5f), Tab.MACHINES).pickaxe()
    val EMERGENCY_POST = block("emergency_post", Tab.MACHINES) { EmergencyPostBlock(metal(4f, 42f).lightLevel { 15 }.noOcclusion()) }.pickaxe()
    val HYDRAULIC_PLATFORM = block("hydraulic_platform", Tab.MACHINES) { PlatformBlock(metal(1f, 6f).noOcclusion()) }.pickaxe()
    val ARC_LAMP = block("arc_lamp", Tab.MACHINES) {
        ArcLampBlock(Properties.of().strength(0.1f, 1.5f).sound(SoundType.METAL).lightLevel { 13 }.noOcclusion())
    }

    val ALUMINUM_WIRE = block("aluminum_wire", Tab.MACHINES) { ConduitBlock("energy", 0.12f, wire()) }
    val HEAVY_ALUMINUM_WIRE = block("heavy_aluminum_wire", Tab.MACHINES) { ConduitBlock("energy", 0.2f, wire()) }
    val SWITCHABLE_ALUMINUM_WIRE = block("switchable_aluminum_wire", Tab.MACHINES) { ConduitBlock("energy", 0.12f, wire()) }
    val SWITCHABLE_HEAVY_ALUMINUM_WIRE = block("switchable_heavy_aluminum_wire", Tab.MACHINES) { ConduitBlock("energy", 0.2f, wire()) }
    val FLUID_PIPE = block("fluid_pipe", Tab.MACHINES) { host.bisquit.space.fluid.pipe.FluidPipeBlock(fluidPipe()) }

    val SEALABLE_ALUMINUM_WIRE = block("sealable_aluminum_wire", sealable(), Tab.MACHINES)
    val SEALABLE_HEAVY_ALUMINUM_WIRE = block("sealable_heavy_aluminum_wire", sealable(), Tab.MACHINES)
    val SEALABLE_FLUID_PIPE = block("sealable_fluid_pipe", Tab.MACHINES) { host.bisquit.space.fluid.pipe.FluidPipeBlock(sealable(), enclosed = true) }
}
