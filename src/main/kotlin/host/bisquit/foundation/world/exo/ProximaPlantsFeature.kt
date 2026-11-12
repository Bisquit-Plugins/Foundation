package host.bisquit.foundation.world.exo

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.util.RandomSource
import net.minecraft.world.level.WorldGenLevel
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.levelgen.Heightmap
import net.minecraft.world.level.levelgen.feature.Feature
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration

internal enum class ProximaPlants(val id: String) { ROCKY("rocky"), BURNT("burnt"), ICE("ice"), SURFACE("surface") }

internal fun surface(level: WorldGenLevel, random: RandomSource, origin: BlockPos, offset: Int = 8, spread: Int = 16): BlockPos {
    val x = origin.x + random.nextInt(spread) + offset
    val z = origin.z + random.nextInt(spread) + offset
    return BlockPos(x, level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z), z)
}

internal fun flatGround(level: WorldGenLevel, pos: BlockPos, log: String? = null, water: Boolean = false): Boolean {
    var valid = true
    for (ground in BlockPos.betweenClosed(pos.offset(-3, -1, -3), pos.offset(3, -1, 3))) {
        val block = level.getBlockState(ground)
        if (block.isAir || log != null && block.`is`(exoState(log).block)) valid = water && block.`is`(Blocks.WATER)
    }
    return valid
}

/** The active anonymous Proxima biomes and the shared beach, mountain, ice and ocean decorator. */
internal class ProximaPlantsFeature(private val kind: ProximaPlants) : Feature<VegetationConfig>(VegetationConfig.CODEC) {
    override fun place(context: FeaturePlaceContext<VegetationConfig>): Boolean {
        val level = context.level()
        val random = context.random()
        val origin = context.origin()
        val attempts = context.config()
        when (kind) {
            ProximaPlants.ROCKY -> {
                repeat(attempts["grass"]) {
                    val pos = surface(level, random, origin)
                    if (level.onSoil(pos, setOf("proxima_b_rocky_surface"))) {
                        level.setBlock(pos.below(), exoState("proxima_b_surface"), 3)
                        level.setBlock(pos, exoState("proxima_b_tallgrass"), 3)
                    }
                }
                if (random.nextInt(attempts["mushroom_chance"]) == 0) {
                    val pos = surface(level, random, origin)
                    if (level.onSoil(pos, setOf("proxima_b_rocky_surface"))) ExoWorlds.mushroom.place(NoneFeatureConfiguration.INSTANCE, level,
                        context.chunkGenerator(), random, pos)
                }
            }
            ProximaPlants.BURNT -> {
                repeat(attempts["trees"]) {
                    val pos = surface(level, random, origin)
                    if (flatGround(level, pos) && level.onSoil(pos, setOf("proxima_b_grass"))) {
                        val tree = if (random.nextInt(2) == 0) ExoWorlds.burntTree else ExoWorlds.burntTree2
                        tree.grow(level, random, pos, random.nextInt(3))
                    }
                }
                repeat(attempts["grass"]) {
                    val pos = surface(level, random, origin)
                    if (level.onSoil(pos, setOf("proxima_b_grass"))) level.setBlock(pos, exoState("proxima_b_tallgrass_2"), 3)
                }
                if (random.nextInt(attempts["curved_log_chance"]) == 0) {
                    var pos = surface(level, random, origin)
                    if (level.onSoil(pos, setOf("proxima_b_grass"))) {
                        var y = 0
                        while (y < 6 + random.nextInt(5)) {
                            val shift = random.nextInt(100)
                            if (shift > 20) pos = pos.east()
                            if (shift > 50) pos = pos.east(-1).west()
                            level.setBlock(pos.above(y), exoState("proxima_b_log_1"), 3)
                            y++
                        }
                    }
                }
                repeat(attempts["crooked_logs"]) {
                    var pos = surface(level, random, origin)
                    if (level.onSoil(pos, setOf("proxima_b_grass"))) {
                        var y = 0
                        while (y < 6 + random.nextInt(5)) {
                            if (y % 3 == 0) pos = pos.relative(HORIZONTAL[random.nextInt(4)])
                            level.setBlock(pos.above(y), exoState("proxima_b_log_1"), 3)
                            y++
                        }
                    }
                }
            }
            ProximaPlants.ICE, ProximaPlants.SURFACE -> {
                val first = surface(level, random, origin)
                if (kind == ProximaPlants.ICE) repeat(attempts["trees"]) { attempt ->
                    val pos = if (attempt == 0) first else surface(level, random, origin)
                    if (flatGround(level, pos) && level.onSoil(pos, setOf("proxima_b_ice_surface"))) ExoWorlds.iceTree.grow(level, random, pos,
                        random.nextInt(3))
                }
                repeat(attempts["dead_bushes"]) {
                    val pos = surface(level, random, origin)
                    if (level.onSoil(pos, setOf("proxima_b_surface"))) level.setBlock(pos, Blocks.DEAD_BUSH.defaultBlockState(), 3)
                }
                val x = origin.x + random.nextInt(16) + 8
                val z = origin.z + random.nextInt(16) + 8
                if (random.nextInt(attempts["oil_chance"]) == 0) {
                    val y = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z) - 20 - random.nextInt(25)
                    oilPool(level, random, BlockPos(origin.x, y, origin.z))
                }
            }
        }
        return true
    }

    private companion object {
        val HORIZONTAL = listOf(Direction.SOUTH, Direction.WEST, Direction.NORTH, Direction.EAST)
    }
}
