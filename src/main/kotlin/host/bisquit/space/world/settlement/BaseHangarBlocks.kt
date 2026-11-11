package host.bisquit.space.world.settlement

import host.bisquit.space.world.settlement.BaseHangar.Companion.HANGARWIDTH
import host.bisquit.space.world.settlement.BaseHangar.Companion.HANGARLENGTH
import net.minecraft.core.Direction
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.properties.BlockStateProperties

internal fun BaseHangar.buildHangar(p: Placement) {
    val stairId = "tin_decoration_stairs_2"
    val blockAir = Blocks.AIR.defaultBlockState()
    val blockPlain = state("tin_decoration_block_2")
    val blockPattern = state("tin_decoration_block_1")
    val blockGrid = state("walkway")
    val blockSlab = baseSlab(1)
    val upsideSlab = baseSlab(9)
    val blockWall = baseWall(1)
    val decoWall = baseWall(0)
    val moonWall = baseWall(2)
    val blockBars = Blocks.IRON_BARS.defaultBlockState()
    val blockDesh = state("desh_block")
    val blockRedstone = concealedRedstone(0)
    var stairmeta = 1
    var stairmetaB = 2
    var lampmeta2 = 5
    if (direction == Direction.SOUTH) {
        stairmeta = stairmeta xor 1
        stairmetaB = stairmetaB xor 1
        lampmeta2 = lampmeta2 xor 1
    } else if (direction == Direction.EAST) {
        stairmeta = stairmeta xor 2
        stairmetaB = stairmetaB xor 3
        lampmeta2 = 3
    } else if (direction == Direction.WEST) {
        stairmeta = stairmeta xor 3
        stairmetaB = stairmetaB xor 2
        lampmeta2 = 2
    }
    val maxX = HANGARWIDTH
    val maxZ = HANGARLENGTH
    val maxY = sizeY
    val midPoint = HANGARLENGTH - 22
    for (zz in HANGARLENGTH downTo 0) {
        for (xx in 0..maxX) {
            for (y in 0..maxY) {
                if (y <= 1 && (xx == 0 || xx == maxX)) {
                    continue
                }
                if (y == maxY && (xx < 4 || xx > maxX - 4)) {
                    continue
                }
                if (y == maxY - 1 && (xx < 2 || xx > maxX - 2)) {
                    continue
                }
                p.put(blockAir, xx, y, zz)
            }
        }
    }
    for (y in 7..8) {
        p.put(blockWall, 1, y, HANGARLENGTH)
        p.put(blockWall, 2, y, HANGARLENGTH)
        p.put(blockWall, 3, y, HANGARLENGTH)
        p.put(blockWall, 23, y, HANGARLENGTH)
        p.put(blockWall, 24, y, HANGARLENGTH)
        p.put(blockWall, 25, y, HANGARLENGTH)
        for (x in 5 until 22) {
            p.put(configuration.wall, x, y, HANGARLENGTH)
            if (y == 7 && (x < 9 || x > 17)) {
                p.put(configuration.wall, x, maxY, HANGARLENGTH)
            }
        }
    }
    for (y in 7..maxY) {
        p.put(blockPlain, 4, y, HANGARLENGTH)
        p.put(blockPlain, 22, y, HANGARLENGTH)
    }
    for (y in 9..maxY) {
        p.put(configuration.wall, 6, y, HANGARLENGTH)
        p.put(configuration.wall, 20, y, HANGARLENGTH)
    }
    for (xx in 0..3) {
        p.put(moonWall, xx, 1, HANGARLENGTH)
    }
    for (xx in (maxX - 3)..maxX) {
        p.put(moonWall, xx, 1, HANGARLENGTH)
    }
    p.put(blockDesh, 9, maxY, HANGARLENGTH - 1)
    p.put(blockRedstone, 11, maxY, HANGARLENGTH - 1)
    p.put(blockPattern, 13, maxY, HANGARLENGTH - 1)
    p.put(blockRedstone, 15, maxY, HANGARLENGTH - 1)
    p.put(blockDesh, 17, maxY, HANGARLENGTH - 1)
    p.put(upsideSlab, 10, maxY, HANGARLENGTH - 1)
    p.put(upsideSlab, 12, maxY, HANGARLENGTH - 1)
    p.put(upsideSlab, 14, maxY, HANGARLENGTH - 1)
    p.put(upsideSlab, 16, maxY, HANGARLENGTH - 1)
    p.put(stairs(stairId, stairmetaB + 4), 4, maxY - 1, HANGARLENGTH - 3)
    p.put(stairs(stairId, stairmetaB + 4), 4, maxY - 2, HANGARLENGTH - 2)
    p.put(stairs(stairId, stairmetaB + 4), 4, maxY - 3, HANGARLENGTH - 1)
    p.put(stairs(stairId, stairmetaB + 4), 22, maxY - 1, HANGARLENGTH - 3)
    p.put(stairs(stairId, stairmetaB + 4), 22, maxY - 2, HANGARLENGTH - 2)
    p.put(stairs(stairId, stairmetaB + 4), 22, maxY - 3, HANGARLENGTH - 1)
    for (zz in HANGARLENGTH downTo ((HANGARLENGTH - 5) + 1)) {
        for (xx in 0..maxX step maxX) {
            p.put(moonWall, xx, 1, zz)
            for (y in 2 until 7) {
                p.put(blockAir, xx, y, zz)
            }
            for (y in 9 until (maxY - 1)) {
                p.put(blockAir, xx, y, zz)
            }
            p.put(blockWall, xx, 7, zz)
            p.put(blockWall, xx, 8, zz)
        }
        if (zz % 3 == 1) {
            p.put(blockPlain, 4, maxY, zz)
            p.put(blockPlain, 22, maxY, zz)
        } else {
            p.put(blockPattern, 4, maxY, zz)
            p.put(blockPattern, 22, maxY, zz)
        }
        if (zz < HANGARLENGTH - 1) {
            p.put(blockGrid, 9, maxY, zz)
            p.put(blockRedstone, 11, maxY, zz)
            p.put(blockGrid, 13, maxY, zz)
            p.put(blockRedstone, 15, maxY, zz)
            p.put(blockGrid, 17, maxY, zz)
        }
        p.put(blockPattern, 7, 0, zz)
        p.put(blockPattern, 9, 0, zz)
        p.put(blockPattern, 19, 0, zz)
        p.put(blockPattern, 17, 0, zz)
        p.put(blockGrid, 8, 0, zz)
        p.put(blockGrid, 18, 0, zz)
        if (zz > HANGARLENGTH - 5) {
            p.put(blockPlain, 10, 0, zz)
            p.put(blockPlain, 16, 0, zz)
            p.put(blockPlain, 11, 0, zz)
            p.put(blockPlain, 15, 0, zz)
        }
        if (zz > HANGARLENGTH - 4) {
            p.put(blockPlain, 12, 0, zz)
            p.put(blockPlain, 14, 0, zz)
        }
        if (zz > HANGARLENGTH - 3) {
            p.put(blockPlain, 13, 0, zz)
        }
    }
    p.put(stairs(stairId, stairmetaB), 10, 0, HANGARLENGTH - 6)
    p.put(stairs(stairId, stairmetaB), 16, 0, HANGARLENGTH - 6)
    p.put(stairs(stairId, stairmetaB), 11, 0, HANGARLENGTH - 5)
    p.put(stairs(stairId, stairmetaB), 15, 0, HANGARLENGTH - 5)
    p.put(stairs(stairId, stairmetaB), 12, 0, HANGARLENGTH - 4)
    p.put(stairs(stairId, stairmetaB), 14, 0, HANGARLENGTH - 4)
    p.put(stairs(stairId, stairmetaB), 13, 0, HANGARLENGTH - 3)
    p.put(blockPlain, 10, 0, HANGARLENGTH - 5)
    p.put(blockPlain, 16, 0, HANGARLENGTH - 5)
    p.put(moonWall, 0, 1, HANGARLENGTH - 5)
    p.put(moonWall, maxX, 1, HANGARLENGTH - 5)
    p.put(lamp(lampmeta2 xor 1), 12, maxY, HANGARLENGTH - 3)
    p.put(lamp(lampmeta2), 14, maxY, HANGARLENGTH - 3)
    for (zz in (HANGARLENGTH - 5) downTo (midPoint + 1)) {
        if (zz % 3 == 1) {
            p.put(blockSlab, 3, maxY, zz)
            p.put(blockPlain, 4, maxY, zz)
            p.put(blockPlain, 22, maxY, zz)
            p.put(blockSlab, 23, maxY, zz)
            p.put(stairs(stairId, stairmeta + 4), 2, maxY - 1, zz)
            p.put(stairs(stairId, stairmeta + 4), 1, maxY - 2, zz)
            p.put(stairs(stairId, (stairmeta xor 1) + 4), 24, maxY - 1, zz)
            p.put(stairs(stairId, (stairmeta xor 1) + 4), 25, maxY - 2, zz)
            if (zz != HANGARLENGTH - 11) {
                p.put(stairs(stairId, stairmeta), 1, 1, zz)
                p.put(stairs(stairId, stairmeta xor 1), 25, 1, zz)
                floorStrut(p, blockWall, decoWall, zz)
            }
        } else {
            p.put(blockPattern, 22, maxY, zz)
            p.put(blockPattern, 4, maxY, zz)
        }
        if (zz == midPoint + 1) {
            p.put(blockDesh, 9, maxY, zz)
            p.put(blockPattern, 11, maxY, zz)
            p.put(blockDesh, 13, maxY, zz)
            p.put(blockPattern, 15, maxY, zz)
            p.put(blockDesh, 17, maxY, zz)
        } else {
            p.put(blockGrid, 9, maxY, zz)
            p.put(blockGrid, 13, maxY, zz)
            p.put(blockGrid, 17, maxY, zz)
            if (zz == HANGARLENGTH - 12) {
                val repeater = concealedRepeater((if (direction.axis == Direction.Axis.Z) 0 else 2))
                p.put(repeater, 11, maxY, zz)
                p.put(repeater, 15, maxY, zz)
            } else {
                p.put(blockRedstone, 11, maxY, zz)
                p.put(blockRedstone, 15, maxY, zz)
            }
        }
        if (((zz - midPoint) - 1) % 6 == 0) {
            p.put(lamp(lampmeta2), 10, maxY, zz)
            p.put(lamp(lampmeta2 xor 1), 16, maxY, zz)
        }
        for (xx in 0..maxX step maxX) {
            p.put(blockPlain, xx, maxY - 2, zz)
            p.put(blockPlain, xx, maxY - 4, zz)
            p.put(blockPlain, xx, 2, zz)
            p.put(blockPlain, xx, 4, zz)
            if (zz % 3 == 1) {
                p.put(blockPattern, xx, maxY - 3, zz)
                p.put(blockPlain, xx, 3, zz)
                p.put(blockWall, xx, 5, zz)
                p.put(blockWall, xx, 6, zz)
                p.put(blockWall, xx, 9, zz)
                p.put(blockWall, xx, 10, zz)
            }
            p.put(blockWall, xx, 7, zz)
            p.put(blockWall, xx, 8, zz)
        }
        val blockBeam = (if (zz % 2 == 0) blockPattern else blockPlain)
        p.put(blockBeam, 7, 0, zz)
        p.put(blockBeam, 9, 0, zz)
        p.put(blockBeam, 19, 0, zz)
        p.put(blockBeam, 17, 0, zz)
        p.put(blockGrid, 8, 0, zz)
        p.put(blockGrid, 18, 0, zz)
    }
    var zz = midPoint
    extrudeTrioOff(p, 2, blockPlain, blockPattern, 4, maxY, zz)
    extrudeTrioOff(p, 2, blockPlain, blockPattern, 22, maxY, zz)
    extrude(p, 2, blockGrid, 23, maxY, zz)
    extrude(p, 2, blockGrid, 3, maxY, zz)
    for (xx in 0..maxX step maxX) {
        extrudeTrio(p, 1, blockPlain, blockPattern, xx, maxY - 2, zz)
        extrudeTrio(p, 1, blockPlain, blockPattern, xx, maxY - 4, zz)
        extrudeTrio(p, 1, blockPlain, blockPattern, xx, 2, zz)
        extrudeTrio(p, 1, blockPlain, blockPattern, xx, 4, zz)
        extrudeTrio(p, 0, blockBars, blockAir, xx, 5, zz)
        extrudeTrio(p, 0, blockBars, blockAir, xx, 6, zz)
        extrudeTrio(p, 0, blockBars, blockAir, xx, 7, zz)
        extrudeTrio(p, 0, blockBars, blockAir, xx, 8, zz)
        extrudeTrio(p, 0, blockBars, blockAir, xx, 9, zz)
        extrudeTrio(p, 0, blockBars, blockAir, xx, 10, zz)
        extrude(p, 2, blockBars, xx, maxY - 3, zz)
        extrude(p, 2, blockBars, xx, 3, zz)
    }
    extrude(p, 2, blockGrid, 1, 1, zz)
    extrude(p, 2, blockGrid, 2, 1, zz)
    extrude(p, 2, blockGrid, 24, 1, zz)
    extrude(p, 2, blockGrid, 25, 1, zz)
    extrudeDuo(p, 3, blockPlain, blockPattern, 7, 0, zz)
    extrudeDuo(p, 3, blockPlain, blockPattern, 9, 0, zz)
    extrudeDuo(p, 3, blockPlain, blockPattern, 19, 0, zz)
    extrudeDuo(p, 3, blockPlain, blockPattern, 17, 0, zz)
    extrude(p, 3, blockGrid, 8, 0, zz)
    extrude(p, 3, blockGrid, 18, 0, zz)
    extrude(p, 3, blockGrid, 5, 0, zz)
    extrude(p, 3, blockGrid, 21, 0, zz)
    p.put(moonWall, 10, 0, zz)
    p.put(moonWall, 11, 0, zz)
    p.put(moonWall, 12, 0, zz)
    p.put(moonWall, 13, 0, zz)
    p.put(moonWall, 14, 0, zz)
    p.put(moonWall, 15, 0, zz)
    p.put(moonWall, 16, 0, zz)
    extrude(p, 2, blockGrid, 10, 0, zz - 1)
    extrude(p, 2, blockGrid, 16, 0, zz - 1)
    for (xx in 0..maxX step maxX) {
        p.put(blockWall, xx, 7, midPoint)
        p.put(blockWall, xx, 8, midPoint)
        p.put(blockBars, xx, 3, midPoint + 1)
        p.put(blockBars, xx, maxY - 3, midPoint + 1)
    }
    p.put(blockGrid, 1, 1, midPoint + 1)
    p.put(blockGrid, 2, 1, midPoint + 1)
    p.put(blockGrid, 5, 0, midPoint + 1)
    p.put(blockGrid, 21, 0, midPoint + 1)
    p.put(blockGrid, 24, 1, midPoint + 1)
    p.put(blockGrid, 25, 1, midPoint + 1)
}

