package host.bisquit.foundation.world.exo

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.Feature
import host.bisquit.foundation.world.exo.test.ExoTerrainGameTests
import host.bisquit.foundation.world.exo.test.ExoVegetationGameTests
import net.minecraft.core.registries.Registries
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.registries.DeferredRegister

/** The exoplanet dimensions (Proxima b, Barnarda C and C1, Tau Ceti f) and their trees and other vegetation features. */
object ExoWorlds : Feature {
    override val gameTests: List<Class<*>> get() = listOf(ExoTerrainGameTests::class.java, ExoVegetationGameTests::class.java)
    private val features = DeferredRegister.create(Registries.FEATURE_TYPE, Foundation.ID)

    internal val forest = MatrixTreeFeature(TreeMatrices.FOREST, "barnarda_c_test_log", "barnarda_c_leaves", barnardaSoil)
    internal val forest2 = MatrixTreeFeature(TreeMatrices.FOREST_2, "barnarda_c_test_log", "barnarda_c_leaves", barnardaSoil)
    internal val smallTree = MatrixTreeFeature(TreeMatrices.SMALL, "barnarda_c_test_log", "barnarda_c_leaves", barnardaSoil, small = true)
    internal val swampTree = MatrixTreeFeature(TreeMatrices.SWAMP, "barnarda_c_test_log", "barnarda_c_leaves", barnardaSoil)
    internal val swampTree2 = MatrixTreeFeature(TreeMatrices.SWAMP_2, "barnarda_c_test_log", "barnarda_c_leaves", barnardaSoil)
    internal val burntTree = MatrixTreeFeature(TreeMatrices.BIG_JUNGLE, "proxima_b_log_1", null, setOf("proxima_b_grass"), jungle = true)
    internal val burntTree2 = MatrixTreeFeature(TreeMatrices.BIG_JUNGLE_2, "proxima_b_log_1", null, setOf("proxima_b_grass"), jungle = true)
    internal val iceTree = MatrixTreeFeature(TreeMatrices.BIG_JUNGLE, "proxima_b_log_2", null, setOf("proxima_b_ice_surface"), jungle = true)
    internal val jungleTree = JungleTreeFeature()
    internal val jungleBush = JungleBushFeature()
    internal val mushroom = MushroomFeature()
    internal val dripstone = IcyDripstoneFeature()

    override fun register(modBus: IEventBus) {
        mapOf(
            "barnarda_c_forest_tree" to forest, "barnarda_c_forest_tree_2" to forest2,
            "barnarda_c_small_tree" to smallTree, "barnarda_c_swamp_tree" to swampTree,
            "barnarda_c_swamp_tree_2" to swampTree2, "barnarda_c_jungle_tree" to jungleTree,
            "barnarda_c_jungle_bush" to jungleBush, "barnarda_c_violet_tree" to VioletTreeFeature(),
            "proxima_b_burnt_tree" to burntTree, "proxima_b_burnt_tree_2" to burntTree2,
            "proxima_b_ice_tree" to iceTree, "proxima_b_frozen_tree" to FrozenTreeFeature(),
            "proxima_b_mushroom" to mushroom, "barnarda_c1_icy_dripstone" to dripstone,
        ).forEach { (name, feature) -> features.register(name) { -> feature.codec() } }
        ProximaPlantsFeature.CODECS.forEach { (kind, codec) -> features.register("proxima_b_${kind.id}_plants") { -> codec } }
        BarnardaPlantsFeature.CODECS.forEach { (kind, codec) -> features.register("barnarda_c_${kind.id}_plants") { -> codec } }
        C1PlantsFeature.CODECS.forEach { (kind, codec) -> features.register("barnarda_c1_${kind.id}_plants") { -> codec } }
        TauCetiPlantsFeature.CODECS.forEach { (kind, codec) -> features.register("tauceti_f_${kind.id}_plants") { -> codec } }
        features.register("barnarda_c_mountain_snow") { -> MountainSnowFeature().codec() }
        features.register(modBus)
    }
}
