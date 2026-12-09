package host.bisquit.foundation.world.engine

import net.minecraft.core.registries.BuiltInRegistries
import host.bisquit.foundation.world.terrain.LegacyMath
import net.minecraft.util.Mth
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.FallingBlock
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.content.mars.CavernousVineBlock
import java.util.Random
import kotlin.math.max
import kotlin.math.min

/**
 * Cuts one chunk's [primer]: World Engine's caves and ravines, Galacticraft's craters and Mars caverns.
 * Each feature is seeded from the world seed and the chunk it starts in, so features spanning several
 * chunks are cut consistently in each of them.
 */
internal class Carver(private val primer: Primer, private val chunkX: Int, private val chunkZ: Int, private val seed: Long) {
    private val minX = chunkX * 16
    private val minZ = chunkZ * 16
    private val centerX = minX + 8.0
    private val centerZ = minZ + 8.0

    fun caves(caves: Carving) = forEachSourceChunk(caves.range) { cx, cz, rand ->
        var count = rand.nextInt(rand.nextInt(rand.nextInt(caves.frequency) + 1) + 1)
        if (rand.nextInt(7) != 0) count = 0
        repeat(count) {
            val x = cx * 16.0 + rand.nextInt(16)
            val y = rand.nextInt(rand.nextInt(caves.maxY) + 16).toDouble()
            val z = cz * 16.0 + rand.nextInt(16)
            var tunnels = 1
            if (rand.nextInt(4) == 0) {
                cave(caves, rand.nextLong(), x, y, z, 1f + rand.nextFloat() * 6f, 0f, 0f, -1, -1, 0.5)
                tunnels += rand.nextInt(4)
            }
            repeat(tunnels) {
                val yaw = rand.nextFloat() * 2f * PI
                val pitch = (rand.nextFloat() - 0.5f) * 0.25f
                var width = rand.nextFloat() * 2f + rand.nextFloat()
                if (rand.nextInt(10) == 0) width *= rand.nextFloat() * rand.nextFloat() * 3f + 1f
                cave(caves, rand.nextLong(), x, y, z, width, yaw, pitch, 0, 0, 1.0)
            }
        }
    }

    fun ravines(ravines: Carving) = forEachSourceChunk(ravines.range) { cx, cz, rand ->
        if (rand.nextInt(50) == 0) {
            val x = cx * 16.0 + rand.nextInt(16)
            val y = rand.nextInt(rand.nextInt(40) + 8) + 20.0
            val z = cz * 16.0 + rand.nextInt(16)
            val yaw = rand.nextFloat() * 2f * PI
            val pitch = (rand.nextFloat() - 0.5f) * 0.25f
            val width = (rand.nextFloat() * 2f + rand.nextFloat()) * 2f
            ravine(ravines, rand.nextLong(), x, y, z, width, yaw, pitch)
        }
    }

    fun caverns(caverns: Caverns) = forEachSourceChunk(CAVERN_RANGE) { cx, cz, rand ->
        if (rand.nextInt(caverns.rarity) == 0) cavern(caverns, cx * 16.0 + rand.nextInt(16), cz * 16.0 + rand.nextInt(16), rand)
    }

    /** Bowls of radius 23 to 44 and up to 6 deep, from every centre close enough to reach this chunk. */
    fun craters(rarity: Int, noise: CraterNoise) {
        val reach = MAX_CRATER_RADIUS - 1
        for (wx in minX - reach..minX + 15 + reach) for (wz in minZ - reach..minZ + 15 + reach) {
            if (noise.hit(wx, wz, rarity)) {
                val random = Random((wx + wz * 5000).toLong())
                val size = CRATER_SIZES[random.nextInt(CRATER_SIZES.size)].let { random.nextInt(it.last - it.first) + it.first + 15 }
                crater(wx, wz, size)
            }
        }
    }

    private inline fun forEachSourceChunk(range: Int, action: (cx: Int, cz: Int, rand: Random) -> Unit) {
        val rand = Random(seed)
        val a = rand.nextLong()
        val b = rand.nextLong()
        for (cx in chunkX - range..chunkX + range) for (cz in chunkZ - range..chunkZ + range) {
            rand.setSeed(cx * a xor cz * b xor seed)
            action(cx, cz, rand)
        }
    }

