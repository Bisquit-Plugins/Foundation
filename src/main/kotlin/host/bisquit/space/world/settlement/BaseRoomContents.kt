package host.bisquit.space.world.settlement

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.properties.BlockStateProperties

internal fun BaseRoom.contentState(x: Int, y: Int, z: Int, maxX: Int, maxZ: Int, blockpos: BlockPos): BlockState {
    var state = Blocks.AIR.defaultBlockState()
    val semirand = ((blockpos.y * 379 + blockpos.x) * 373 + blockpos.z) * 7 and 15
    var facing = 0
    var facing1 = 0
    var facing2 = 0
    var facingLamp = 2
    var facingScreen = 2
    when (direction) {
        Direction.WEST -> {
            facing1 = 3
            facing2 = 2
            facingLamp = 3
            facingScreen = 5
        }
        Direction.EAST -> {
            facing = 2
            facing1 = 1
            facing2 = 0
            facingLamp = 2
            facingScreen = 4
        }
        Direction.NORTH -> {
            facing = 3
            facing1 = 2
            facing2 = 1
            facingLamp = 5
            facingScreen = 2
        }
        Direction.SOUTH -> {
            facing = 1
            facing1 = 0
            facing2 = 3
            facingLamp = 4
            facingScreen = 3
        }
        else -> Unit
    }
    val ox = maxX / 2 - 3
    val xx = x - ox
    when (roomType) {
        RoomType.EMPTY -> {
            if ((z == 1 || z == maxZ - 1) && (x == 2 || x == maxX - 1)) {
                state = baseWall(2)
            } else if (y == 1) {
                if (semirand < 2) {
                    state = state("space_wart").setValue(BlockStateProperties.AGE_3, semirand)
                }
            }
        }
        RoomType.STORE -> {
            if ((maxX >= 6 && y == 1) && maxZ >= 5) {
                if (((xx >= 3 && xx <= 5) && z >= 2) && z <= 4) {
                    state = state("landing_pad")
                } else if (xx == 2) {
                    when (z) {
                        2 -> {
                            state = cargo(facing)
                        }
                        3 -> {
                            state = wire(1)
                        }
                        4 -> {
                            state = cargo(4 + (facing xor 2))
                        }
                        else -> {
                        }
                    }
                }
            }
        }
        RoomType.POWER -> {
            facing = (facing + 1) % 4
            when (y) {
                1 -> {
                    if ((z == 3 && xx >= 4) && x <= maxX - 2) {
                        state = state("sealable_aluminum_wire")
                    } else if ((xx >= 3 && z > 1) && (z < maxZ - 1 || z == 4)) {
                        state = configuration.wall
                    }
                }
                2 -> {
                    if (z == 2) {
                        if (xx == 3) {
                            state = storage(0 + facing)
                        } else if (xx > 3 && x < maxX - 2) {
                            state = wire(0)
                        } else if (x == maxX - 2) {
                            state = wire(2)
                        } else if (xx == 3 || x == maxX - 1) {
                            state = state("miner_base")
                        }
                    } else if (z == 3 && x == maxX - 2) {
                        state = wire(0)
                    } else if (z == 4 && (xx == 3 || x == maxX - 1)) {
                        state = state("miner_base")
                    }
                }
                3 -> {
                    if (z == 2 && xx == 4) {
                        state = wire(0)
                    } else if (z == 3 && x == maxX - 2) {
                        state = storage(8 + (facing xor 2))
                    } else if (z == 3 && x == maxX - 1) {
                        state = wire(1)
                    } else if ((z == 3 && xx >= 4) && x < maxX - 2) {
                        state = wire(0)
                    } else if ((z == 2 || z == 4) && (xx == 3 || x == maxX - 1)) {
                        state = state("miner_base")
                    }
                }
                4 -> {
                    if (z == 3) {
                        if (x == maxX - 3) {
                            state = storage(8 + facing)
                        } else if (x == maxX - 1 || x == maxX - 2) {
                            state = wire(1)
                        }
                    } else if (((z == 2 || z == 4) && xx >= 3) && x < maxX) {
                        state = state("miner_base")
                    }
                }
                else -> Unit
            }
        }
        RoomType.ENGINEERING -> {
            if (y == 1) {
                val closerz = (if (maxZ <= 5) 2 else 3)
                if ((z == maxZ - 2 && x == maxX / 2 + 1 || (z == closerz && (x == 2 || x == maxX - 1)) && maxX > 5) && maxZ > 3) {
                    state = state("nasa_workbench")
                } else {
                    state = state("asteroid_decoration")
                }
            }
        }
        RoomType.MEDICAL -> {
            var zTable = maxZ - 3
            var zTank = maxZ - 1
            var zLight = zTable
            if (zTable <= 1) {
                if (zTable < 0) return Blocks.AIR.defaultBlockState()
                zTable++
                zLight++
                zTank = maxZ
            }
            if (y == 1) {
                if ((z == zTable && x <= maxX - 1) && x >= maxX - 3) {
                    state = state("magnetic_crafting_table")
                } else {
                    state = Blocks.IRON_TRAPDOOR.defaultBlockState()
                }
            } else if (y == 2 || y == 3) {
                if (((y == 2 && z == zTable) && x <= maxX - 1) && x >= maxX - 3) {
                    state = state("landing_pad")
                } else if (z == zTank) {
                    if ((maxX - x) % 2 == 1) {
                        state = state("fluid_tank")
                    }
                }
            } else if ((y == 4 || y == 5) && (z == zLight || z == zLight - 1)) {
                if (x == maxX) {
                    state = concealedDetector((8 + facing) + (if (configuration.baseType == BaseType.HUMANOID) 0 else 4))
                } else if (x == maxX - 1) {
                    state = lamp(facingLamp)
                }
            }
        }
        RoomType.CREW -> {
            if (y == 1) {
                if (x == 2 || x == maxX - 1) {
                    if (z % 2 == 1) {
                        state = baseWall((if (z == 1) 3 else 2))
                    }
                } else {
                    state = Blocks.GRAY_CARPET.defaultBlockState()
                }
            } else if (y == 2) {
                if (x == 2 || x == maxX - 1) {
                    if (z == 1) {
                        state = Blocks.BREWING_STAND.defaultBlockState()
                    } else if (z > 2 && z < maxZ) {
                        state = state("buggy_fueling_pad")
                    }
                }
            }
        }
        RoomType.CONTROL -> {
            if (y == 1) {
                if (x == maxX / 2 + 1 && z == maxZ - 2) {
                    state = state("asteroid_decoration")
                } else {
                    state = baseSlab(6)
                }
            } else if (y <= 3) {
                if ((x == 1 || x == maxX) && !(z == 0 || z == maxZ)) {
                    state = state("telemetry_unit")
                } else if ((x == 2 || x == maxX - 1) && !(z == 0 || z == maxZ)) {
                    state = screen((if (x == 2) facingLamp else (facingLamp xor 1)))
                } else if ((z == maxZ && x > 2) && x < maxX - 1) {
                    state = screen(facingScreen)
                } else if ((x == maxX / 2 + 1 && z == maxZ - 2) && y == 2) {
                    state = state("buggy_fueling_pad")
                }
            }
        }
        RoomType.CRYO -> {
            val xEntrance = (if (maxX > 5) (x > 2 && x < maxX - 1) else (x > 1 && x < maxX))
            val highEntrance = configuration.hangar && configuration.baseType == BaseType.AVIAN
            if (y == 1) {
                if ((z == 1 && x > 1) && x < maxX) {
                    state = baseSlab(6)
                } else if ((z != 0 || !xEntrance) || highEntrance) {
                    state = state("asteroid_decoration")
                }
            } else if (z == 0 && (y > (if (highEntrance) 5 else 3) || !xEntrance)) {
                state = state("asteroid_decoration")
            } else if (y <= 4 && ((z == maxZ || x == 1) || x == maxX)) {
                if ((z == maxZ && x % 2 == 0) && x < maxX) {
                    if (y == 2) {
                        state = horizontal("cryogenic_chamber", 4 + facing1)
                    }
                } else if ((z < maxZ && z > 1) && (maxZ - z) % 2 == 0) {
                    if (y == 2) {
                        state = horizontal("cryogenic_chamber", 4 + (if (x == 1) facing else facing2))
                    }
                } else {
                    state = state("asteroid_decoration")
                }
            } else if ((y > 5 || y == configuration.roomHeight) || ((z == maxZ || x == 1) || x == maxX)) {
                state = state("asteroid_decoration")
            }
        }
        else -> {
        }
    }
    return state
}
