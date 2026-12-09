package host.bisquit.foundation.world.settlement

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.content.core.blocks.MultiblockPartBlock
import host.bisquit.foundation.content.core.blocks.MultiblockType
import host.bisquit.foundation.fluid.CanisterItem
import host.bisquit.foundation.fluid.SpaceFluids
import host.bisquit.foundation.fluid.tank.FluidTankBlockEntity
import host.bisquit.foundation.gadget.GadgetFeature
import host.bisquit.foundation.gadget.HangingSchematic
import host.bisquit.foundation.logistics.CargoMachine
import host.bisquit.foundation.machine.storage.EnergyStorageBlockEntity
import host.bisquit.foundation.utility.MagneticCraftingBlockEntity
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.alchemy.PotionContents
import net.minecraft.world.item.alchemy.Potions
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction

internal abstract class BasePiece(kind: String, data: PieceData) : SettlementPiece(kind, data) {
    val configuration = BaseConfiguration.load(data.details.getCompoundOrEmpty("Config"))
    private val dimensions = data.details.getIntArray("Size").orElseGet { IntArray(3) }
    val sizeX = dimensions[0]
    val sizeY = dimensions[1]
    val sizeZ = dimensions[2]
    val stairId = "moon_rock_stairs"

    override fun getWorldX(x: Int, z: Int) = when (orientation) {
        Direction.NORTH -> boundingBox.minX() + x
        Direction.SOUTH -> boundingBox.maxX() - x
        Direction.WEST -> boundingBox.maxX() - z
        Direction.EAST -> boundingBox.minX() + z
        else -> x
    }
    override fun getWorldZ(x: Int, z: Int) = when (orientation) {
        Direction.NORTH -> boundingBox.minZ() + z
        Direction.SOUTH -> boundingBox.maxZ() - z
        Direction.WEST -> boundingBox.minZ() + x
        Direction.EAST -> boundingBox.maxZ() - x
        else -> z
    }
}

internal open class BaseDeck(data: PieceData, kind: String = "base_deck") : BasePiece(kind, data) {
    val deckTier = data.details.getIntOr("Tier", 0)
    val largeRoomPosA = data.details.getIntOr("LargeA", 0)
    val largeRoomPosB = data.details.getIntOr("LargeB", 0)
    val roomsOnSide get() = configuration.roomsOnSide
    init { orientation = Direction.NORTH }
    override fun build(p: Placement) = buildDeck(p)
}
internal class BaseStart(data: PieceData) : BaseDeck(data, "base_start")
internal class BaseHangar(data: PieceData) : BasePiece("base_hangar", data) {
    init { orientation = if (direction.axis == Direction.Axis.X) direction.opposite else direction }
    override fun build(p: Placement) = buildHangar(p)
    companion object { const val HANGARWIDTH = 26; const val HANGARLENGTH = 42 }
}
internal class BasePlate(data: PieceData) : BasePiece("base_plate", data) {
    override fun build(p: Placement) {
        val ew = direction.axis == Direction.Axis.X
        p.fill(0, 0, 0, if (ew) sizeZ else sizeX, 0, if (ew) sizeX else sizeZ, configuration.wall)
    }
}
internal class BaseLinking(data: PieceData) : BasePiece("base_linking", data) {
    init { orientation = Direction.SOUTH }
    override fun build(p: Placement) {
        for (x in 0..sizeX) for (y in 0..sizeY) for (z in 0..sizeZ) {
            if (y == 0 || y == sizeY || direction.axis == Direction.Axis.Z && (x == 0 || x == sizeX) ||
                direction.axis == Direction.Axis.X && (z == 0 || z == sizeZ)) p.put(configuration.wall, x, y, z)
            else if (!(y == sizeY - 1 && (direction.axis == Direction.Axis.Z && (z + 1) % 4 == 0 && (x == 1 || x == sizeX - 1) ||
                direction.axis == Direction.Axis.X && (x + 1) % 4 == 0 && (z == 1 || z == sizeZ - 1)))) p.put(Blocks.AIR.defaultBlockState(), x, y, z)
        }
    }
}

