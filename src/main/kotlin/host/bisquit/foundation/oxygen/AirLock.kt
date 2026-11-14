package host.bisquit.foundation.oxygen

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.content.core.blocks.SealConnection
import host.bisquit.foundation.machine.MachineBlock
import host.bisquit.foundation.machine.MachineBlockEntity
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.HolderLookup
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket
import net.minecraft.sounds.SoundEvent
import net.minecraft.sounds.SoundSource
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.EnumProperty
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.shapes.CollisionContext

class AirLockFrameBlock(properties: Properties) : Block(properties) {
    override fun onPlace(state: BlockState, level: Level, pos: BlockPos, oldState: BlockState, moving: Boolean) {
        super.onPlace(state, level, pos, oldState, moving)
        AirLockController.framesChanged(level, state, oldState)
    }

    override fun onRemove(state: BlockState, level: Level, pos: BlockPos, newState: BlockState, moving: Boolean) {
        AirLockController.framesChanged(level, state, newState)
        super.onRemove(state, level, pos, newState, moving)
    }
}

class AirLockControllerBlock(properties: Properties) : MachineBlock(properties, OxygenMachines.AIR_LOCK) {
    override fun onPlace(state: BlockState, level: Level, pos: BlockPos, oldState: BlockState, moving: Boolean) {
        super.onPlace(state, level, pos, oldState, moving)
        AirLockController.framesChanged(level, state, oldState)
    }

    override fun setPlacedBy(level: Level, pos: BlockPos, state: BlockState, placer: LivingEntity?, stack: ItemStack) {
        super.setPlacedBy(level, pos, state, placer, stack)
        if (placer is Player) (level.getBlockEntity(pos) as? AirLockController)?.apply {
            owner = placer.gameProfile.name
            sync()
        }
    }

    override fun onRemove(state: BlockState, level: Level, pos: BlockPos, newState: BlockState, moving: Boolean) {
        if (!state.`is`(newState.block) && !level.isClientSide) (level.getBlockEntity(pos) as? AirLockController)?.clearOpening()
        AirLockController.framesChanged(level, state, newState)
        super.onRemove(state, level, pos, newState, moving)
    }
}

class AirLockSealBlock(properties: Properties) : Block(properties), PartialSealableBlock {
    init { registerDefaultState(defaultBlockState().setValue(CONNECTION, SealConnection.X)) }
    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) { builder.add(CONNECTION) }
    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext) = state.getValue(CONNECTION).shape
    override fun isSealed(level: BlockGetter, pos: BlockPos, state: BlockState, face: Direction) = true

    companion object { val CONNECTION: EnumProperty<SealConnection> = EnumProperty.create("connection", SealConnection::class.java) }
}

class AirLockController(pos: BlockPos, state: BlockState) : MachineBlockEntity(OxygenMachines.AIR_LOCK.get(), pos, state) {
    override val redstoneControl = false
    override val menuType = OxygenMachines.AIR_LOCK_MENU
    var redstoneActivation by saved(false)
    var playerDistanceActivation by saved(true)
    var playerDistanceSelection by saved(0)
    var playerNameMatches by saved(false)
    var invertSelection by saved(false)
    var horizontalMode by saved(false)
    var active by saved(false)
    var owner = ""
    var playerToOpenFor = ""
    private val seals = linkedSetOf<BlockPos>()
    private var lastOpening: Opening? = null
    private var cachedOpening: Opening? = null
    private var cachedVersion = -1L
    private var cachedHorizontal = false
    private var frameLoaded = true

    override fun tick() {
        val world = level ?: return
        if (ticks % 5 != 0L) return
        if (seals.any { pos -> !world.hasChunkAt(pos) || Direction.entries.any { !world.hasChunkAt(pos.relative(it)) } }) return
        var condition = redstoneActivation && world.hasNeighborSignal(blockPos)
        if ((condition || !redstoneActivation) && playerDistanceActivation) {
            val distance = DISTANCES[playerDistanceSelection.coerceIn(DISTANCES.indices)]
            val center = blockPos.center
            val players = world.getEntitiesOfClass(Player::class.java, AABB(center.add(-distance, -distance, -distance), center.add(distance, distance,
                distance)))
            condition = players.any { !playerNameMatches || it.gameProfile.name.equals(playerToOpenFor, ignoreCase = true) }
        }
        val close = if (invertSelection) condition else !condition
        val opening = opening()
        val shouldClose = close && opening != null
        if (!shouldClose || lastOpening != opening) clearOpening()
        if (shouldClose) fillOpening(opening)
        if (active != close) {
            active = close
            sync()
        }
        lastOpening = opening
    }

    private data class Opening(val cells: Set<BlockPos>, val connection: SealConnection)

    /** The frame's opening, searched again only after a frame or controller changed somewhere or the mode changed. */
    private fun opening(): Opening? {
        if (cachedVersion == frameVersion && cachedHorizontal == horizontalMode) return cachedOpening
        frameLoaded = true
        cachedOpening = findOpening()
        cachedHorizontal = horizontalMode
        cachedVersion = if (frameLoaded) frameVersion else -1
        return cachedOpening
    }

