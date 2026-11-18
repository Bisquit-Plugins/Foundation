package host.bisquit.foundation.world.asteroids.test

import com.google.gson.JsonParser
import com.mojang.serialization.JsonOps
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.test.CoreGameTests
import host.bisquit.foundation.world.asteroids.AsteroidField
import host.bisquit.foundation.world.asteroids.AsteroidFieldGenerator
import host.bisquit.foundation.world.asteroids.AsteroidFields
import host.bisquit.foundation.world.asteroids.AsteroidTerrain
import host.bisquit.foundation.world.asteroids.asteroidCentersForChunk
import host.bisquit.foundation.world.asteroids.nearestAsteroid
import net.minecraft.core.BlockPos
import net.minecraft.core.Holder
import net.minecraft.core.registries.Registries
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.resources.RegistryOps
import net.minecraft.resources.ResourceKey
import net.minecraft.world.level.ChunkPos
import net.minecraft.world.level.LevelHeightAccessor
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.chunk.ProtoChunk
import net.minecraft.world.level.chunk.UpgradeData
import net.minecraft.world.level.dimension.LevelStem
import net.minecraft.world.level.levelgen.Heightmap
import net.minecraft.world.level.levelgen.blending.Blender
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate

@GameTestHolder(Foundation.ID)
@PrefixGameTestTemplate(false)
object AsteroidFieldTests {
    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun baseColumnsRefreshAfterReseeding(helper: GameTestHelper) {
        val holder = field(helper, "asteroids")
        val generator = AsteroidFieldGenerator(holder)
        val randomState = helper.level.chunkSource.randomState()
        val chunk = ChunkPos(requireNotNull(nearestAsteroid(SEED, holder.value(), BlockPos(0, 128, 0), 1024)).position)
        for (seed in listOf(SEED, SEED + 1, SEED)) {
            generator.createState(helper.level.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET), randomState, seed)
            val expected = AsteroidTerrain(holder.value(), seed).generate(chunk.x, chunk.z)
            for (dx in 0..1) {
                val x = chunk.minBlockX + dx
                val z = chunk.minBlockZ
                val column = generator.getBaseColumn(x, z, helper.level, randomState)
                helper.assertTrue((0 until 256).all { column.getBlock(it) == expected[x, it, z] },
                    "Reseeding must invalidate every cached asteroid column")
            }
        }
        helper.succeed()
    }

    private const val SEED = 8_675_309L
    private val dimensions = listOf("asteroids", "kuiper_belt")

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 400)
    @JvmStatic
    fun dimensionsDecodeAndGenerateSparseFields(helper: GameTestHelper) {
        val level = helper.level
        val registries = level.registryAccess()
        val ops = RegistryOps.create(JsonOps.INSTANCE, registries)
        dimensions.forEach { name ->
            val json = level.server.resourceManager.getResourceOrThrow(Foundation.id("dimension/$name.json")).openAsReader().use(JsonParser::parseReader)
            val stem = LevelStem.CODEC.parse(ops, json).getOrThrow()
            val generator = stem.generator()
            helper.assertTrue(generator is AsteroidFieldGenerator, "$name has the wrong generator")
            require(generator is AsteroidFieldGenerator)
            helper.assertTrue(generator.field.`is`(Foundation.id(name)), "$name references the wrong field")
            helper.assertTrue(stem.type().`is`(Foundation.id(name)), "$name references the wrong dimension type")
            val type = stem.type().value()
            helper.assertTrue(type.minY() == 0 && type.height() == 256 && type.hasSkyLight() == (name == "asteroids") && type.ambientLight() == 0f,
                "$name has wrong height or lighting")
            generator.validate()
            val field = generator.field.value()
            generator.createState(registries.lookupOrThrow(Registries.STRUCTURE_SET), level.chunkSource.randomState(), SEED)
            val center = requireNotNull(nearestAsteroid(SEED, field, BlockPos(0, 128, 0), 1024))
            val start = ChunkPos(center.position)
            val allowed = field.palette.map { it.block }.toSet()
            var solid = 0
            var unexpected = 0
            for (cx in start.x - 2..start.x + 2) for (cz in start.z - 2..start.z + 2) {
                val chunk = ProtoChunk(ChunkPos(cx, cz), UpgradeData.EMPTY, LevelHeightAccessor.create(0, 256),
                    registries.registryOrThrow(Registries.BIOME), null)
                generator.fillFromNoise(Blender.empty(), level.chunkSource.randomState(), level.structureManager(), chunk).join()
                for (x in 0 until 16) for (z in 0 until 16) for (y in 0 until 256) {
                    val state = chunk.getBlockState(BlockPos(cx * 16 + x, y, cz * 16 + z))
                    if (!state.isAir) solid++
                    if (state.block !in allowed) unexpected++
                }
            }
            helper.assertTrue(solid > 100, "$name's 5 by 5 area contains no asteroid")
            helper.assertTrue(solid < 25 * 16 * 16 * 256 / 4, "$name fills too much of the void: $solid")
            helper.assertTrue(unexpected == 0, "$name generated $unexpected blocks outside its parameter palette")
            val column = generator.getBaseColumn(center.position.x, center.position.z, LevelHeightAccessor.create(0, 256), level.chunkSource.randomState())
            val expected = AsteroidTerrain(field, SEED).generate(start.x, start.z)
            helper.assertTrue((0 until 256).all { column.getBlock(it) == expected[center.position.x, it, center.position.z] },
                "$name base column differs from filled chunk")
            val height = generator.getBaseHeight(center.position.x, center.position.z, Heightmap.Types.WORLD_SURFACE_WG, LevelHeightAccessor.create(0,
                256), level.chunkSource.randomState())
            helper.assertTrue(height == (255 downTo 0).first { !column.getBlock(it).isAir } + 1, "$name base height disagrees with its blocks")
        }
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 400)
    @JvmStatic
    fun bordersAndRepeatedSeedsAgree(helper: GameTestHelper) {
        dimensions.forEach { name ->
            val field = field(helper, name).value()
            val center = requireNotNull(nearestAsteroid(SEED, field, BlockPos(0, 128, 0), 1024))
            val chunk = ChunkPos(center.position)
            val terrain = AsteroidTerrain(field, SEED)
            val first = terrain.generate(chunk.x, chunk.z)
            helper.assertTrue(first.sameBlocks(AsteroidTerrain(field, SEED).generate(chunk.x, chunk.z)), "$name is not repeatable")
            helper.assertTrue(!first.sameBlocks(AsteroidTerrain(field, SEED + 1).generate(chunk.x, chunk.z)), "$name ignores the world seed")
            val borderX = chunk.x * 16
            val borderZ = chunk.z * 16
            val west = terrain.generateRegion(borderX - 16, borderZ - 1, 17, 18)
            val east = AsteroidTerrain(field, SEED).generateRegion(borderX, borderZ - 1, 17, 18)
            var crossing = 0
            for (z in borderZ until borderZ + 16) for (y in 0 until 256) {
                helper.assertTrue(west[borderX, y, z] == east[borderX, y, z], "$name has a seam at $borderX $y $z")
                if (!west[borderX - 1, y, z].isAir && !east[borderX, y, z].isAir) crossing++
            }
            helper.assertTrue(crossing > 10, "$name's tested asteroid does not cross the border")
            val north = terrain.generateRegion(borderX - 1, borderZ - 16, 18, 17)
            val south = AsteroidTerrain(field, SEED).generateRegion(borderX - 1, borderZ, 18, 17)
            for (x in borderX until borderX + 16) for (y in 0 until 256)
                helper.assertTrue(north[x, y, borderZ] == south[x, y, borderZ], "$name has a z border seam")
        }
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 400)
    @JvmStatic
    fun centerQueriesMatchTerrain(helper: GameTestHelper) {
        dimensions.forEach { name ->
            val field = field(helper, name).value()
            val near = requireNotNull(nearestAsteroid(SEED, field, BlockPos(0, 128, 0), 1024))
            val chunk = ChunkPos(near.position)
            val terrain = AsteroidTerrain(field, SEED)
            var checked = 0
            for (cx in chunk.x - 2..chunk.x + 2) for (cz in chunk.z - 2..chunk.z + 2) {
                val centers = asteroidCentersForChunk(SEED, field, ChunkPos(cx, cz))
                helper.assertTrue(centers == terrain.centers(cx, cz), "$name center query disagrees with generator")
                val blocks = terrain.generate(cx, cz)
                centers.forEach { center ->
                    val p = center.position
                    helper.assertTrue(p.x shr 4 == cx && p.z shr 4 == cz, "$name returned another chunk's center")
                    val solid = (p.y - center.radius..p.y + center.radius).count { !blocks[p.x, it, p.z].isAir }
                    helper.assertTrue(solid >= 2, "$name center $p has no asteroid column")
                    helper.assertTrue(nearestAsteroid(SEED, field, p, 0) == center, "$name cannot find its own center at radius zero")
                    helper.assertTrue(nearestAsteroid(SEED, field, p.above(), 0) == null, "$name radius excludes vertical distance incorrectly")
                    checked++
                }
            }
            helper.assertTrue(checked > 0, "$name returned no centers")
        }
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 400)
    @JvmStatic
    fun hollowAsteroidsKeepTheirInteriors(helper: GameTestHelper) {
        dimensions.forEach { name ->
            val original = field(helper, name).value()
            val field = original.copy(geometry = original.geometry.copy(hollowChance = 1, minHollowRadius = 1, minRadius = 20, maxRadius = 25))
            val center = requireNotNull(nearestAsteroid(SEED, field, BlockPos(0, 128, 0), 1024))
            helper.assertTrue(center.hollow, "$name did not select a hollow asteroid")
            val terrain = AsteroidTerrain(field, SEED)
            val volume = terrain.generateRegion(center.position.x - 32, center.position.z - 32, 64, 64)
            val counts = mutableMapOf<BlockState, Int>()
            for (x in volume.minX until volume.maxX) for (z in volume.minZ until volume.maxZ) for (y in 0 until 256) {
                val block = volume[x, y, z]
                if (!block.isAir) counts.merge(block, 1, Int::plus)
            }
            helper.assertTrue((counts[field.interior.dirt] ?: 0) > 100, "$name hollow has no dirt floor")
            helper.assertTrue((counts[field.interior.grass] ?: 0) > 20, "$name hollow has no grass floor")
            helper.assertTrue((counts[field.interior.light] ?: 0) > 0, "$name hollow has no light")
            helper.assertTrue((counts[field.hollowShell.block] ?: 0) > 100, "$name hollow has no ice shell")
            val p = center.position
            helper.assertTrue(volume[p.x, p.y + 4, p.z].isAir, "$name hollow's interior is filled")
            helper.assertTrue(counts.keys.all { state -> state.block in field.palette.map { it.block } }, "$name hollow produced an undeclared block")
        }
        helper.succeed()
    }

    private fun field(helper: GameTestHelper, name: String): Holder.Reference<AsteroidField> =
        helper.level.registryAccess().registryOrThrow(AsteroidFields.FIELDS).getHolderOrThrow(ResourceKey.create(AsteroidFields.FIELDS, Foundation.id(name)))
}