    private fun cave(
        caves: Carving, seed: Long, startX: Double, startY: Double, startZ: Double,
        width: Float, startYaw: Float, startPitch: Float, startStep: Int, endStep: Int, heightRatio: Double,
    ) {
        var x = startX
        var y = startY
        var z = startZ
        var yaw = startYaw
        var pitch = startPitch
        var yawChange = 0f
        var pitchChange = 0f
        val r = Random(seed)
        val length = if (endStep > 0) endStep else (caves.range * 16 - 16).let { it - r.nextInt(it / 4) }
        val room = startStep == -1
        var step = if (room) length / 2 else startStep
        val branch = r.nextInt(length / 2) + length / 4
        val steep = r.nextInt(6) == 0
        while (step < length) {
            val radius = 1.5 + LegacyMath.sin(step * PI / length).toDouble() * width
            val vRadius = radius * heightRatio
            val cosPitch = LegacyMath.cos(pitch)
            x += LegacyMath.cos(yaw).toDouble() * cosPitch
            y += LegacyMath.sin(pitch)
            z += LegacyMath.sin(yaw).toDouble() * cosPitch
            pitch *= if (steep) 0.92f else 0.7f
            pitch += pitchChange * 0.1f
            yaw += yawChange * 0.1f
            pitchChange *= 0.9f
            yawChange *= 0.75f
            pitchChange += (r.nextFloat() - r.nextFloat()) * r.nextFloat() * 2f
            yawChange += (r.nextFloat() - r.nextFloat()) * r.nextFloat() * 4f
            if (!room && step == branch && width > 1f) {
                cave(caves, r.nextLong(), x, y, z, r.nextFloat() * 0.5f + 0.5f, yaw - PI / 2, pitch / 3f, step, length, 1.0)
                cave(caves, r.nextLong(), x, y, z, r.nextFloat() * 0.5f + 0.5f, yaw + PI / 2, pitch / 3f, step, length, 1.0)
                return
            }
            if (room || r.nextInt(4) != 0) {
                if (outOfReach(x, z, length - step, width)) return
                if (near(x, z, radius)) {
                    carve(caves, x, y, z, radius, vRadius) { dx, dy, dz, _ -> dy > -0.7 && dx * dx + dy * dy + dz * dz < 1.0 }
                    if (room) return
                }
            }
            step++
        }
    }

    private fun ravine(ravines: Carving, seed: Long, startX: Double, startY: Double, startZ: Double, width: Float, startYaw: Float, startPitch: Float) {
        var x = startX
        var y = startY
        var z = startZ
        var yaw = startYaw
        var pitch = startPitch
        var yawChange = 0f
        var pitchChange = 0f
        val r = Random(seed)
        val length = (ravines.range * 16 - 16).let { it - r.nextInt(it / 4) }
        val stretch = FloatArray(Primer.HEIGHT)
        var factor = 1f
        for (k in stretch.indices) {
            if (k == 0 || r.nextInt(3) == 0) factor = 1f + r.nextFloat() * r.nextFloat()
            stretch[k] = factor * factor
        }
        for (step in 0 until length) {
            var radius = 1.5 + LegacyMath.sin(step * PI / length).toDouble() * width
            var vRadius = radius * 3.0
            radius *= r.nextFloat() * 0.25 + 0.75
            vRadius *= r.nextFloat() * 0.25 + 0.75
            val cosPitch = LegacyMath.cos(pitch)
            x += LegacyMath.cos(yaw).toDouble() * cosPitch
            y += LegacyMath.sin(pitch)
            z += LegacyMath.sin(yaw).toDouble() * cosPitch
            pitch *= 0.7f
            pitch += pitchChange * 0.05f
            yaw += yawChange * 0.05f
            pitchChange *= 0.8f
            yawChange *= 0.5f
            pitchChange += (r.nextFloat() - r.nextFloat()) * r.nextFloat() * 2f
            yawChange += (r.nextFloat() - r.nextFloat()) * r.nextFloat() * 4f
            if (r.nextInt(4) != 0) {
                if (outOfReach(x, z, length - step, width)) return
                if (near(x, z, radius)) carve(ravines, x, y, z, radius, vRadius) { dx, dy, dz, by -> (dx * dx + dz * dz) * stretch[by] + dy * dy / 6.0 < 1.0 }
            }
        }
    }

    private fun outOfReach(x: Double, z: Double, stepsLeft: Int, width: Float): Boolean {
        val dx = x - centerX
        val dz = z - centerZ
        val reach = width + 18.0
        return dx * dx + dz * dz - stepsLeft.toDouble() * stepsLeft > reach * reach
    }

    private fun near(x: Double, z: Double, radius: Double) =
        x >= centerX - 16 - radius * 2 && z >= centerZ - 16 - radius * 2 && x <= centerX + 16 + radius * 2 && z <= centerZ + 16 + radius * 2

