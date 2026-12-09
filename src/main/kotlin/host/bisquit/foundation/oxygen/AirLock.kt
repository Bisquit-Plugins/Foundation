package host.bisquit.foundation.oxygen

import com.mojang.serialization.Codec
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.content.core.blocks.SealConnection
import host.bisquit.foundation.machine.MachineBlock
import host.bisquit.foundation.machine.MachineBlockEntity
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.server.level.ServerLevel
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
import net.minecraft.world.level.storage.ValueInput
import net.minecraft.world.level.storage.ValueOutput
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import net.minecraft.world.phys.shapes.CollisionContext
import java.util.WeakHashMap

class AirLockFrameBlock(properties: Properties) : Block(properties) {
    override fun onPlace(state: BlockState, level: Level, pos: BlockPos, oldState: BlockState, moving: Boolean) {
        super.onPlace(state, level, pos, oldState, moving)
        if (!oldState.`is`(this)) AirLockController.framesChanged(level)
    }

    override fun affectNeighborsAfterRemoval(state: BlockState, level: ServerLevel, pos: BlockPos, moving: Boolean) {
        AirLockController.framesChanged(level)
        super.affectNeighborsAfterRemoval(state, level, pos, moving)
    }
}

class AirLockControllerBlock(properties: Properties) : MachineBlock(properties, OxygenMachines.AIR_LOCK) {
    override fun onPlace(state: BlockState, level: Level, pos: BlockPos, oldState: BlockState, moving: Boolean) {
        super.onPlace(state, level, pos, oldState, moving)
        if (!oldState.`is`(this)) AirLockController.framesChanged(level)
    }

    override fun setPlacedBy(level: Level, pos: BlockPos, state: BlockState, placer: LivingEntity?, stack: ItemStack) {
        super.setPlacedBy(level, pos, state, placer, stack)
        if (placer is Player) (level.getBlockEntity(pos) as? AirLockController)?.apply {
            owner = placer.plainTextName
            sync()
        }
    }

    override fun affectNeighborsAfterRemoval(state: BlockState, level: ServerLevel, pos: BlockPos, moving: Boolean) {
        AirLockController.framesChanged(level)
        super.affectNeighborsAfterRemoval(state, level, pos, moving)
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
    var active by saved(false)
    var owner = ""
    var playerToOpenFor = ""
    private val seals = linkedSetOf<BlockPos>()
    private var lastOpening: Opening? = null
    private var cachedOpening: Opening? = null
    private var cachedVersion = -1L
    private var frameLoaded = true

    override fun tick() {
        val world = level ?: return
        if (ticks % 5 != 0L) return
        if (seals.any { pos -> !world.hasChunkAt(pos) || Direction.entries.any { !world.hasChunkAt(pos.relative(it)) } }) return
        var condition = redstoneActivation && world.hasNeighborSignal(blockPos)
        if ((condition || !redstoneActivation) && playerDistanceActivation) {
            val distance = DISTANCES[playerDistanceSelection.coerceIn(DISTANCES.indices)]
            val center = Vec3.atCenterOf(blockPos)
            val players = world.getEntitiesOfClass(Player::class.java, AABB(center.add(-distance, -distance, -distance), center.add(distance, distance,
                distance)))
            condition = players.any { !playerNameMatches || it.plainTextName.equals(playerToOpenFor, ignoreCase = true) }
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

    /** The frame's opening, searched again only after a frame or controller changed somewhere in this level. */
    private fun opening(): Opening? {
        val version = frameVersions[level] ?: 0L
        if (cachedVersion == version) return cachedOpening
        frameLoaded = true
        cachedOpening = findOpening()
        cachedVersion = if (frameLoaded) version else -1
        return cachedOpening
    }

    /** The first of the three planes through the controller (two upright, one flat) whose frame encloses a valid opening. */
    private fun findOpening(): Opening? = listOf(Direction.Axis.X, Direction.Axis.Z, Direction.Axis.Y).firstNotNullOfOrNull(::findOpening)

    /** The opening framed in the plane through the controller across [axis], if its frame is a complete rectangle. */
    private fun findOpening(axis: Direction.Axis): Opening? {
        val world = level ?: return null
        val found = linkedSetOf(blockPos)
        val queue = ArrayDeque<Pair<BlockPos, Int>>()
        queue.add(blockPos to 0)
        while (queue.isNotEmpty()) {
            val (pos, depth) = queue.removeFirst()
            if (depth >= 26) continue
            for (dx in -1..1) for (dy in -1..1) for (dz in -1..1) {
                if (dx == 0 && dy == 0 && dz == 0 || axis.choose(dx, dy, dz) != 0) continue
                val next = pos.offset(dx, dy, dz)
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
        val (first, second) = Direction.Axis.entries.filter { it != axis }
        if (max.get(first) - min.get(first) < 2 || max.get(second) - min.get(second) < 2) return null
        if (max.get(first) - min.get(first) + max.get(second) - min.get(second) > 24) return null
        val edges = listOf(min.get(first), max.get(first)).map { at -> found.count { it.get(first) == at } } +
            listOf(min.get(second), max.get(second)).map { at -> found.count { it.get(second) == at } }
        if (edges.any { it == 0 } || edges[0] != edges[1] || edges[2] != edges[3]) return null
        val cells = BlockPos.betweenClosed(min, max).map { it.immutable() }.filter { pos ->
            pos.get(first) != min.get(first) && pos.get(first) != max.get(first) && pos.get(second) != min.get(second) && pos.get(second) != max.get(second)
        }.toCollection(linkedSetOf())
        val connection = when (axis) {
            Direction.Axis.X -> SealConnection.X
            Direction.Axis.Z -> SealConnection.Z
            Direction.Axis.Y -> SealConnection.FLAT
        }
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

    override fun preRemoveSideEffects(pos: BlockPos, state: BlockState) {
        clearOpening()
        super.preRemoveSideEffects(pos, state)
    }

    override fun saveAdditional(output: ValueOutput) {
        super.saveAdditional(output)
        output.putString("Owner", owner)
        output.putString("Player", playerToOpenFor)
        output.store("Seals", Codec.LONG_STREAM, seals.stream().mapToLong(BlockPos::asLong))
    }

    override fun loadAdditional(input: ValueInput) {
        super.loadAdditional(input)
        owner = input.getStringOr("Owner", "")
        playerToOpenFor = input.getStringOr("Player", "")
        seals.clear()
        input.read("Seals", Codec.LONG_STREAM).ifPresent { saved -> saved.forEach { seals.add(BlockPos.of(it)) } }
    }

    companion object {
        val DISTANCES = listOf(1.0, 2.0, 5.0, 10.0)

        /** Bumped whenever a frame or controller block appears or disappears in a server level; cached openings compare against it. */
        private val frameVersions = WeakHashMap<Level, Long>()

        fun framesChanged(level: Level) {
            if (!level.isClientSide) frameVersions.merge(level, 1L, Long::plus)
        }
        private val OPEN_SOUND = SoundEvent.createVariableRangeEvent(Foundation.id("player.openairlock"))
        private val CLOSE_SOUND = SoundEvent.createVariableRangeEvent(Foundation.id("player.closeairlock"))
    }
}
