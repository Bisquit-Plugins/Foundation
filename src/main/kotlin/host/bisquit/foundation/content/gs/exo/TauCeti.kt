package host.bisquit.foundation.content.gs.exo

import host.bisquit.foundation.core.registry.BlockEntry
import host.bisquit.foundation.core.registry.ContentModule
import net.minecraft.world.level.block.SoundType
import net.minecraft.world.level.block.state.BlockBehaviour.Properties
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.material.MapColor

/** Tau Ceti system: the ocean planet Tau Ceti F. */
object TauCeti : ContentModule("gs_exo_tau_ceti") {
    val DIRT = block("tauceti_f_dirt", groundProperties(0.2f)).shovel()
    val GRASS = block("tauceti_f_grass", Properties.of().mapColor(MapColor.GRASS).strength(0f).sound(SoundType.GRAVEL)).shovel()
    val STONE = block("tauceti_f_stone", rockProperties(0f)).pickaxe()

    private val seabed = soilOf(GRASS, DIRT, STONE)
    private val algaeStem: Soil = { seabed(it) || it.`is`(ALGAE_BASE.get()) || it.`is`(ALGAE.get()) }

    val RED_ALGAE = waterPlant("red_algae")
    val ALGAE_BASE: BlockEntry<WaterPlantBlock> = waterPlant("algae_base")
    val ALGAE: BlockEntry<WaterPlantBlock> = waterPlant("algae", algaeStem)
    val ALGAE_TOP = waterPlant("algae_top", algaeStem)
    val SLIME_ALGAE_BASE: BlockEntry<WaterPlantBlock> = waterPlant("slime_algae_base")
    val SLIME_ALGAE_TOP = waterPlant("slime_algae_top") { seabed(it) || it.`is`(SLIME_ALGAE_BASE.get()) }
    val THICK_ALGAE = waterPlant("thick_algae")
    val SMALL_KELP = waterPlant("small_kelp")

    val CORALS = listOf("brain", "bubble", "fire", "horn", "tube").flatMap { listOf(waterPlant("${it}_coral"), waterPlant("${it}_coral_fan")) } +
        waterPlant("sponge_coral")

    private fun waterPlant(name: String, soil: (BlockState) -> Boolean = seabed) =
        block("tauceti_f_$name") { WaterPlantBlock(soil, plantProperties()) }.dropsNothing()
}
