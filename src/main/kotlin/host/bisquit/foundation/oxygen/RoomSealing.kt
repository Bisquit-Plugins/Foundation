package host.bisquit.foundation.oxygen

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.Level
import net.minecraft.world.level.LevelAccessor
import net.minecraft.world.level.ChunkPos
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.LiquidBlock
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.Vec3
import host.bisquit.foundation.admin.AdminConfig
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap
import it.unimi.dsi.fastutil.longs.LongOpenHashSet
import java.util.WeakHashMap

internal class SealedRoom {
    val members = linkedSetOf<OxygenSealer>()
    var cells = setOf<BlockPos>()
    var sealedCells = setOf<BlockPos>()
    var observed = setOf<BlockPos>()
    var chunks = LongArray(0)
    var sealed = false
    var retired = false
    var job: SealWork? = null
}

internal interface SealWork {
    var cancelled: Boolean
    /** One face check or one block change. Returns true when this job has finished. */
    fun step(): Boolean
}

/** Server-thread pressure searches and block changes share a bounded per-level work queue. */
object RoomSealing {
    private class Rooms {
        val sealers = linkedSetOf<OxygenSealer>()
        val rooms = linkedSetOf<SealedRoom>()
        val index = mutableMapOf<BlockPos, MutableSet<SealedRoom>>()
        val chunkRooms = Long2ObjectOpenHashMap<MutableSet<SealedRoom>>()
        val edges = linkedSetOf<BlockPos>()
        val dirty = linkedSetOf<SealedRoom>()
        val jobs = ArrayDeque<SealWork>()
        val availability = mutableMapOf<OxygenSealer, Boolean>()
        var changing = false

        /** Work left this tick; whole-room bookkeeping can overdraw it, and the debt delays the following ticks. */
        var budget = 0

        /** Charges set work over [cells] cells; a search step does several block and set lookups, so it counts as eight cells. */
        fun charge(cells: Int) { budget -= cells / 8 }

        /** Searches started by unindexed edges; a seed one of them still has queued needs no search of its own. */
        val recoveries = mutableListOf<Recover>()
    }

    private val levels = WeakHashMap<Level, Rooms>()

    /** Steps per tick; neighbor notifications take at most half of it, so a flood of block changes never starves the searches. */
    private const val WORK_PER_TICK = OxygenSealer.BLOCK_BUDGET

    /** Ticks between routine rechecks of a room; neighbor notifications already catch broken walls when edge checks are on. */
    private fun recheckDelay() = if (AdminConfig.enableSealerEdgeChecks.get()) 1200 else 75

    fun add(sealer: OxygenSealer) {
        val world = sealer.level ?: return
        if (world.isClientSide) return
        val state = levels.getOrPut(world, ::Rooms)
        state.sealers.add(sealer)
        sealer.cooldown = 126 + state.sealers.size
    }

    fun remove(sealer: OxygenSealer) {
        val world = sealer.level ?: return
        if (world.isClientSide) return
        val state = levels[world] ?: return
        state.sealers.remove(sealer)
        state.availability.remove(sealer)
        sealer.room?.let { room ->
            room.members.remove(sealer)
            state.dirty.add(room)
        }
        sealer.room = null
    }

    fun update(sealer: OxygenSealer) {
        val world = sealer.level ?: return
        val state = levels.getOrPut(world, ::Rooms)
        state.sealers.add(sealer)
        val previous = state.availability.put(sealer, sealer.available)
        val room = sealer.room
        if (room != null) {
            if (previous != sealer.available) state.dirty.add(room)
            if (room.members.firstOrNull() === sealer && room.job == null && --sealer.cooldown <= 0) state.dirty.add(room)
        } else if (sealer.sealed && !sealer.available || --sealer.cooldown <= 0 && sealer.available) {
            val fresh = SealedRoom()
            fresh.members.add(sealer)
            sealer.room = fresh
            state.rooms.add(fresh)
            if (sealer.sealed && !sealer.available && world is ServerLevel) {
                val recovery = Recover(world, state, fresh, listOf(sealer.blockPos.above()), true)
                fresh.job = recovery
                state.jobs.add(recovery)
            } else state.dirty.add(fresh)
        }
    }

