package host.bisquit.foundation.world.engine

import host.bisquit.foundation.world.asteroids.AsteroidFields
import host.bisquit.foundation.world.asteroids.AsteroidTerrain
import host.bisquit.foundation.world.terrain.ChunkContext
import host.bisquit.foundation.world.terrain.Primer as TerrainPrimer
import host.bisquit.foundation.world.terrain.SurfaceWorlds
import host.bisquit.foundation.world.terrain.TerrainGenerator
import host.bisquit.foundation.world.terrain.ZoomedBiomeSource
import net.minecraft.core.registries.Registries
import net.minecraft.gametest.framework.GameTestHelper
import java.nio.file.Path
import kotlin.io.path.bufferedWriter
import kotlin.io.path.createDirectories

/** Opt-in numeric sampling of the actual height/density functions, without server chunk generation. */
internal object TerrainParity {
    private const val SEED = 20261111L
    private val places = listOf(0 to 0, 10000 to -7000, -30000 to 45000)

    fun write(helper: GameTestHelper) {
        val destination = System.getProperty("foundation.terrainParity") ?: return
        val selected = System.getProperty("foundation.terrainParity.bodies")?.split(',')?.toSet()
        val output = Path.of(destination).toAbsolutePath().apply { parent.createDirectories() }
        val registries = helper.level.registryAccess()
        output.bufferedWriter().use { writer ->
            writer.appendLine("body,x,z,height,stone,fluid,biome,radius,center_y,raw_height")
            val planets = registries.registryOrThrow(WorldEngine.PLANETS)
            for (entry in planets.entrySet().sortedBy { it.key.identifier().path }) {
                val name = entry.key.identifier().path
                if (selected != null && name !in selected) continue
                val planet = entry.value
                val terrain = PlanetTerrain(planet, SEED)
                val bare = PlanetTerrain(planet.copy(caves = null, ravines = null, caverns = null,
                    biomes = planet.biomes.map { it.copy(layers = emptyList()) }), SEED)
                for ((cx, cz) in places) {
                    val heights = terrain.heightsInRegion(cx - 128, cz - 128, 256, 256, 4)
                    val primers = mutableMapOf<Pair<Int, Int>, Primer>()
                    for (i in heights.indices) {
                        val x = cx - 128 + i / 64 * 4
                        val z = cz - 128 + i % 64 * 4
                        val primer = primers.getOrPut((x shr 4) to (z shr 4)) { bare.generate(x shr 4, z shr 4) }
                        val stone = (255 downTo 0).firstOrNull { primer[x and 15, it, z and 15] == planet.stone } ?: -1
                        val top = (255 downTo 0).firstOrNull { !primer[x and 15, it, z and 15].isAir } ?: 0
                        val fluid = !primer[x and 15, top, z and 15].fluidState.isEmpty
                        val biome = terrain.biomeAt(x, z).biome.unwrapKey().orElseThrow().identifier().path
                        writer.appendLine("$name,$x,$z,${primer.surface(x and 15, z and 15)},$stone,$fluid,$biome,,,${heights[i].coerceIn(1, 255)}")
                    }
                }
                writer.flush()
                println("Terrain parity sampled $name")
            }
            val terrains = registries.registryOrThrow(SurfaceWorlds.TERRAIN)
            for (entry in terrains.entrySet().sortedBy { it.key.identifier().path }) {
                val name = entry.key.identifier().path
                if (selected != null && name !in selected) continue
                val terrain = entry.value
                val zooms = if (name in setOf("pluto", "miranda")) 5 else 4
                val biomeRegistry = registries.registryOrThrow(Registries.BIOME)
                val layout = ZoomedBiomeSource(terrain.biomes.map { biomeRegistry.getHolderOrThrow(it.biome) }, zooms)
                val shape = terrain.shape.filler(SEED)
                val bare = TerrainGenerator(terrain, SEED, { x, z -> layout.biomeAtBlock(SEED, x, z) }) { x, z -> layout.biomeAt(SEED, x, z) }
                for ((cx, cz) in places) {
                    for (chunkX in (cx - 128 shr 4)..(cx + 127 shr 4)) for (chunkZ in (cz - 128 shr 4)..(cz + 127 shr 4)) {
                        val chunk = ChunkContext(chunkX, chunkZ, { x, z -> terrain.palette(layout.biomeAtBlock(SEED, x, z)) }) { x,
                            z -> terrain.palette(layout.biomeAt(SEED, x, z)) }
                        val primer = TerrainPrimer()
                        shape.fill(chunk, primer)
                        val shaped = bare.shape(chunkX, chunkZ)
                        for (lx in 0..15) for (lz in 0..15) {
                            val x = chunkX * 16 + lx
                            val z = chunkZ * 16 + lz
                            if (x !in cx - 128 until cx + 128 || z !in cz - 128 until cz + 128 || (x - cx) % 4 != 0 || (z - cz) % 4 != 0) continue
                            val stone = (255 downTo 0).firstOrNull { !shaped[lx, it, lz].isAir && shaped[lx, it, lz].fluidState.isEmpty } ?: -1
                            val top = shaped.height(lx, lz) - 1
                            val fluid = top >= 0 && !shaped[lx, top, lz].fluidState.isEmpty
                            val biome = layout.biomeAtBlock(SEED, x, z).unwrapKey().orElseThrow().identifier().path
                            writer.appendLine("$name,$x,$z,$stone,$stone,$fluid,$biome,,,${primer.height(lx, lz) - 1}")
                        }
                    }
                }
                writer.flush()
                println("Terrain parity sampled $name")
            }
            val fields = registries.registryOrThrow(AsteroidFields.FIELDS)
            for (entry in fields.entrySet().sortedBy { it.key.identifier().path }) {
                val name = entry.key.identifier().path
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
