package host.bisquit.space.world.engine

import host.bisquit.space.BisquitSpace
import host.bisquit.space.world.asteroids.AsteroidFields
import host.bisquit.space.world.asteroids.AsteroidTerrain
import host.bisquit.space.world.terrain.ChunkContext
import host.bisquit.space.world.terrain.SurfaceWorlds
import host.bisquit.space.world.terrain.ZoomedBiomeSource
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceKey
import java.nio.file.Path
import kotlin.io.path.bufferedWriter
import kotlin.io.path.createDirectories

/** Opt-in numeric sampling of the actual height/density functions, without server chunk generation. */
internal object TerrainParity {
    private const val SEED = 20261111L
    private val places = listOf(0 to 0, 10000 to -7000, -30000 to 45000)

    fun write(helper: GameTestHelper) {
        val destination = System.getProperty("bisquitspace.terrainParity") ?: return
        val selected = System.getProperty("bisquitspace.terrainParity.bodies")?.split(',')?.toSet()
        val output = Path.of(destination).toAbsolutePath().apply { parent.createDirectories() }
        val registries = helper.level.registryAccess()
        output.bufferedWriter().use { writer ->
            writer.appendLine("body,x,z,height,stone,fluid,biome,radius,center_y")
            val planets = registries.registryOrThrow(WorldEngine.PLANETS)
            for (entry in planets.entrySet().sortedBy { it.key.location().path }) {
                val name = entry.key.location().path
                if (selected != null && name !in selected) continue
                val planet = entry.value
                val terrain = PlanetTerrain(planet, SEED)
                for ((cx, cz) in places) {
                    val heights = terrain.heightsInRegion(cx - 128, cz - 128, 256, 256, 4)
                    for (i in heights.indices) {
                        val x = cx - 128 + i / 64 * 4
                        val z = cz - 128 + i % 64 * 4
                        val stone = heights[i].coerceIn(1, 255)
                        val fluid = planet.sea != null && stone < planet.seaLevel
                        val biome = terrain.biomeAt(x, z).biome.unwrapKey().orElseThrow().location().path
                        writer.appendLine("$name,$x,$z,$stone,$stone,$fluid,$biome,,")
                    }
                }
                writer.flush()
                println("Terrain parity sampled $name")
            }
            val terrains = registries.registryOrThrow(SurfaceWorlds.TERRAIN)
            for (entry in terrains.entrySet().sortedBy { it.key.location().path }) {
                val name = entry.key.location().path
                if (selected != null && name !in selected) continue
                val terrain = entry.value
                val zooms = if (name in setOf("pluto", "miranda")) 5 else 4
                val biomeRegistry = registries.registryOrThrow(Registries.BIOME)
                val layout = ZoomedBiomeSource(terrain.biomes.map { biomeRegistry.getHolderOrThrow(it.biome) }, zooms)
                val shape = terrain.shape.filler(SEED)
                for ((cx, cz) in places) {
                    for (chunkX in (cx - 128 shr 4)..(cx + 127 shr 4)) for (chunkZ in (cz - 128 shr 4)..(cz + 127 shr 4)) {
                        val chunk = ChunkContext(chunkX, chunkZ) { x, z -> terrain.palette(layout.biomeAt(SEED, x, z)) }
                        val primer = host.bisquit.space.world.terrain.Primer()
                        shape.fill(chunk, primer)
                        for (lx in 0..15) for (lz in 0..15) {
                            val x = chunkX * 16 + lx
                            val z = chunkZ * 16 + lz
                            if (x !in cx - 128 until cx + 128 || z !in cz - 128 until cz + 128 || (x - cx) % 4 != 0 || (z - cz) % 4 != 0) continue
                            val stone = primer.height(lx, lz) - 1
                            val fluid = terrain.seaFluid != null && stone < terrain.seaLevel - 1
                            val biome = layout.biomeAt(SEED, x shr 2, z shr 2).unwrapKey().orElseThrow().location().path
                            writer.appendLine("$name,$x,$z,$stone,$stone,$fluid,$biome,,")
                        }
                    }
                }
                writer.flush()
                println("Terrain parity sampled $name")
            }
            val fields = registries.registryOrThrow(AsteroidFields.FIELDS)
            for (entry in fields.entrySet().sortedBy { it.key.location().path }) {
                val name = entry.key.location().path
                if (selected != null && name !in selected) continue
                val terrain = AsteroidTerrain(entry.value, SEED)
                for (cx in -32..31) for (cz in -32..31) {
                    val centers = terrain.centers(cx, cz)
                    writer.appendLine("$name,${cx * 16},${cz * 16},${centers.size},,,chunk,,")
                    for (center in centers) writer.appendLine("$name,${center.position.x},${center.position.z},,,,center,${center.radius},${center.position.y}")
                }
                writer.flush()
                println("Terrain parity sampled $name")
            }
        }
    }
}