    /**
     * Coalesces neighbor notifications; our own queued replacements never schedule another search. A change to a block a
     * room observed rechecks that room at once; other changes queue behind each other to look for air to recover.
     */
    fun changed(level: Level, pos: BlockPos) {
        if (level.isClientSide || !AdminConfig.enableSealerEdgeChecks.get()) return
        val state = levels[level] ?: return
        if (state.changing) return
        val rooms = state.index[pos]
        if (rooms != null) state.dirty.addAll(rooms) else state.edges.add(pos.immutable())
    }

    fun tick(level: ServerLevel) {
        val state = levels[level] ?: return
        if (level.gameTime % 20L == 0L) OxygenNetwork.sendTraces(level, state.sealers)
        state.budget = minOf(state.budget + WORK_PER_TICK, WORK_PER_TICK)
        val edges = state.edges.iterator()
        while (state.budget > WORK_PER_TICK / 2 && edges.hasNext()) {
            val edge = edges.next()
            edges.remove()
            val affected = state.index[edge].orEmpty()
            state.dirty.addAll(affected)
            state.budget--
            if (affected.isEmpty()) {
                state.recoveries.removeIf { !it.searching }
                val seeds = (listOf(edge) + Direction.entries.map(edge::relative)).filter { seed ->
                    level.hasChunkAt(seed) && level.getBlockState(seed).block is OxygenAirBlock && state.recoveries.none { it.waits(seed) }
                }
                if (seeds.isNotEmpty()) {
                    val recovery = Recover(level, state, null, seeds, true)
                    state.recoveries.add(recovery)
                    state.jobs.add(recovery)
                }
            }
        }
        val dirty = state.dirty.toList()
        state.dirty.clear()
        dirty.filterNot { it.retired }.forEach { room ->
            room.job?.cancelled = true
            val head = room.members.firstOrNull { it.available }
            val job = if (head != null) Scan(level, state, room, head)
            else Replace(level, state, room, room.cells, false, false)
            room.job = job
            room.members.forEach { it.checking = true }
            state.jobs.add(job)
        }
        while (state.budget > 0) {
            val work = state.jobs.firstOrNull() ?: return
            state.budget--
            if (work.cancelled || work.step()) state.jobs.removeFirst()
        }
    }

    fun clear(level: Level) { if (!level.isClientSide) levels.remove(level) }

    fun chunkChanged(level: LevelAccessor, chunk: ChunkPos) {
        if (level !is ServerLevel) return
        val state = levels[level] ?: return
        state.chunkRooms[chunk.toLong()]?.filter { !it.retired }?.forEach { room ->
            room.job?.cancelled = true
            room.job = null
            state.dirty.add(room)
        }
    }

    /**
     * Air reaching [pos] from pressurized cells: the cell itself, or for a position inside a partial block, cells
     * within five blocks through its unsealed faces.
     */
    fun airAt(level: Level, pos: Vec3): Air {
        val origin = BlockPos.containing(pos)
        if (!level.hasChunkAt(origin)) return Air.NONE
        val start = level.getBlockState(origin)
        if (start.block is OxygenAirBlock) return start.oxygenAir
        if (start.isAir || start.block is LiquidBlock) return Air.NONE
        val queue = ArrayDeque<BlockPos>()
        val distances = hashMapOf(origin to 0)
        queue.add(origin)
        var air = Air.NONE
        while (queue.isNotEmpty()) {
            val blockPos = queue.removeFirst()
            val distance = distances.getValue(blockPos)
            val state = if (blockPos === origin) start else level.getBlockState(blockPos)
            if (state.block is OxygenAirBlock) {
                air = maxOf(air, state.oxygenAir)
                if (air == Air.CONDITIONED) return air
                continue
            }
            if (state.isAir || state.block is LiquidBlock || distance >= 5) continue
            for (side in Direction.entries) {
                if (SealableBlocks.seals(level, blockPos, side)) continue
                val next = blockPos.relative(side)
                if (next !in distances && level.hasChunkAt(next)) {
                    distances[next] = distance + 1
                    queue.add(next)
                }
            }
        }
        return air
    }

