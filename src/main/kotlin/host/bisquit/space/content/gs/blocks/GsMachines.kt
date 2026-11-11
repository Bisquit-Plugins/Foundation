package host.bisquit.space.content.gs.blocks

import host.bisquit.space.core.block.FacingBlock
import host.bisquit.space.core.registry.BlockEntry
import host.bisquit.space.core.registry.ContentModule
import host.bisquit.space.core.registry.Drops
import host.bisquit.space.core.registry.Tab
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.SoundType
import net.minecraft.world.level.block.state.BlockBehaviour.Properties
import net.minecraft.world.level.material.MapColor
import net.minecraft.world.level.storage.loot.LootPool
import net.minecraft.world.level.storage.loot.LootTable
import net.minecraft.world.level.storage.loot.entries.LootItem
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction
import net.minecraft.world.level.storage.loot.predicates.ExplosionCondition
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue
import net.neoforged.neoforge.client.model.generators.BlockStateProvider
import net.neoforged.neoforge.client.model.generators.ItemModelProvider
import net.neoforged.neoforge.client.model.generators.ConfiguredModel

/** GalaxySpace machines, generators, storage clusters, pads and the advanced landing pad. */
object GsMachines : ContentModule("gs_machines") {
    private fun machine() = Properties.of().mapColor(MapColor.METAL).strength(1f, 1.5f).sound(SoundType.METAL)
    private fun metal() = Properties.of().mapColor(MapColor.METAL).sound(SoundType.METAL).requiresCorrectToolForDrops()

    private val facingMachines = mutableListOf<BlockEntry<FacingBlock>>()

    /** A machine that faces the player. [opaque] false for machines whose renderer draws something above the block. */
    private fun facing(id: String, opaque: Boolean = true) =
        block(id, Tab.MACHINES) { FacingBlock(if (opaque) machine() else machine().noOcclusion()) }.pickaxe().also { facingMachines += it }

    val ASSEMBLY_MACHINE = block<FacingBlock>("assembly_machine", Tab.MACHINES) { host.bisquit.space.machine.MachineBlock(machine(), host.bisquit.space.gsmachine.GsProcessing.ASSEMBLER) }.pickaxe().also { facingMachines += it }
    val ADVANCED_CIRCUIT_FABRICATOR = facing("advanced_circuit_fabricator")
    val FUEL_GENERATOR = facing("fuel_generator")
    val GAS_GENERATOR = facing("gas_generator")
    val WIND_GENERATOR = facing("wind_generator", opaque = false)
    val ADVANCED_WIND_GENERATOR = facing("advanced_wind_generator", opaque = false)
    val SOLAR_WIND_PANEL = facing("solar_wind_panel", opaque = false)
    val MODERN_SOLAR_PANEL = facing("modern_solar_panel", opaque = false)
    val UNIVERSAL_RECYCLER = block<FacingBlock>("universal_recycler", Tab.MACHINES) { host.bisquit.space.machine.MachineBlock(machine(), host.bisquit.space.gsmachine.GsProcessing.RECYCLER) }.pickaxe().also { facingMachines += it }
    val ROCKET_ASSEMBLER = block<FacingBlock>("rocket_assembler", Tab.MACHINES) { host.bisquit.space.machine.MachineBlock(machine(), host.bisquit.space.gsmachine.GsProcessing.ROCKET) }.pickaxe().also { facingMachines += it }
    val LIQUID_EXTRACTOR = facing("liquid_extractor")
    val LIQUID_SEPARATOR = facing("liquid_separator")
    val GAS_COLLECTOR = facing("gas_collector")
    val GAS_BURNER = facing("gas_burner")
    val HYDROPONIC_BASE = block<FacingBlock>("hydroponic_base", Tab.MACHINES) { host.bisquit.space.machine.MachineBlock(machine(), host.bisquit.space.gsmachine.GsHydroponics.BASE) }.pickaxe().also { facingMachines += it }
    val RADIATION_STABILISER = block<FacingBlock>("radiation_stabiliser", Tab.MACHINES) { host.bisquit.space.machine.MachineBlock(machine(), host.bisquit.space.gsmachine.GsAreas.RADIATION) }.pickaxe().also { facingMachines += it }
    val MODIFICATION_TABLE = block<FacingBlock>("modification_table", Tab.MACHINES) { host.bisquit.space.machine.MachineBlock(machine(), host.bisquit.space.gsmachine.GsModification.TABLE) }.pickaxe().also { facingMachines += it }
    val PANEL_CONTROLLER = facing("panel_controller")
    val PLANET_SHIELD = block<FacingBlock>("planet_shield", Tab.MACHINES) { host.bisquit.space.machine.MachineBlock(machine(), host.bisquit.space.gsmachine.GsAreas.SHIELD) }.pickaxe().also { facingMachines += it }