private fun BaseHangar.floorStrut(p: Placement, blockWall: BlockState, decoWall: BlockState, zz: Int) {
    p.put(blockWall, 1, 0, zz)
    p.put(decoWall, 2, 0, zz)
    p.put(blockWall, 3, 0, zz)
    p.put(decoWall, 4, 0, zz)
    p.put(blockWall, 5, 0, zz)
    p.put(decoWall, 6, 0, zz)
    p.put(decoWall, 20, 0, zz)
    p.put(blockWall, 21, 0, zz)
    p.put(decoWall, 22, 0, zz)
    p.put(blockWall, 23, 0, zz)
    p.put(decoWall, 24, 0, zz)
    p.put(blockWall, 25, 0, zz)
}

private fun BaseHangar.extrude(p: Placement, solid: Int, blockstateIn: BlockState, x: Int, y: Int, z: Int) {
    run {
        var zz = z
        while (zz >= p.random.nextInt(4 * (4 - solid))) {
            p.put(blockstateIn, x, y, zz)
            zz --
        }
    }
}

private fun BaseHangar.extrudeDuo(p: Placement, solid: Int, blockA: BlockState, blockB: BlockState, x: Int, y: Int, z: Int) {
    run {
        var zz = z
        while (zz >= p.random.nextInt(4 * (4 - solid))) {
            p.put((if (zz % 2 == 0) blockA else blockB), x, y, zz)
            zz --
        }
    }
}

private fun BaseHangar.extrudeTrio(p: Placement, solid: Int, blockA: BlockState, blockB: BlockState, x: Int, y: Int, z: Int) {
    run {
        var zz = z
        while (zz >= p.random.nextInt(4 * (4 - solid))) {
            p.put((if (zz % 3 == 0) blockA else blockB), x, y, zz)
            zz --
        }
    }
}

private fun BaseHangar.extrudeTrioOff(p: Placement, solid: Int, blockA: BlockState, blockB: BlockState, x: Int, y: Int, z: Int) {
    run {
        var zz = z
        while (zz >= p.random.nextInt(4 * (4 - solid))) {
            p.put((if (zz % 3 == 1) blockA else blockB), x, y, zz)
            zz --
        }
    }
}