    /** Digs the blocks of this chunk within [radius] of a tunnel point that [inside] accepts, unless the tunnel would breach liquid. */
    private inline fun carve(carving: Carving, x: Double, y: Double, z: Double, radius: Double, vRadius: Double, inside: (dx: Double, dy: Double,
        dz: Double, by: Int) -> Boolean) {
        val x0 = max(Mth.floor(x - radius) - minX - 1, 0)
        val x1 = min(Mth.floor(x + radius) - minX + 1, 16)
        val y0 = max(Mth.floor(y - vRadius) - 1, carving.minY)
        val y1 = min(Mth.floor(y + vRadius) + 1, 248)
        val z0 = max(Mth.floor(z - radius) - minZ - 1, 0)
        val z1 = min(Mth.floor(z + radius) - minZ + 1, 16)
        if (!carving.ignoreLiquid && touchesLiquid(x0, x1, y0, y1, z0, z1)) return
        for (bx in x0 until x1) {
            val dx = (bx + minX + 0.5 - x) / radius
            for (bz in z0 until z1) {
                val dz = (bz + minZ + 0.5 - z) / radius
                if (dx * dx + dz * dz >= 1.0) continue
                for (by in y1 - 1 downTo y0) {
                    if (inside(dx, (by + 0.5 - y) / vRadius, dz, by)) dig(carving, bx, by, bz)
                }
            }
        }
    }

    /** Checks the shell of the box (and its top and bottom faces) for liquid. */
    private fun touchesLiquid(x0: Int, x1: Int, y0: Int, y1: Int, z0: Int, z1: Int): Boolean {
        for (bx in x0 until x1) for (bz in z0 until z1) {
            var by = y1 + 1
            while (by >= y0 - 1) {
                if (by in 0 until Primer.HEIGHT) {
                    if (!primer[bx, by, bz].fluidState.isEmpty) return true
                    if (by != y0 - 1 && bx != x0 && bx != x1 - 1 && bz != z0 && bz != z1 - 1) by = y0
                }
                by--
            }
        }
        return false
    }

    private fun dig(carving: Carving, x: Int, y: Int, z: Int) {
        val block = primer[x, y, z].block
        if (block is FallingBlock && primer[x, y + 1, z].block is FallingBlock) return
        if (block in carving.replace) primer[x, y, z] = carving.lava?.takeIf { y <= carving.lavaLevel } ?: carving.fill
    }

    private fun cavern(caverns: Caverns, x: Double, z: Double, random: Random) {
        val y = caverns.y.toDouble()
        val y0 = max(Mth.floor(y - caverns.height) - 1, 1)
        val y1 = min(Mth.floor(y + caverns.height) + 1, Primer.HEIGHT)
        for (bx in 0 until 16) {
            val dx = (bx + minX + 0.5 - x) / caverns.radius
            for (bz in 0 until 16) {
                val dz = (bz + minZ + 0.5 - z) / caverns.radius
                if (dx * dx + dz * dz >= 1.0) continue
                for (by in y0 until y1) {
                    val dy = (by + 0.5 - y) / caverns.height
                    if (dy > -0.7 && dx * dx + dy * dy + dz * dz < 1.0 && primer[bx, by, bz].block in caverns.replace) primer[bx, by, bz] = AIR
                }
                for (by in y1 - 1 downTo y0) {
                    val dy = (by + 0.5 - y) / caverns.height
                    if (dy <= -0.7 || dx * dx + dy * dy + dz * dz >= 1.0 || !primer[bx, by, bz].isAir) continue
                    if (primer[bx, by + 1, bz].block in caverns.replace && random.nextInt(200) == 0) {
                        val vine = BuiltInRegistries.BLOCK.getValue(Foundation.id("mars_cavernous_vine")).defaultBlockState()
                        var length = 0
                        while (by - length > 0 && primer[bx, by - length, bz].isAir) {
                            primer[bx, by - length, bz] = vine.setValue(CavernousVineBlock.SEGMENT, length % 3)
                            length++
                        }
                    } else if (primer[bx, by - 1, bz].block in caverns.replace && random.nextInt(200) == 0) {
                        primer[bx, by, bz] = BuiltInRegistries.BLOCK.getValue(Foundation.id("bacterial_sludge")).defaultBlockState()
                    }
                }
            }
        }
    }

    private fun crater(craterX: Int, craterZ: Int, size: Int) {
        for (x in 0 until 16) for (z in 0 until 16) {
            val dx = (craterX - (minX + x)).toDouble()
            val dz = (craterZ - (minZ + z)).toDouble()
            if (dx * dx + dz * dz >= size * size) continue
            val distance = (dx / size) * (dx / size) + (dz / size) * (dz / size)
            val depth = 5 - distance * distance * 6
            var removed = 0
            for (y in 180 downTo 51) {
                if (removed > depth) break
                val state = primer[x, y, z]
                if (!state.isAir && state.fluidState.isEmpty) {
                    primer[x, y, z] = AIR
                    removed++
                }
            }
        }
    }

    private companion object {
        val PI = Math.PI.toFloat()
        const val CAVERN_RANGE = 8
        val AIR = Blocks.AIR.defaultBlockState()

        /** Galacticraft's crater size classes, repeated by weight. */
        val CRATER_SIZES = List(14) { 8..12 } + List(8) { 13..17 } + List(2) { 18..25 } + List(1) { 26..30 }
        val MAX_CRATER_RADIUS = CRATER_SIZES.maxOf { it.last } + 14
    }
}