internal class BaseRoom(data: PieceData) : BasePiece("base_room", data) {
    val roomType = RoomType.entries[data.details.getIntOr("Room", 0)]
    private val nearEnd = data.details.getBooleanOr("Near", false)
    private val farEnd = data.details.getBooleanOr("Far", false)
    val deckTier = data.details.getIntOr("Tier", 0)
    override fun build(p: Placement) {
        val ew = direction.axis == Direction.Axis.X
        val maxX = if (ew) sizeZ else sizeX
        val maxZ = if (ew) sizeX else sizeZ
        p.random.nextInt(99)
        val floor = when (roomType) {
            RoomType.ENGINEERING, RoomType.CRYO -> state("steel_decoration_block")
            RoomType.MEDICAL -> Blocks.IRON_TRAPDOOR.defaultBlockState()
            RoomType.CONTROL -> baseSlab(6)
            else -> null
        }
        val entrance = when (roomType) {
            RoomType.MEDICAL -> baseTrapdoor(8)
            RoomType.CONTROL -> state("steel_decoration_block")
            else -> floor
        }
        for (x in 0..maxX) for (y in 0..sizeY) for (z in 0..maxZ) {
            val near = nearEnd && x == maxX
            val far = farEnd && x == 0
            val opening = if (maxX > 6) x > 2 && x < maxX - 2 else x > 1 && x < maxX - 1
            if (x == 0 || x == maxX || y == 0 || y == sizeY || z == maxZ) {
                if (entrance != null && y == 0 && z == 0 && opening && configuration.baseType != BaseType.TUNNELER) {
                    p.put(entrance, x, y, z); p.put(configuration.wall, x, y - 1, z)
                } else if (!((z == maxZ || near || far) && (y == 0 && (deckTier and 1) == 1 || y == sizeY && (deckTier and 2) == 2 || z == maxZ && (near ||
                    far))) || z == 0 && y == 0) {
                    p.put(configuration.wall, x, y, z)
                } else if (y == sizeY && (deckTier and 2) == 2 && configuration.hangar && z < 3 && (x == 0 || x == maxX)) p.put(configuration.wall, x, y, z)
            } else if ((x > 1 && x < maxX - 1 && z > 0 && z < maxZ - 1) || y > 1 && y < sizeY - 1 || roomType == RoomType.CRYO) {
                val pos = position(x, y, z)
                if (p.bounds.isInside(pos)) {
                    val state = contentState(x, y, z, maxX - 1, maxZ - 1, pos)
                    p.level.setBlock(pos, state, 2)
                    populate(p, pos)
                }
            } else if (configuration.baseType == BaseType.TUNNELER && (y == 1 || y == sizeY - 1)) {
                var meta = when { x == 1 -> 3; x == maxX - 1 -> 2; z == 0 -> 0; else -> 1 }
                meta = when (direction) { Direction.NORTH -> meta xor 3 xor (meta / 2); Direction.SOUTH -> meta xor (2 + meta / 2); Direction.EAST ->
                    meta xor 1; else -> meta }
                p.put(stairs(stairId, meta + if (y == 1) 0 else 4), x, y, z)
            } else p.put(if (y == 1 && floor != null && !(z == 0 && entrance != null && opening)) floor else Blocks.AIR.defaultBlockState(), x, y, z)
        }
        multiblocks(p, maxX, maxZ)
        if (roomType == RoomType.ENGINEERING) {
            val spawned = data.details.getLongArray("Schematics").orElseGet { LongArray(0) }.toMutableSet()
            val y = if (configuration.roomHeight <= 4) 2 else 3
            for (x in listOf(3, 6)) if (x < maxX) {
                val pos = position(x, y, maxZ - 1)
                if (p.bounds.isInside(pos) && spawned.add(pos.asLong())) {
                    val facing = if (direction.axis == Direction.Axis.X) direction.opposite else direction
                    val item = BuiltInRegistries.ITEM.getValue(Foundation.id(if (x == 3) "buggy_schematic" else "tier_2_rocket_schematic"))
                    val schematic = HangingSchematic(GadgetFeature.hangingSchematic.get(), p.level.level)
                    schematic.place(pos, facing, ItemStack(item))
                    p.level.addFreshEntity(schematic)
                }
            }
            data.details.putLongArray("Schematics", spawned.toLongArray())
        }
    }