    val HYDROPONIC_FARM = block("hydroponic_farm", Tab.MACHINES) { host.bisquit.space.gsmachine.HydroponicFarmBlock(machine().noOcclusion()) }.pickaxe()

    val MODERN_STORAGE_MODULE = block("modern_storage_module", Tab.MACHINES) { host.bisquit.space.gsmachine.ModernStorageBlock(machine()) }.pickaxe()
    val ADVANCED_OXYGEN_STORAGE_MODULE = block("advanced_oxygen_storage_module", Tab.MACHINES) { StorageModuleBlock(machine()) }.pickaxe()

    val GRAVITATION_MODULE = block("gravitation_module", Tab.MACHINES) { host.bisquit.space.gsmachine.GsPadBlock(machine(), host.bisquit.space.gsmachine.GsAreas.GRAVITY) }.pickaxe()
    val ENERGY_PAD = block("energy_pad", Tab.MACHINES) { host.bisquit.space.gsmachine.GsPadBlock(machine(), host.bisquit.space.gsmachine.GsUtility.PAD) }.pickaxe()

    val SINGLE_SOLAR_PANEL = block("single_solar_panel", Tab.MACHINES) { SlabShapedBlock(metal().strength(2f), 4.0) }.pickaxe()
    val MODERN_SINGLE_SOLAR_PANEL = block("modern_single_solar_panel", Tab.MACHINES) { SlabShapedBlock(metal().strength(2f), 4.0) }.pickaxe()

    val ADVANCED_LANDING_PAD = block("advanced_landing_pad", Tab.MACHINES) { SlabShapedBlock(metal().strength(1f, 6f), 3.0) }.pickaxe()

    /** The assembled 5x5 pad's center. Breaking it gives back all 25 pads. */
    val ADVANCED_LANDING_PAD_FULL = block("advanced_landing_pad_full", tab = null, blockItem = null) {
        SlabShapedBlock(metal().mapColor(MapColor.STONE).strength(1f, 6f), 3.0)
    }.pickaxe().drops(Drops.Custom {
        LootTable.lootTable().withPool(
            LootPool.lootPool().setRolls(ConstantValue.exactly(1f)).`when`(ExplosionCondition.survivesExplosion())
                .add(LootItem.lootTableItem(ADVANCED_LANDING_PAD).apply(SetItemCountFunction.setCount(ConstantValue.exactly(25f)))),
        )
    })

    val ADVANCED_LANDING_PAD_PART = block("advanced_landing_pad_part", tab = null, blockItem = null) {
        LandingPadPartBlock(Properties.of().mapColor(MapColor.METAL).strength(1f, 3_600_000f).sound(SoundType.METAL))
    }.pickaxe().dropsNothing()

    override fun blockStates(provider: BlockStateProvider): Unit = with(provider) {
        fun model(name: String) = models().getExistingFile(modLoc("block/$name"))

        facingMachines.forEach { horizontalBlock(it.get(), model(it.id.path)) }
        listOf(HYDROPONIC_FARM, SINGLE_SOLAR_PANEL, MODERN_SINGLE_SOLAR_PANEL, ADVANCED_LANDING_PAD, ADVANCED_LANDING_PAD_FULL)
            .forEach { simpleBlock(it.get(), model(it.id.path)) }

        listOf(GRAVITATION_MODULE, ENERGY_PAD).forEach { pad ->
            val off = model(pad.id.path)
            val on = model("${pad.id.path}_on")
            getVariantBuilder(pad.get()).forAllStates { arrayOf(ConfiguredModel(if (it.getValue(ActivePadBlock.ACTIVE)) on else off)) }
        }

        mapOf(MODERN_STORAGE_MODULE to "module_t3", ADVANCED_OXYGEN_STORAGE_MODULE to "oxmodule_t2").forEach { (module, texture) ->
            val id = module.id.path
            val levels = (0..16).map { fill ->
                val front = modLoc("block/overworld/storage_module/${texture}_$fill")
                models().withExistingParent("${id}_$fill", modLoc("block/${id}_base")).texture("north", front).texture("south", front)
            }
            horizontalBlock(module.get()) { levels[it.getValue(StorageModuleBlock.FILL)] }
        }

        val inner = model("advanced_landing_pad")
        val edge = model("advanced_landing_pad_part_edge")
        getVariantBuilder(ADVANCED_LANDING_PAD_PART.get()).forAllStates { arrayOf(ConfiguredModel(if (it.getValue(LandingPadPartBlock.EDGE)) edge else inner)) }
    }

    override fun itemModels(provider: ItemModelProvider) {
        val full = setOf<BlockEntry<*>>(MODERN_STORAGE_MODULE, ADVANCED_OXYGEN_STORAGE_MODULE)
        blocks.filter { it.item != null }.forEach { entry ->
            val id = entry.id.path
            provider.withExistingParent(id, provider.modLoc(if (entry in full) "block/${id}_16" else "block/$id"))
        }
    }
}
