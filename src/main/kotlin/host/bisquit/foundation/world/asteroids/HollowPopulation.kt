package host.bisquit.foundation.world.asteroids

import net.minecraft.world.level.block.state.BlockState
import host.bisquit.foundation.admin.AdminConfig
import java.util.Random
import kotlin.math.abs

/** The small oak trees, plant patches and ellipsoid lakes used inside hollow asteroids. */
internal class HollowPopulation(private val palette: Interior, private val volume: FieldVolume, private val challengePopulation: Boolean = false) {
    fun populate(x: Int, z: Int, random: Random, floor: (Int, Int) -> Int) {
        val trees = challengePopulation && AdminConfig.challenge(4) || random.nextInt(2) == 0
        if (trees) {
            random.nextInt(3)
            for (attempt in 0 until 5) {
                val px = x + 8 + random.nextInt(16)
                val pz = z + 8 + random.nextInt(16)
                if (tree(px, floor(px, pz), pz, random)) break
            }
        }
        if (!trees || random.nextInt(2) == 0) {
            val px = x + 8 + random.nextInt(16)
            val pz = z + 8 + random.nextInt(16)
            var py = floor(px, pz)
            while (py > 0 && (volume[px, py, pz].isAir || volume[px, py, pz].block == palette.leaves.block)) py--
            plants(px, py, pz, palette.tallGrass, 128, random)
        }
        if (random.nextInt(2) == 0) {
            val px = x + 8 + random.nextInt(16)
            val pz = z + 8 + random.nextInt(16)
            val flower = palette.flowers[random.nextInt(palette.flowers.size)]
            plants(px, floor(px, pz), pz, flower, 64, random)
        }
        if (random.nextInt(2) == 0) {
            val px = x + 8 + random.nextInt(16)
            val pz = z + 8 + random.nextInt(16)
            lake(px, floor(px, pz), pz, palette.lava, random)
        }
        if (random.nextInt(2) == 0) {
            val px = x + 8 + random.nextInt(16)
            val pz = z + 8 + random.nextInt(16)
            lake(px, floor(px, pz), pz, palette.water, random)
        }
    }

    private fun soil(state: BlockState) = state.block == palette.dirt.block || state.block == palette.grass.block
    private fun replaceable(state: BlockState) = state.isAir || state.block == palette.leaves.block

    private fun plants(x: Int, y: Int, z: Int, state: BlockState, attempts: Int, random: Random) {
        repeat(attempts) {
            val px = x + random.nextInt(8) - random.nextInt(8)
            val py = y + random.nextInt(4) - random.nextInt(4)
            val pz = z + random.nextInt(8) - random.nextInt(8)
            if (volume[px, py, pz].isAir && soil(volume[px, py - 1, pz])) volume[px, py, pz] = state
        }
    }

    private fun tree(x: Int, y: Int, z: Int, random: Random): Boolean {
        val height = random.nextInt(3) + 2
        if (y < 1 || y + height + 1 > 256 || !soil(volume[x, y - 1, z])) return false
        for (py in y..y + height + 1) {
            val radius = when {
                py == y -> 0
                py >= y + height - 1 -> 2
                else -> 1
            }
            for (px in x - radius..x + radius) for (pz in z - radius..z + radius) {
                val state = volume[px, py, pz]
                if (!replaceable(state) && !soil(state) && state.block != palette.log.block) return false
            }
        }
        volume[x, y - 1, z] = palette.dirt
        for (py in y - 3 + height..y + height) {
            val offset = py - (y + height)
            val radius = 1 - offset / 2
            for (px in x - radius..x + radius) for (pz in z - radius..z + radius) {
                if ((abs(px - x) != radius || abs(pz - z) != radius || random.nextInt(2) != 0 && offset != 0) && replaceable(volume[px, py, pz]))
                    volume[px, py, pz] = palette.leaves
            }
        }
        for (py in y until y + height) if (replaceable(volume[x, py, z])) volume[x, py, z] = palette.log
        return true
    }

    private fun lake(startX: Int, startY: Int, startZ: Int, fluid: BlockState, random: Random) {
        val x = startX - 8
        val z = startZ - 8
        var y = startY
        while (y > 5 && volume[x, y, z].isAir) y--
        if (y <= 4) return
        y -= 4
        val carved = BooleanArray(16 * 16 * 8)
        fun index(px: Int, py: Int, pz: Int) = (px * 16 + pz) * 8 + py
        repeat(random.nextInt(4) + 4) {
            val sx = random.nextDouble() * 6 + 3
            val sy = random.nextDouble() * 4 + 2
            val sz = random.nextDouble() * 6 + 3
            val ox = random.nextDouble() * (16 - sx - 2) + 1 + sx / 2
            val oy = random.nextDouble() * (8 - sy - 4) + 2 + sy / 2
            val oz = random.nextDouble() * (16 - sz - 2) + 1 + sz / 2
            for (px in 1 until 15) for (pz in 1 until 15) for (py in 1 until 7) {
                val dx = (px - ox) / (sx / 2)
                val dy = (py - oy) / (sy / 2)
                val dz = (pz - oz) / (sz / 2)
                if (dx * dx + dy * dy + dz * dz < 1) carved[index(px, py, pz)] = true
            }
        }
        fun boundary(px: Int, py: Int, pz: Int) = !carved[index(px, py, pz)] && (
            px < 15 && carved[index(px + 1, py, pz)] || px > 0 && carved[index(px - 1, py, pz)] ||
                pz < 15 && carved[index(px, py, pz + 1)] || pz > 0 && carved[index(px, py, pz - 1)] ||
                py < 7 && carved[index(px, py + 1, pz)] || py > 0 && carved[index(px, py - 1, pz)]
            )
        for (px in 0 until 16) for (pz in 0 until 16) for (py in 0 until 8) {
            if (!boundary(px, py, pz)) continue
            val state = volume[x + px, y + py, z + pz]
            if (py >= 4 && !state.fluidState.isEmpty || py < 4 && !state.isSolid && state.block != fluid.block) return
        }
        for (px in 0 until 16) for (pz in 0 until 16) for (py in 0 until 8) {
            if (carved[index(px, py, pz)]) volume[x + px, y + py, z + pz] = if (py >= 4) palette.air else fluid
        }
        if (fluid == palette.lava) {
            for (px in 0 until 16) for (pz in 0 until 16) for (py in 0 until 8) {
                if (boundary(px, py, pz) && (py < 4 || random.nextInt(2) != 0) && volume[x + px, y + py, z + pz].isSolid)
                    volume[x + px, y + py, z + pz] = palette.lakeStone
            }
        }
    }
}
