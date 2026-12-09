package host.bisquit.foundation.world.terrain

import net.minecraft.util.Mth
import java.util.Random

/**
 * Winding tunnels and rooms started in chunks up to [RANGE] away, carving
 * only the blocks [Caves] names. Tube systems are Venus's lava tubes: thin, without rooms, filled with fluid.
 */
class CaveCarver(private val caves: Caves, private val worldSeed: Long) {
    fun carve(chunkX: Int, chunkZ: Int, primer: Primer) {
        val random = Random(worldSeed)
        val xFactor = random.nextLong()
        val zFactor = random.nextLong()
        val target = Target(chunkX, chunkZ, primer)
        for (sourceX in chunkX - RANGE..chunkX + RANGE) for (sourceZ in chunkZ - RANGE..chunkZ + RANGE) {
            random.setSeed((sourceX * xFactor) xor (sourceZ * zFactor) xor worldSeed)
            startSystems(random, sourceX, sourceZ, target)
        }
    }

    private class Target(val chunkX: Int, val chunkZ: Int, val primer: Primer)

    private fun startSystems(random: Random, sourceX: Int, sourceZ: Int, target: Target) {
        var count = random.nextInt(random.nextInt(random.nextInt(40) + 1) + 1)
        if (random.nextInt(caves.rarity) != 0) count = 0
        repeat(count) {
            val x = (sourceX * 16 + random.nextInt(16)).toDouble()
            val y = random.nextInt(random.nextInt(120) + 8).toDouble()
            val z = (sourceZ * 16 + random.nextInt(16)).toDouble()
            if (caves.tube != null) {
                val yaw = random.nextFloat() * TWO_PI
                val pitch = (random.nextFloat() - 0.5f) * 2f / 8f
                tunnel(random.nextLong(), target, x, y, z, 1f, yaw, pitch, 0, 0, 1.0)
                return@repeat
            }
            var tunnels = 1
            if (random.nextInt(4) == 0) {
                tunnel(random.nextLong(), target, x, y, z, 1f + random.nextFloat() * 6f, 0f, 0f, -1, -1, 0.5)
                tunnels += random.nextInt(4)
            }
            repeat(tunnels) {
                val yaw = random.nextFloat() * TWO_PI
                val pitch = (random.nextFloat() - 0.5f) * 2f / 8f
                var width = random.nextFloat() * 2f + random.nextFloat()
                if (random.nextInt(10) == 0) width *= random.nextFloat() * random.nextFloat() * 3f + 1f
                tunnel(random.nextLong(), target, x, y, z, width, yaw, pitch, 0, 0, 1.0)
            }
        }
    }