    private fun multiblocks(p: Placement, maxX: Int, maxZ: Int) {
        if (roomType != RoomType.ENGINEERING && roomType != RoomType.CRYO) return
        val workbench = settlementBlock("rocket_assembler")
        val chamber = settlementBlock("cryogenic_chamber")
        val part = state("multiblock_part")
        for (x in 1 until maxX) for (y in 1 until sizeY) for (z in 0 until maxZ) {
            val type = when (contentState(x, y, z, maxX - 1, maxZ - 1, position(x, y, z)).block) {
                workbench -> MultiblockType.ROCKET_ASSEMBLER
                chamber -> MultiblockType.CRYO_CHAMBER
                else -> continue
            }
            val positions = if (type == MultiblockType.CRYO_CHAMBER) listOf(position(x, y + 1, z), position(x, y + 2, z))
            else buildList {
                for (dy in 1..2) for (dx in -1..1) for (dz in -1..1) if (dx == 0 || dz == 0) add(position(x + dx, y + dy, z + dz))
                add(position(x, y + 3, z))
            }
            for (pos in positions) if (p.bounds.isInside(pos)) p.level.setBlock(pos, part.setValue(MultiblockPartBlock.TYPE, type), 2)
        }
    }

    private fun populate(p: Placement, pos: BlockPos) {
        val semi = (((pos.y * 379 + pos.x) * 373 + pos.z) * 7) and 15
        when (val entity = p.level.getBlockEntity(pos)) {
            is CargoMachine -> if (!entity.unloading) {
                entity.locked = true
                repeat(4) { entity.addCargo(ItemStack(Items.POISONOUS_POTATO, 64)) }
                entity.addCargo(ItemStack(Items.ROTTEN_FLESH, 64))
                fun cargo(id: String, count: Int = 1) = entity.addCargo(ItemStack(BuiltInRegistries.ITEM.getValue(Foundation.id(id)), count))
                cargo("steel_pole", semi % 31 + 2)
                cargo("thermal_cloth", semi % 23 + 41)
                repeat(5) { entity.addCargo(CanisterItem.emptyCanister()) }
                when (configuration.baseType) {
                    BaseType.HUMANOID -> entity.addCargo(ItemStack(Items.GHAST_TEAR, 3))
                    BaseType.AVIAN -> cargo("strange_seed_1")
                    BaseType.TUNNELER -> cargo("strange_seed")
                }
            }
            is MagneticCraftingBlockEntity -> when (semi % 4) {
                1 -> listOf(1, 3).forEach { entity.grid.setItem(it, ItemStack(Items.IRON_INGOT)) }
                2 -> entity.grid.setItem(semi % 9, ItemStack(if (semi % 13 < 6) Items.CREEPER_HEAD else Items.ZOMBIE_HEAD))
                3 -> {
                    listOf(0, 1, 3).forEach { entity.grid.setItem(it, ItemStack(Items.IRON_INGOT)) }
                    listOf(4, 7).forEach { entity.grid.setItem(it, ItemStack(Items.STICK)) }
                }
            }
            is FluidTankBlockEntity -> entity.fill(FluidStack(SpaceFluids.BACTERIAL_SLUDGE.source.get(), 16000), FluidAction.EXECUTE)
            is BrewingStandBlockEntity -> listOf(Potions.POISON, Potions.WEAKNESS, Potions.HARMING).forEachIndexed { slot, potion ->
                entity.setItem(slot, ItemStack(Items.POTION).apply { set(DataComponents.POTION_CONTENTS, PotionContents(potion)) })
            }
            is EnergyStorageBlockEntity -> if (semi % 3 == 1) entity.inventory.setStackInSlot(1,
                ItemStack(BuiltInRegistries.ITEM.getValue(Foundation.id("battery"))))
        }
    }
}