    private fun findOpening(): Opening? {
        val world = level ?: return null
        val found = linkedSetOf(blockPos)
        val queue = ArrayDeque<Pair<BlockPos, Int>>()
        queue.add(blockPos to 0)
        while (queue.isNotEmpty()) {
            val (pos, depth) = queue.removeFirst()
            if (depth >= 26) continue
            for (dx in -1..1) for (dy in (if (horizontalMode) 0..0 else -1..1)) for (dz in -1..1) {
                if (dx == 0 && dy == 0 && dz == 0) continue
                val next = pos.offset(dx, dy, dz)
                if (!horizontalMode && next.x != blockPos.x && next.z != blockPos.z) continue
                if (next in found) continue
                if (!world.hasChunkAt(next)) {
                    frameLoaded = false
                    continue
                }
                val block = world.getBlockState(next).block
                if (block is AirLockFrameBlock || block is AirLockControllerBlock) {
                    found.add(next)
                    queue.add(next to depth + 1)
                }
            }
        }
        val min = BlockPos(found.minOf { it.x }, found.minOf { it.y }, found.minOf { it.z })
        val max = BlockPos(found.maxOf { it.x }, found.maxOf { it.y }, found.maxOf { it.z })
        val dx = max.x - min.x
        val dy = max.y - min.y
        val dz = max.z - min.z
        if (dx + dy + dz > 24) return null
        val connection = when {
            horizontalMode && dy == 0 && dx > 1 && dz > 1 -> SealConnection.FLAT
            !horizontalMode && dx == 0 && dy > 1 && dz > 1 -> SealConnection.X
            !horizontalMode && dz == 0 && dy > 1 && dx > 1 -> SealConnection.Z
            else -> return null
        }
        val cells = linkedSetOf<BlockPos>()
        for (mutable in BlockPos.betweenClosed(min, max)) {
            val pos = mutable.immutable()
            val edge = when (connection) {
                SealConnection.FLAT -> pos.x == min.x || pos.x == max.x || pos.z == min.z || pos.z == max.z
                SealConnection.X -> pos.y == min.y || pos.y == max.y || pos.z == min.z || pos.z == max.z
                SealConnection.Z -> pos.x == min.x || pos.x == max.x || pos.y == min.y || pos.y == max.y
            }
            if (!edge) cells.add(pos)
        }
        val edges = when (connection) {
            SealConnection.FLAT -> listOf(
                found.count { it.x == min.x }, found.count { it.x == max.x },
                found.count { it.z == min.z }, found.count { it.z == max.z },
            )
            SealConnection.X -> listOf(
                found.count { it.z == min.z }, found.count { it.z == max.z },
                found.count { it.y == min.y }, found.count { it.y == max.y },
            )
            SealConnection.Z -> listOf(
                found.count { it.x == min.x }, found.count { it.x == max.x },
                found.count { it.y == min.y }, found.count { it.y == max.y },
            )
        }
        if (edges.any { it == 0 } || edges[0] != edges[1] || edges[2] != edges[3]) return null
        return Opening(cells, connection)
    }

    private fun fillOpening(opening: Opening) {
        val world = level ?: return
        var changed = false
        for (pos in opening.cells) {
            if (!world.hasChunkAt(pos)) continue
            val old = world.getBlockState(pos)
            if (old.isAir) {
                world.setBlockAndUpdate(pos, oxygenBlock("air_lock_seal").defaultBlockState().setValue(AirLockSealBlock.CONNECTION, opening.connection))
                seals.add(pos)
                changed = true
            }
        }
        if (changed) {
            world.playSound(null, blockPos, OPEN_SOUND, SoundSource.BLOCKS, 1f, 1f)
            setChanged()
        }
    }

    fun clearOpening() {
        val world = level ?: return
        var changed = false
        val sealedSide = seals.any { pos -> Direction.entries.any { world.hasChunkAt(pos.relative(it)) && world.getBlockState(pos.relative(it))
            .block is OxygenAirBlock } }
        for (pos in seals) {
            if (world.hasChunkAt(pos) && world.getBlockState(pos).block is AirLockSealBlock) {
                world.setBlockAndUpdate(pos, (if (sealedSide) oxygenBlock("breathable_air") else Blocks.AIR).defaultBlockState())
                RoomSealing.changed(world, pos)
                changed = true
            }
        }
        val loaded = seals.filter(world::hasChunkAt).toSet()
        if (seals.removeAll(loaded)) setChanged()
        if (changed) {
            world.playSound(null, blockPos, CLOSE_SOUND, SoundSource.BLOCKS, 1f, 1f)
            setChanged()
        }
    }

    fun sync() {
        setChanged()
        level?.sendBlockUpdated(blockPos, blockState, blockState, 2)
    }

    override fun saveAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.saveAdditional(tag, registries)
        tag.putString("Owner", owner)
        tag.putString("Player", playerToOpenFor)
        tag.putLongArray("Seals", seals.map(BlockPos::asLong))
    }

    override fun loadAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.loadAdditional(tag, registries)
        owner = tag.getString("Owner")
        playerToOpenFor = tag.getString("Player")
        seals.clear()
        tag.getLongArray("Seals").forEach { seals.add(BlockPos.of(it)) }
    }


    companion object {
        val DISTANCES = listOf(1.0, 2.0, 5.0, 10.0)

        /** Bumped whenever a frame or controller block appears or disappears on the server; cached openings compare against it. */
        private var frameVersion = 0L

        fun framesChanged(level: Level, state: BlockState, other: BlockState) {
            if (!level.isClientSide && !state.`is`(other.block)) frameVersion++
        }
        private val OPEN_SOUND = SoundEvent.createVariableRangeEvent(Foundation.id("player.openairlock"))
        private val CLOSE_SOUND = SoundEvent.createVariableRangeEvent(Foundation.id("player.closeairlock"))
    }
}