    private fun tunnel(
        seed: Long, target: Target, startX: Double, startY: Double, startZ: Double,
        width: Float, startYaw: Float, startPitch: Float, startStep: Int, startEnd: Int, yScale: Double,
    ) {
        val centerX = target.chunkX * 16 + 8.0
        val centerZ = target.chunkZ * 16 + 8.0
        var x = startX
        var y = startY
        var z = startZ
        var yaw = startYaw
        var pitch = startPitch
        var yawChange = 0f
        var pitchChange = 0f
        val random = Random(seed)
        var end = startEnd
        if (end <= 0) {
            val longest = RANGE * 16 - 16
            end = longest - random.nextInt(longest / 4)
        }
        var step = startStep
        val room = step == -1
        if (room) step = end / 2
        val branchAt = random.nextInt(end / 2) + end / 4
        val steep = random.nextInt(6) == 0
        val baseRadius = if (caves.tube != null) 0.5 else 1.5
        while (step < end) {
            val radius = baseRadius + LegacyMath.sin(step * 3.14f / end) * width
            val radiusY = radius * yScale
            val cosPitch = LegacyMath.cos(pitch)
            x += LegacyMath.cos(yaw) * cosPitch
            y += LegacyMath.sin(pitch)
            z += LegacyMath.sin(yaw) * cosPitch
            pitch *= if (steep) 0.92f else 0.7f
            pitch += pitchChange * 0.1f
            yaw += yawChange * 0.1f
            pitchChange *= 0.9f
            yawChange *= 0.75f
            pitchChange += (random.nextFloat() - random.nextFloat()) * random.nextFloat() * 2f
            yawChange += (random.nextFloat() - random.nextFloat()) * random.nextFloat() * 4f
            if (!room && step == branchAt && width > 1f && end > 0) {
                tunnel(random.nextLong(), target, x, y, z, random.nextFloat() * 0.5f + 0.5f, yaw - 3.14f / 2f, pitch / 3f, step, end, 1.0)
                tunnel(random.nextLong(), target, x, y, z, random.nextFloat() * 0.5f + 0.5f, yaw + 3.14f / 2f, pitch / 3f, step, end, 1.0)
                return
            }
            if (room || random.nextInt(4) != 0) {
                val dx = x - centerX
                val dz = z - centerZ
                val remaining = (end - step).toDouble()
                val reach = width + 2.0 + 16.0
                if (dx * dx + dz * dz - remaining * remaining > reach * reach) return
                val margin = 16.0 + radius * 2
                if (x >= centerX - margin && z >= centerZ - margin && x <= centerX + margin && z <= centerZ + margin) {
                    carveEllipsoid(target, random, x, y, z, radius, radiusY)
                    if (room) break
                }
            }
            step++
        }
    }

    private fun carveEllipsoid(target: Target, random: Random, x: Double, y: Double, z: Double, radius: Double, radiusY: Double) {
        val originX = target.chunkX * 16
        val originZ = target.chunkZ * 16
        val minX = (Mth.floor(x - radius) - originX - 1).coerceAtLeast(0)
        val maxX = (Mth.floor(x + radius) - originX + 1).coerceAtMost(16)
        val minY = (Mth.floor(y - radiusY) - 1).coerceAtLeast(1)
        val maxY = (Mth.floor(y + radiusY) + 1).coerceAtMost(if (caves.tube != null) Primer.HEIGHT - 1 else 120)
        val minZ = (Mth.floor(z - radius) - originZ - 1).coerceAtLeast(0)
        val maxZ = (Mth.floor(z + radius) - originZ + 1).coerceAtMost(16)
        for (localY in minY until maxY) {
            val fy = (localY + 0.5 - y) / radiusY
            for (localX in minX until maxX) {
                val fx = (localX + originX + 0.5 - x) / radius
                for (localZ in minZ until maxZ) {
                    val fz = (localZ + originZ + 0.5 - z) / radius
                    if (fx * fx + fz * fz < 1 && fy > -0.7 && fx * fx + fy * fy + fz * fz < 1) carveBlock(target.primer, localX, localY, localZ, random)
                }
            }
        }
    }

    private fun carveBlock(primer: Primer, x: Int, y: Int, z: Int, random: Random) {
        val block = primer[x, y, z].block
        val tube = caves.tube
        when {
            tube != null -> if (block in caves.carve) primer[x, y, z] = if (primer.exposed(x, y, z)) tube.shell else tube.fluid
            block in caves.surface -> if (random.nextInt(BREAK_THROUGH_CHANCE) == 0) primer[x, y, z] = Primer.AIR
            block in caves.carve -> primer[x, y, z] = caves.lavaBelow?.takeIf { y <= it.y }?.state ?: Primer.AIR
        }
    }

    /** Whether a block touches air beside or below it; the chunk edge counts as air. */
    private fun Primer.exposed(x: Int, y: Int, z: Int) =
        x == 0 || x == 15 || z == 0 || z == 15 || y == 0 ||
            get(x, y, z - 1).isAir || get(x, y, z + 1).isAir || get(x + 1, y, z).isAir || get(x - 1, y, z).isAir || get(x, y - 1, z).isAir

    private companion object {
        const val RANGE = 8
        const val BREAK_THROUGH_CHANCE = 25
        const val TWO_PI = 3.14f * 2f
    }
}
