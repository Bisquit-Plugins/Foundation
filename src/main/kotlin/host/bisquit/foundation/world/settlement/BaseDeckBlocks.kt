package host.bisquit.foundation.world.settlement

import net.minecraft.core.Direction
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState

internal fun BaseDeck.buildDeck(p: Placement) {
    val blockWall = configuration.wall
    val blockGrid = state("walkway")
    var blockAir = Blocks.AIR.defaultBlockState()
    val directionNS = direction.axis == Direction.Axis.Z
    val ceilingSpacer = (if (directionNS) sizeZ else sizeX) / roomsOnSide + 1
    var ceilingDeco = ceilingSpacer
    val startX = 0
    val startZ = 0
    var endX = sizeX
    var endZ = sizeZ
    var endY = sizeY
    if (configuration.baseType == BaseType.AVIAN && !configuration.hangar) {
        endY--
    }
    for (x in startX..endX) {
        for (z in startZ..endZ) {
            for (y in 0..endY) {
                if (((((x == startX || x == endX) || y == 0) || y == endY) || z == startZ) || z == endZ) {
                    var skipCap = false
                    if ((configuration.hangar && deckTier == 1) && (((direction == Direction.NORTH && z == endZ || direction == Direction.SOUTH &&
                        z == startZ) || direction == Direction.WEST && x == endX) || direction == Direction.EAST && x == startX)) {
                        var blockLintel = state("air_lock_frame")
                        var blockAirlock = state("air_lock_controller")
                        if ((!directionNS && (z == startZ + 1 || z == endZ - 1) || directionNS && (x == startX + 1 || x == endX - 1)) && y < sizeY - 1) {
                            p.put(blockLintel, x, y, z)
                        } else if ((y >= endY - 1 || directionNS && (x == startX || x == endX)) || !directionNS && (z == startZ || z == endZ)) {
                            p.put(blockWall, x, y, z)
                        } else if (y == 0 || y == endY - 2) {
                            if (y == 0 && (!directionNS && z == (startZ + endZ) / 2 || directionNS && x == (startX + endX) / 2)) {
                                p.put(blockAirlock, x, y, z)
                            } else {
                                p.put(blockLintel, x, y, z)
                            }
                            skipCap = true
                        } else {
                            p.put(blockAir, x, y, z)
                        }
                    } else if (!((y == 0 && deckTier and 1 == 1 || y == endY && deckTier and 1 == 2) && (directionNS && (z == startZ || z == endZ) ||
                        !directionNS && (x == startX || x == endX)))) {
                        if (((y == 0 && deckTier and 1 == 1) && configuration.baseType == BaseType.HUMANOID) && (directionNS &&
                            (x == (startX + 2) + (if (configuration.hangar) 1 else 0) || x == (startX + 4) + (if (configuration.hangar) 1 else 0)) ||
                            !directionNS && (z == (startZ + 2) + (if (configuration.hangar) 1 else 0) ||
                            z == (startZ + 4) + (if (configuration.hangar) 1 else 0)))) {
                            p.put(blockGrid, x, y, z)
                        } else if (!configuration.hangar && (((direction == Direction.SOUTH && z == endZ || direction == Direction.NORTH && z == startZ) ||
                            direction == Direction.EAST && x == endX) || direction == Direction.WEST && x == startX)) {
                            var windowOrWall = blockWall
                            var blockGlass: BlockState
                            when (configuration.baseType) {
                                BaseType.AVIAN -> {
                                    blockGlass = state("tin_vacuum_glass")
                                }
                                BaseType.TUNNELER -> {
                                    blockGlass = state("tin_strong_vacuum_glass")
                                }
                                else -> {
                                    blockGlass = state("tin_clear_vacuum_glass")
                                }
                            }
                            var w: Int
                            var startW: Int
                            var endW: Int
                            if (directionNS) {
                                w = x
                                startW = startX
                                endW = endX
                            } else {
                                w = z
                                startW = startZ
                                endW = endZ
                            }
                            if (configuration.baseType == BaseType.AVIAN) {
                                if (y == 2 && w == startW + 2) {
                                    windowOrWall = blockGlass
                                }
                            } else {
                                val edge = (if (configuration.baseType == BaseType.TUNNELER) 1 else 0)
                                if (((y == 2 || y == 3) && w > startW + edge) && w < endW - edge) {
                                    windowOrWall = blockGlass
                                }
                            }
                            p.put(windowOrWall, x, y, z)
                        } else {
                            p.put(blockWall, x, y, z)
                        }
                    }
                    val hangarOffset = (if (configuration.hangar) 1 else 0)
                    if (((y == 0 && deckTier and 1 == 1) && configuration.baseType == BaseType.HUMANOID) && (directionNS &&
                        (x >= (startX + 2) + hangarOffset && x <= (startX + 4) + hangarOffset) || !directionNS && (z >= (startZ + 2) + hangarOffset &&
                        z <= (startZ + 4) + hangarOffset))) {
                        if (directionNS && (z == startZ || z == endZ) || !directionNS && (x == startX || x == endX)) {
                            if (!skipCap) {
                                p.put(blockWall, x, y, z)
                            }
                        }
                    }
                } else if (configuration.baseType.ordinal >= BaseType.AVIAN.ordinal && (y == 1 || y == endY - 1)) {
                    var top = (if (y == 1) 0 else 4)
                    if (configuration.baseType == BaseType.TUNNELER) {
                        top++
                    }
                    if (directionNS) {
                        if (x == startX + 1) {
                            p.put(stairs(stairId, 0 xor top), x, y, z)
                        } else if (x == endX - 1) {
                            p.put(stairs(stairId, 1 xor top), x, y, z)
                        } else if (configuration.baseType == BaseType.AVIAN) {
                            if (z == ceilingDeco && top >= 4) {
                                p.put(stairs(stairId, 3 xor top), x, y, z)
                            } else if (z == ceilingDeco + 1 && top >= 4) {
                                p.put(stairs(stairId, 2 xor top), x, y, z)
                                if (x >= endX - 2) {
                                    ceilingDeco += ceilingSpacer
                                }
                            } else {
                                p.put(blockAir, x, y, z)
                            }
                        } else {
                            p.put(blockAir, x, y, z)
                        }
                    } else if (z == startZ + 1) {
                        p.put(stairs(stairId, 2 xor top), x, y, z)
                    } else if (z == endZ - 1) {
                        p.put(stairs(stairId, 3 xor top), x, y, z)
                    } else if (configuration.baseType == BaseType.AVIAN) {
                        if (x == ceilingDeco && top == 4) {
                            p.put(stairs(stairId, 1 xor top), x, y, z)
                        } else if (x == ceilingDeco + 1 && top == 4) {
                            p.put(stairs(stairId, top), x, y, z)
                            if (z >= endZ - 2) {
                                ceilingDeco += ceilingSpacer
                            }
                        } else {
                            p.put(blockAir, x, y, z)
                        }
                    } else {
                        p.put(blockAir, x, y, z)
                    }
                } else {
                    p.put(blockAir, x, y, z)
                }
            }
            if (endY != sizeY) {
                p.put(blockWall, x, sizeY, z)
            }
        }
    }
    var leftX = (if (deckTier and 4 == 4 && (direction == Direction.SOUTH || direction == Direction.EAST)) 3 else 2)
    var rightX = leftX
    var leftZ = leftX
    var rightZ = rightX
    for (i in 0 until roomsOnSide) {
        val largeRoom = i == largeRoomPosA || i == largeRoomPosB
        val roomsize = (if (largeRoom) 8 else 6)
        val largeRoomOffset = (if (largeRoom) 2 else 1)
        if (directionNS) {
            makeDoorway(p, sizeX, leftZ + largeRoomOffset, directionNS)
            makeDoorway(p, 0, rightZ + largeRoomOffset, directionNS)
            leftZ += roomsize
            rightZ += roomsize
        } else {
            makeDoorway(p, leftX + largeRoomOffset, sizeZ, directionNS)
            makeDoorway(p, rightX + largeRoomOffset, 0, directionNS)
            leftX += roomsize
            rightX += roomsize
        }
    }
    if (directionNS) {
        orientation = direction
    } else {
        orientation = direction.opposite
    }
    if (configuration.hangar && deckTier == 1) {
        val width = (if (directionNS) sizeX else sizeZ)
        p.put(blockAir, 0, sizeY, 1)
        p.put(blockAir, 1, sizeY, 1)
        p.put(blockAir, 1, sizeY - 1, 1)
        p.put(blockAir, width - 1, sizeY - 1, 1)
        p.put(blockAir, width - 1, sizeY, 1)
        p.put(blockAir, width, sizeY, 1)
    }
    if (deckTier and 4 == 4) {
        var blockGlass: BlockState
        when (configuration.baseType) {
            BaseType.AVIAN -> {
                blockGlass = state("tin_vacuum_glass")
            }
            BaseType.TUNNELER -> {
                blockGlass = state("tin_strong_vacuum_glass")
            }
            else -> {
                blockGlass = state("tin_clear_vacuum_glass")
            }
        }
        if (!directionNS) {
            var w = endX
            endX = endZ
            endZ = w
        }
        for (y in 1 until 5) {
            for (x in 2 until (endX - 1)) {
                p.put(blockGlass, x, y, endZ)
            }
        }
        var facing = 0
        when (direction) {
            Direction.NORTH -> {
            }
            Direction.SOUTH -> {
                facing = 2
            }
            Direction.EAST -> {
                facing = 1
            }
            Direction.WEST -> {
                facing = 3
            }
            else -> Unit
        }
        var lever = concealedDetector((8 + facing) + (if (configuration.baseType == BaseType.HUMANOID) 0 else 4))
        p.put(lever, endX / 2 - 2, sizeY - 1, endZ)
        p.put(lever, endX / 2 + 2, sizeY - 1, endZ)
        lever = baseLever((if (direction.axis == Direction.Axis.Z) 4 else 3))
        p.put(lever, endX / 2 - 2, sizeY - 1, endZ - 1)
        p.put(lever, endX / 2 + 2, sizeY - 1, endZ - 1)
        p.put(concealedRedstone(15), endX / 2 - 2, sizeY, endZ)
        p.put(concealedRedstone(15), endX / 2 + 2, sizeY, endZ)
        p.put(blockAir, 2, 0, 1)
        p.put(blockAir, 3, 0, 1)
        p.put(blockAir, 11, 0, 1)
        p.put(blockAir, 12, 0, 1)
    }
    orientation = Direction.NORTH
}

