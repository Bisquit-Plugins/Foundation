package host.bisquit.foundation.world.exo

import host.bisquit.foundation.content.gs.exo.ReedsBlock
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.util.RandomSource
import net.minecraft.world.level.WorldGenLevel
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.DoublePlantBlock
import net.minecraft.world.level.block.VineBlock
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf
import net.minecraft.world.level.levelgen.Heightmap
import net.minecraft.world.level.levelgen.feature.Feature
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration

internal enum class BarnardaPlants(val id: String) {
    OCEAN("ocean"), PLAINS("plains"), FOREST("forest"), RIVER("river"), SWAMP("swamp"),
    JUNGLE("jungle"), MOUNTAIN("mountain"), DESERT("desert"),
}

/** The per-biome decorators of Barnarda C, in their original placement and random-call order. */
internal class BarnardaPlantsFeature(private val kind: BarnardaPlants) : Feature<VegetationConfig>(VegetationConfig.CODEC) {
    override fun place(context: FeaturePlaceContext<VegetationConfig>): Boolean {
        val level = context.level()
        val random = context.random()
        val origin = context.origin()
        val attempts = context.config()
        val grass = setOf("barnarda_c_grass")
        fun plant(name: String) {
            val pos = surface(level, random, origin)
            if (level.onSoil(pos, grass)) level.setBlock(pos, exoState(name), 3)
        }
        fun forestTree(pos: BlockPos) {
            val tree = if (random.nextInt(2) == 0) ExoWorlds.forest else ExoWorlds.forest2
            tree.grow(level, random, pos, random.nextInt(3))
        }
        when (kind) {
            BarnardaPlants.PLAINS -> {
                lake(level, random, origin, Blocks.WATER.defaultBlockState(), attempts["water_lake_chance"])
                repeat(attempts["grass"]) { plant("barnarda_c_tall_grass") }
                if (random.nextInt(attempts["tree_chance"]) == 0) {
                    val pos = surface(level, random, origin)
                    if (flatGround(level, pos, "barnarda_c_test_glow_log") && level.onSoil(pos, grass)) forestTree(pos)
                }
            }
            BarnardaPlants.FOREST -> {
                lake(level, random, origin, Blocks.WATER.defaultBlockState(), attempts["water_lake_chance"])
                lake(level, random, origin, Blocks.LAVA.defaultBlockState(), attempts["lava_lake_chance"])
                repeat(attempts["grass"]) { plant("barnarda_c_tall_grass") }
                if (random.nextInt(attempts["hopper_chance"]) == 0) plant("barnarda_c_hopper_flower")
                repeat(attempts["trees"]) {
                    val pos = surface(level, random, origin)
                    if (flatGround(level, pos, "barnarda_c_test_log", true) && pos.y > 50 && level.onSoil(pos, grass)) forestTree(pos)
                }
                hangingPlants(level, random, origin, attempts["hanging_plants"])
                repeat(attempts["light_balls"]) {
                    val pos = surface(level, random, origin)
                    if (nearWater(level, pos) && level.onSoil(pos, grass + "barnarda_c_dirt")) level.setBlock(pos, exoState("barnarda_c_light_balls"), 3)
                }
            }
            BarnardaPlants.OCEAN, BarnardaPlants.RIVER, BarnardaPlants.SWAMP -> {
                surface(level, random, origin)
                val clayRadius = random.nextInt(5) + 3
                if (random.nextInt(attempts["clay_chance"]) == 0) {
                    val pos = surface(level, random, origin, spread = 8)
                    circle(level, random, pos.below(), Blocks.CLAY.defaultBlockState(), exoState("barnarda_c_dirt"), clayRadius)
                }
                val gravelRadius = random.nextInt(if (kind == BarnardaPlants.OCEAN) 16 else 8) + 5
                if (random.nextInt(attempts["gravel_chance"]) == 0) {
                    val pos = surface(level, random, origin, spread = 8)
                    circle(level, random, pos.below(), Blocks.GRAVEL.defaultBlockState(), exoState("barnarda_c_dirt"), gravelRadius)
                }
                if (kind == BarnardaPlants.RIVER) {
                    val sandRadius = random.nextInt(8) + 5
                    if (random.nextInt(attempts["sand_chance"]) == 0) {
                        val pos = surface(level, random, origin, spread = 8)
                        if (pos.y < 67) circle(level, random, pos.below(), exoState("barnarda_c_sand"), exoState("barnarda_c_grass"), sandRadius)
                    }
                }
                if (kind == BarnardaPlants.SWAMP) swamp(context)
            }
            BarnardaPlants.JUNGLE -> jungle(context)
            BarnardaPlants.MOUNTAIN -> {
                surface(level, random, origin)
                if (random.nextInt(attempts["water_chance"]) == 0) {
                    val pos = surface(level, random, origin)
                    if (pos.y > 120 && pos.y < 125) level.setBlock(pos, Blocks.WATER.defaultBlockState(), 3)
                }
                var last = origin
                repeat(attempts["grass"]) {
                    last = surface(level, random, origin)
                    if (level.onSoil(last, grass)) level.setBlock(last, exoState("barnarda_c_tall_grass"), 3)
                }
                if (random.nextInt(attempts["tree_chance"]) == 0 && level.onSoil(last, grass)) {
                    val pos = surface(level, random, origin)
                    ExoWorlds.smallTree.grow(level, random, pos, random.nextInt(3))
                }
            }
            BarnardaPlants.DESERT -> {
                repeat(attempts["patches"]) {
                    val pos = surface(level, random, origin)
                    val cactus = exoState("barnarda_c_cactus")
                    val nearbyCactus = BlockPos.betweenClosed(pos.offset(-2, -2, -2), pos.offset(2, 2, 2)).any { level.getBlockState(it) == cactus }
                    val clear = BlockPos.betweenClosed(pos.offset(-2, 0, -2), pos.offset(2, 0, 2)).all { level.isEmptyBlock(it) }
                    if (!nearbyCactus && clear && level.onSoil(pos, setOf("barnarda_c_sand"))) {
                        if (random.nextInt(2) == 0) {
                            var size = 0
                            while (size < 1 + random.nextInt(3)) {
                                level.setBlock(pos.above(size), cactus, 3)
                                size++
                            }
                        } else {
                            val flower = exoState("barnarda_c_desert_flower")
                            level.setBlock(pos, flower.setValue(DoublePlantBlock.HALF, DoubleBlockHalf.LOWER), 2)
                            if (random.nextInt(3) == 0) level.setBlock(pos.above(), flower.setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER), 2)
                        }
                    }
                }
            }
        }
        return true
    }

    private fun swamp(context: FeaturePlaceContext<VegetationConfig>) {
        val level = context.level()
        val random = context.random()
        val origin = context.origin()
        repeat(context.config()["trees"]) {
            var pos = surface(level, random, origin)
            val valid = flatGround(level, pos, "barnarda_c_test_log", true)
            while (pos.y > level.minBuildHeight && !level.getBlockState(pos).isCollisionShapeFullBlock(level, pos)) pos = pos.below()
            if (valid && level.onSoil(pos, barnardaSoil)) {
                val tree = if (random.nextInt(2) == 0) ExoWorlds.swampTree else ExoWorlds.swampTree2
                tree.grow(level, random, pos, random.nextInt(3))
            }
        }
        for (x in 0 until 16) for (z in 0 until 16) {
            val wx = origin.x + x + 8
            val wz = origin.z + z + 8
            val pos = BlockPos(wx, level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, wx, wz) - 1, wz)
            if (level.getBlockState(pos).`is`(Blocks.WATER) && random.nextInt(2) == 0) level.setBlock(pos.above(), exoState("barnarda_c_water_grass"), 3)
        }
        repeat(context.config()["shore_plants"]) {
            val pos = surface(level, random, origin)
            if (nearWater(level, pos) && level.onSoil(pos, setOf("barnarda_c_grass", "barnarda_c_dirt"))) {
                if (random.nextInt(context.config()["reeds_chance"]) == 0) {
                    var size = 0
                    while (size < 2 + random.nextInt(2)) {
                        level.setBlock(pos.above(size), exoState("barnarda_c_reeds").setValue(ReedsBlock.FRUITS, !random.nextBoolean()), 3)
                        size++
                    }
                } else level.setBlock(pos, exoState("barnarda_c_light_balls"), 3)
            }
        }
    }

    private fun jungle(context: FeaturePlaceContext<VegetationConfig>) {
        val level = context.level()
        val random = context.random()
        val origin = context.origin()
        surface(level, random, origin)
        val attempts = context.config()
        repeat(attempts["trees"]) {
            val pos = surface(level, random, origin, offset = 0)
            if (!level.isEmptyBlock(pos.below()) && pos.y >= 64) ExoWorlds.jungleTree.place(NoneFeatureConfiguration.INSTANCE, level,
                context.chunkGenerator(), random, pos)
        }
        repeat(attempts["bushes"]) {
            val pos = surface(level, random, origin)
            ExoWorlds.jungleBush.place(NoneFeatureConfiguration.INSTANCE, level, context.chunkGenerator(), random, pos)
        }
        repeat(attempts["small_trees"]) {
            val pos = surface(level, random, origin, offset = 12)
            if (level.onSoil(pos, setOf("barnarda_c_grass"))) ExoWorlds.smallTree.grow(level, random, pos, random.nextInt(3))
        }
        repeat(attempts["grass"]) {
            val pos = surface(level, random, origin)
            if (level.onSoil(pos, setOf("barnarda_c_grass"))) level.setBlock(pos, exoState("barnarda_c_tall_grass"), 3)
        }
        if (random.nextInt(100) < attempts["glow_chance_percent"]) repeat(attempts["glow_plants"]) {
            val pos = surface(level, random, origin)
            if (level.onSoil(pos, setOf("barnarda_c_grass"))) level.setBlock(pos, exoState("barnarda_c_glow_plant_${random.nextInt(4) + 1}"), 3)
        }
        hangingPlants(level, random, origin, attempts["hanging_plants"])
        repeat(attempts["glowing_logs"]) {
            val x = origin.x + random.nextInt(16) + 8
            val z = origin.z + random.nextInt(16) + 8
            val pos = BlockPos(x, 64 + random.nextInt(50), z)
            if (level.getBlockState(pos) == exoState("barnarda_c_test_log")) level.setBlock(pos, exoState("barnarda_c_test_glow_log"), 3)
        }
        val leaves = exoState("barnarda_c_leaves")
        val log = exoState("barnarda_c_test_log")
        repeat(attempts["vines"]) {
            for (y in 40 until 150) {
                val x = origin.x + random.nextInt(16) + 8
                val z = origin.z + random.nextInt(16) + 8
                val pos = BlockPos(x, y, z)
                for (direction in VINE_SIDES) {
                    val support = level.getBlockState(pos.relative(direction))
                    if (support == leaves || support == log) {
                        var size = 0
                        while (size < random.nextInt(15) + 5) {
                            if (!level.isEmptyBlock(pos.below(size))) break
                            val property = when (direction) {
                                Direction.WEST -> VineBlock.WEST
                                Direction.EAST -> VineBlock.EAST
                                Direction.NORTH -> VineBlock.NORTH
                                else -> VineBlock.SOUTH
                            }
                            level.setBlock(pos.below(size), Blocks.VINE.defaultBlockState().setValue(property, true), 3)
                            size++
                        }
                    }
                }
            }
        }
    }
}

private val VINE_SIDES = listOf(Direction.WEST, Direction.EAST, Direction.NORTH, Direction.SOUTH)

private fun hangingPlants(level: WorldGenLevel, random: RandomSource, origin: BlockPos, attempts: Int) {
    val leaves = exoState("barnarda_c_leaves")
    repeat(attempts) {
        for (y in 40 until 150) {
            val x = origin.x + random.nextInt(16) + 8
            val z = origin.z + random.nextInt(16) + 8
            val pos = BlockPos(x, y, z)
            if (level.getBlockState(pos.above()) == leaves && level.isEmptyBlock(pos.below())) level.setBlock(pos, exoState("barnarda_c_leaves_balls"), 3)
        }
    }
}

private fun nearWater(level: WorldGenLevel, pos: BlockPos) =
    BlockPos.betweenClosed(pos.offset(-2, -2, -2), pos.offset(2, 2, 2)).any { level.getBlockState(it).`is`(Blocks.WATER) }
