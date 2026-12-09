package host.bisquit.foundation.world.terrain

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.Feature
import host.bisquit.foundation.world.terrain.test.SurfaceTerrainTests
import host.bisquit.foundation.world.test.WorldgenParityTests
import net.minecraft.core.Registry
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceKey
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.registries.NewDatapackRegistryEvent
import net.neoforged.neoforge.registries.DeferredRegister

/**
 * Dimensions with Galacticraft-style terrain: the Moon, Venus and the GalaxySpace bodies that did not use World
 * Engine. Each body is a [Terrain] entry, a dimension using [SurfaceChunkGenerator], and vanilla biome and feature JSON.
 */
object SurfaceWorlds : Feature {
    val TERRAIN: ResourceKey<Registry<Terrain>> = ResourceKey.createRegistryKey(Foundation.id("surface_terrain"))

    private val generators = DeferredRegister.create(Registries.CHUNK_GENERATOR, Foundation.ID)
    private val biomeSources = DeferredRegister.create(Registries.BIOME_SOURCE, Foundation.ID)
    private val features = DeferredRegister.create(Registries.FEATURE_TYPE, Foundation.ID)

    override fun register(modBus: IEventBus) {
        generators.register("surface_terrain") { -> SurfaceChunkGenerator.CODEC }
        biomeSources.register("zoomed_biomes") { -> ZoomedBiomeSource.CODEC }
        features.register("vapor_pool") { -> VaporPoolFeature.CODEC }
        features.register("lava_vent") { -> LavaVentFeature.CODEC }
        features.register("clump_ore") { -> OreVeinFeature.Shape.CLUMP.codec }
        features.register("vein_ore") { -> OreVeinFeature.Shape.VEIN.codec }
        features.register("overworld_ore") { -> OreVeinFeature.Shape.OVERWORLD.codec }
        features.register("nickel_deposit") { -> NickelDepositFeature.CODEC }
        features.register("oil_deposit") { -> OilDepositFeature.CODEC }
        features.register("surface_lake") { -> SurfaceLakeFeature.Kind.SURFACE.codec }
        features.register("io_surface_lake") { -> SurfaceLakeFeature.Kind.IO.codec }
        listOf(generators, biomeSources, features).forEach { it.register(modBus) }
        modBus.addListener { event: NewDatapackRegistryEvent -> event.worldRegistry(TERRAIN, Terrain.CODEC) }
    }

    override val gameTests = listOf(SurfaceTerrainTests::class.java, WorldgenParityTests::class.java)
}