    private val BlockState.oxygenAir get() = if (getValue(OxygenAirBlock.THERMAL)) Air.CONDITIONED else Air.BREATHABLE

    private fun index(state: Rooms, room: SealedRoom) {
        room.observed.forEach { state.index.getOrPut(it, ::linkedSetOf).add(room) }
        room.chunks = room.observed.mapTo(LongOpenHashSet()) { ChunkPos.asLong(it) }.toLongArray()
        room.chunks.forEach { state.chunkRooms.computeIfAbsent(it) { linkedSetOf() }.add(room) }
        state.charge(room.observed.size)
    }

    private fun unindex(state: Rooms, room: SealedRoom) {
        room.observed.forEach { pos ->
            state.index[pos]?.let { rooms -> if (rooms.remove(room) && rooms.isEmpty()) state.index.remove(pos) }
        }
        room.chunks.forEach { chunk ->
            state.chunkRooms[chunk]?.let { rooms -> if (rooms.remove(room) && rooms.isEmpty()) state.chunkRooms.remove(chunk) }
        }
        room.chunks = LongArray(0)
        state.charge(room.observed.size)
    }

    private fun change(level: ServerLevel, state: Rooms, pos: BlockPos, next: BlockState) {
        state.changing = true
        try { level.setBlock(pos, next, 2) } finally { state.changing = false }
    }

    private class Scan(val level: ServerLevel, val state: Rooms, val room: SealedRoom, val head: OxygenSealer) : SealWork {
        override var cancelled = false
        private val members = linkedSetOf(head)
        private val visited = linkedSetOf<BlockPos>()
        private val checked = hashSetOf<BlockPos>()
        private val observed = linkedMapOf<BlockPos, BlockState>()
        private val queue = ArrayDeque<BlockPos>()
        private val parents = mutableMapOf<BlockPos, BlockPos>()
        private var leak: BlockPos? = null
        private var remaining = OxygenSealer.BLOCK_BUDGET
        private var current: BlockPos? = null
        private var side = 0
        private var validating: Iterator<Map.Entry<BlockPos, BlockState>>? = null
        private var failed = false

        init {
            val vent = head.blockPos.above()
            parents[vent] = head.blockPos
            visited.add(vent)
            checked.add(vent)
            observed[vent] = level.getBlockState(vent)
            queue.add(vent)
        }

        override fun step(): Boolean {
            val validation = validating
            if (validation != null) {
                if (validation.hasNext()) {
                    val entry = validation.next()
                    if (!level.hasChunkAt(entry.key) || level.getBlockState(entry.key) != entry.value) {
                        state.dirty.add(room)
                        return true
                    }
                    return false
                }
                finish()
                return true
            }
            if (failed || current == null && queue.isEmpty()) {
                validating = observed.entries.iterator()
                return false
            }
            val pos = current ?: queue.removeFirst().also { current = it; side = 0 }
            val direction = Direction.entries[side++]
            if (side == Direction.entries.size) current = null
            if (SealableBlocks.seals(level, pos, direction)) return false
            val next = pos.relative(direction)
            if (next in checked) return false
            if (level.isOutsideBuildHeight(next) || next.x !in -30000000 until 30000000 || next.z !in -30000000 until 30000000) {
                failed = true
                parents[next] = pos
                leak = next
                return false
            }
            if (!level.hasChunkAt(next)) {
                checked.add(next)
                return false
            }
            val block = level.getBlockState(next)
            observed.putIfAbsent(next, block)
            val sealer = level.getBlockEntity(next) as? OxygenSealer
            val pass = !SealableBlocks.seals(level, next, direction.opposite)
            if (remaining <= 0) {
                if (pass) {
                    failed = true
                    parents[next] = pos
                    leak = next
                } else checked.add(next)
                return false
            }
            remaining--
            if (sealer != null) {
                if (direction == Direction.DOWN) {
                    checked.add(next)
                    if (members.add(sealer) && sealer.available) remaining += OxygenSealer.BLOCK_BUDGET
                }
                return false
            }
            if (!pass) {
                if (Direction.entries.all { SealableBlocks.seals(level, next, it) }) checked.add(next)
                else remaining--
                return false
            }
            checked.add(next)
            visited.add(next)
            parents[next] = pos
            queue.add(next)
            return false
        }