private fun BaseDeck.makeDoorway(p: Placement, initialX: Int, initialZ: Int, directionNS: Boolean) {
    var x = initialX
    var z = initialZ
    var blockLintel = state("air_lock_frame")
    var blockAirlock = state("air_lock_controller")
    var blockAir = Blocks.AIR.defaultBlockState()
    val meta = (if (directionNS) 2 else 0)
    when (configuration.baseType) {
        BaseType.HUMANOID -> {
            if (directionNS) {
                z--
            } else {
                x--
            }
            p.put(blockLintel, x, 1, z)
            p.put(blockLintel, x, 2, z)
            p.put(blockLintel, x, 3, z)
            if (directionNS) {
                z++
            } else {
                x++
            }
            p.put(blockAir, x, 1, z)
            p.put(blockAir, x, 2, z)
            p.put(blockAirlock, x, 0, z)
            p.put(blockLintel, x, 3, z)
            if (directionNS) {
                z++
            } else {
                x++
            }
            p.put(blockLintel, x, 1, z)
            p.put(blockLintel, x, 2, z)
            p.put(blockLintel, x, 3, z)
        }
        BaseType.AVIAN -> {
            p.put(stairs(stairId, 0 + meta), x, sizeY - 4, z)
            p.put(blockAir, x, sizeY - 3, z)
            p.put(stairs(stairId, 4 + meta), x, sizeY - 2, z)
            if (directionNS) {
                z++
            } else {
                x++
            }
            p.put(stairs(stairId, 1 + meta), x, sizeY - 4, z)
            p.put(blockAir, x, sizeY - 3, z)
            p.put(stairs(stairId, 5 + meta), x, sizeY - 2, z)
        }
        BaseType.TUNNELER -> {
            if (directionNS) {
                z--
            } else {
                x--
            }
            p.put(stairs(stairId, 1 + meta), x, 2, z)
            p.put(stairs(stairId, 5 + meta), x, 3, z)
            if (directionNS) {
                z++
            } else {
                x++
            }
            p.put(blockAir, x, 2, z)
            p.put(blockAir, x, 3, z)
            if (directionNS) {
                z++
            } else {
                x++
            }
            p.put(stairs(stairId, 0 + meta), x, 2, z)
            p.put(stairs(stairId, 4 + meta), x, 3, z)
        }
    }
}