        private fun finish() {
            if (room.retired) return
            val oldRooms = (members.mapNotNull { it.room } + room).distinct()
            val previousCells = oldRooms.flatMap { it.cells }.toSet()
            state.charge(previousCells.size + visited.size)
            val displaced = oldRooms.flatMap { it.members }.filter { it !in members && !it.isRemoved }
            oldRooms.forEach { old ->
                unindex(state, old)
                if (old !== room) {
                    old.retired = true
                    old.job?.cancelled = true
                    state.rooms.remove(old)
                }
            }
            room.members.clear()
            room.members.addAll(members.filter { !it.isRemoved })
            room.cells = visited.toSet()
            room.observed = (observed.keys + checked).toSet()
            room.members.forEach { it.room = room }
            index(state, room)
            val sealed = !failed && room.members.any { it.available }
            room.members.forEach { sealer ->
                sealer.leakTrace = if (sealed) emptyList() else leak?.let { routeTo(it, sealer) } ?: emptyList()
            }
            if (sealed) room.sealedCells = room.cells
            val changes = previousCells + room.cells
            val replacement = Replace(level, state, room, changes, sealed, members.any { it.available && it.thermal })
            room.job = replacement
            state.jobs.add(replacement)
            if (!sealed) state.jobs.add(Recover(level, state, room, listOf(visited.first()), false))
            displaced.forEach { sealer ->
                val separate = SealedRoom()
                separate.members.add(sealer)
                sealer.room = separate
                state.rooms.add(separate)
                state.dirty.add(separate)
            }
        }

        private fun routeTo(end: BlockPos, sealer: OxygenSealer): List<BlockPos> {
            val spine = generateSequence(end) { parents[it] }.toList().asReversed()
            val route = if (sealer === head) spine else {
                val toHead = generateSequence(sealer.blockPos.above()) { parents[it] }.toList()
                val junction = toHead.indexOfFirst { it in spine }
                if (junction < 0) return emptyList()
                listOf(sealer.blockPos) + toHead.take(junction) + spine.drop(spine.indexOf(toHead[junction]))
            }
            val opening = route.indexOfFirst { it != sealer.blockPos && it !in room.sealedCells }
            val visible = if (room.sealedCells.isNotEmpty() && opening >= 0) route.take(opening + 1) else route
            return visible.take(OxygenNetwork.MAX_ROUTE)
        }
    }

    private class Replace(
        val level: ServerLevel, val state: Rooms, val room: SealedRoom, cells: Set<BlockPos>, val sealed: Boolean, val thermal: Boolean,
    ) : SealWork {
        override var cancelled = false
        private val pending = cells.iterator()
        private val torches = linkedSetOf<BlockPos>()
        private var torchUpdates: Iterator<BlockPos>? = null

        override fun step(): Boolean {
            if (pending.hasNext()) {
                val pos = pending.next()
                if (!level.hasChunkAt(pos)) return false
                val old = level.getBlockState(pos)
                val pressurize = sealed && pos in room.cells
                val protected = state.index[pos]?.any { it !== room && it.sealed && pos in it.cells } == true
                val next = when {
                    old.block is OxygenAirBlock && !pressurize && !protected ->
                        if (old.`is`(oxygenBlock("bright_breathable_air"))) oxygenBlock("bright_air").defaultBlockState() else Blocks.AIR.defaultBlockState()
                    pressurize && old.isAir -> {
                        val bright = old.`is`(oxygenBlock("bright_air")) || old.`is`(oxygenBlock("bright_breathable_air"))
                        oxygenBlock(if (bright) "bright_breathable_air" else "breathable_air").defaultBlockState().setValue(OxygenAirBlock.THERMAL, thermal)
                    }
                    !pressurize && !protected && old.`is`(Blocks.FIRE) -> Blocks.AIR.defaultBlockState()
                    else -> old
                }
                if (old != next) change(level, state, pos, next)
                if (OxygenTorches.isTorch(old)) torches.add(pos)
                return false
            }
            val updates = torchUpdates ?: torches.iterator().also { torchUpdates = it }
            if (updates.hasNext()) {
                OxygenTorches.update(level, updates.next())
                return false
            }
            room.sealed = sealed
            room.job = null
            room.members.forEach {
                it.sealed = sealed
                if (sealed) it.leakTrace = emptyList()
                it.checking = false
                it.roomSize = room.cells.size
                it.cooldown = recheckDelay() + state.sealers.size
            }
            if (room.members.isEmpty()) {
                unindex(state, room)
                room.retired = true
                state.rooms.remove(room)
            }
            return true
        }
    }

    /** Reconstructs persisted pressure through breathable air and partial blocks, without flooding ordinary air. */
    private class Recover(val level: ServerLevel, val state: Rooms, val room: SealedRoom?, seeds: List<BlockPos>, val trySealers: Boolean) : SealWork {
        override var cancelled = false
        private val queue = ArrayDeque(seeds)
        private val waiting = seeds.toHashSet()
        private val visited = seeds.toMutableSet()
        private val cells = linkedSetOf<BlockPos>()
        private val members = linkedSetOf<OxygenSealer>()
        private var pending: Iterator<BlockPos>? = null
        private var done = false

        val searching get() = !done && pending == null

        /** Whether [pos] is queued and will still be read in its current state. */
        fun waits(pos: BlockPos) = pos in waiting

        override fun step(): Boolean {
            val replacements = pending
            if (replacements != null) {
                if (!replacements.hasNext()) {
                    room?.takeIf { it.job === this }?.let {
                        it.job = null
                        it.sealed = false
                        it.members.forEach { sealer -> sealer.sealed = false; sealer.checking = false }
                    }
                    done = true
                    return true
                }
                val pos = replacements.next()
                if (!level.hasChunkAt(pos) || protected(pos)) return false
                val block = level.getBlockState(pos)
                if (block.block is OxygenAirBlock) {
                    val next = if (block.`is`(oxygenBlock("bright_breathable_air"))) oxygenBlock("bright_air") else Blocks.AIR
                    change(level, state, pos, next.defaultBlockState())
                } else if (block.`is`(Blocks.FIRE)) {
                    change(level, state, pos, Blocks.AIR.defaultBlockState())
                } else OxygenTorches.update(level, pos)
                return false
            }
            val pos = queue.removeFirstOrNull()?.also(waiting::remove)
            if (pos == null) {
                val head = if (trySealers) members.firstOrNull { it.available } else null
                if (head != null) {
                    val restored = room ?: head.room ?: SealedRoom().also { state.rooms.add(it) }
                    state.charge(restored.cells.size + cells.size)
                    restored.cells = restored.cells + cells
                    restored.members.addAll(members)
                    restored.members.forEach { it.room = restored }
                    state.dirty.add(restored)
                    done = true
                    return true
                }
                pending = cells.iterator()
                return false
            }
            if (!level.hasChunkAt(pos) || protected(pos)) return false
            cells.add(pos)
            for (side in Direction.entries) {
                if (SealableBlocks.seals(level, pos, side)) continue
                val next = pos.relative(side)
                if (level.isOutsideBuildHeight(next) || !level.hasChunkAt(next)) continue
                if (side == Direction.DOWN) (level.getBlockEntity(next) as? OxygenSealer)?.let { members.add(it) }
                val block = level.getBlockState(next)
                if (block.block !is OxygenAirBlock && block.isAir) continue
                if (!SealableBlocks.seals(level, next, side.opposite) && visited.add(next)) {
                    queue.add(next)
                    waiting.add(next)
                }
            }
            return false
        }

        private fun protected(pos: BlockPos) = state.index[pos]?.any { it !== room && !it.retired && pos in it.cells } == true
    }
}

