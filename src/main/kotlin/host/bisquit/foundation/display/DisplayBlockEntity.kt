package host.bisquit.foundation.display

import host.bisquit.foundation.display.client.DisplayClient
import host.bisquit.foundation.machine.renderUpdatePacket
import host.bisquit.foundation.utility.TelemetryBlockEntity
import host.bisquit.foundation.utility.TelemetryData
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.HolderLookup
import net.minecraft.nbt.CompoundTag
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.ChunkPos
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.properties.BooleanProperty
import net.minecraft.world.level.storage.ValueInput
import net.minecraft.world.level.storage.ValueOutput
import net.neoforged.fml.loading.FMLEnvironment
import kotlin.jvm.optionals.getOrNull

internal enum class Edge(val property: BooleanProperty) {
    UP(DisplayBlock.UP), DOWN(DisplayBlock.DOWN), LEFT(DisplayBlock.LEFT), RIGHT(DisplayBlock.RIGHT);

    val opposite get() = when (this) { UP -> DOWN; DOWN -> UP; LEFT -> RIGHT; RIGHT -> LEFT }
    val perpendicular get() = if (this == UP || this == DOWN) listOf(LEFT, RIGHT) else listOf(UP, DOWN)
    fun direction(facing: Direction) = when (this) {
        UP -> Direction.UP; DOWN -> Direction.DOWN
        LEFT -> if (facing.axis.isHorizontal) facing.counterClockWise else Direction.WEST
        RIGHT -> if (facing.axis.isHorizontal) facing.clockWise else Direction.EAST
    }
}

/** Connection flags describe tentative joins; distances describe the last verified complete rectangle. */
class DisplayBlockEntity(pos: BlockPos, state: BlockState) : BlockEntity(DisplayFeature.SCREEN.get(), pos, state) {
    var channel = 0
        private set
    private val connected = BooleanArray(4)
    private val distances = IntArray(4)
    val facing get() = blockState.getValue(DisplayBlock.FACING)
    val connectionsUp get() = distances[Edge.UP.ordinal]
    val connectionsDown get() = distances[Edge.DOWN.ordinal]
    val connectionsLeft get() = distances[Edge.LEFT.ordinal]
    val connectionsRight get() = distances[Edge.RIGHT.ordinal]
    val width get() = connectionsLeft + connectionsRight + 1
    val height get() = connectionsUp + connectionsDown + 1
    val isCorner get() = connectionsLeft == 0 && connectionsUp == 0
    val corner get() = at(-connectionsLeft, -connectionsUp)
    var telemetry = TelemetryData()
        private set
    internal var portrait: TelemetryPortrait? = null
        private set
    internal var mapPixels: IntArray? = null
    private var mapTick = Long.MIN_VALUE
    private var mapSamples: MapSamples? = null
    private var mapRow = DisplayMap.SIZE
    private var telemetryUnit: TelemetryBlockEntity? = null
    private var telemetrySearch = -TELEMETRY_SEARCH
    private var validateOnTick = true
    private var breaking = false

    private fun at(x: Int, down: Int) = blockPos.relative(Edge.RIGHT.direction(facing), x).below(down)
    private fun screen(pos: BlockPos): DisplayBlockEntity? {
        val world = level ?: return null
        if (!world.hasChunkAt(pos)) return null
        return (world.getBlockEntity(pos) as? DisplayBlockEntity)?.takeIf { !it.breaking && !it.isRemoved && it.facing == facing }
    }
    private fun neighbor(edge: Edge) = screen(blockPos.relative(edge.direction(facing)))
    private fun flag(edge: Edge) = connected[edge.ordinal]
    private fun distance(edge: Edge) = distances[edge.ordinal]
    private fun set(edge: Edge, value: Boolean) { connected[edge.ordinal] = value }

    fun changeChannel() {
        if (level?.isClientSide != false) return
        channel = (channel + 1) % CHANNELS
        if (facing.axis.isHorizontal) {
            val edge = listOf(Edge.RIGHT, Edge.LEFT, Edge.UP, Edge.DOWN).firstOrNull { !flag(it) && canJoin(it) }
            if (edge != null) {
                val across = edge.perpendicular
                for (offset in -distance(across[0])..distance(across[1])) {
                    val tile = screen(blockPos.relative(across[1].direction(facing), offset)) ?: continue
                    tile.set(edge, true)
                    tile.neighbor(edge)?.let { tile.connect(edge, it) }
                }
            }
        }
        refreshConnections()
        sync()
    }

    private fun canJoin(edge: Edge): Boolean {
        val other = neighbor(edge) ?: return false
        if (edge.perpendicular.any { distance(it) != other.distance(it) }) return false
        if (edge.perpendicular.sumOf(::distance) > 0) return true
        return distance(edge.opposite) == 0 && other.distance(edge) == 0
    }

    private fun connect(edge: Edge, other: DisplayBlockEntity): Boolean {
        if (other.flag(edge.opposite)) return true
        if ((edge == Edge.LEFT || edge == Edge.RIGHT) && edge.perpendicular.any { other.flag(it) && !flag(it) }) return false
        other.set(edge.opposite, true)
        edge.perpendicular.filter(::flag).forEach { other.set(it, other.neighbor(it) != null) }
        other.refreshConnections(false)
        if (edge.perpendicular.any { flag(it) != other.flag(it) }) {
            other.set(edge.opposite, false)
            return false
        }
        return true
    }

    fun refreshConnections(rebuild: Boolean = true) {
        if (level?.isClientSide != false || breaking) return
        val world = level ?: return
        if (rebuild && members().any { !world.hasChunkAt(it) }) return
        if (facing.axis.isVertical) { reset(); return }
        val neighbors = Edge.entries.associateWith { if (flag(it)) neighbor(it) else null }
        Edge.entries.forEach { if (flag(it) && neighbors[it] == null) set(it, false) }
        Edge.entries.forEach { edge ->
            if (flag(edge)) set(edge, neighbors[edge]?.let { connect(edge, it) } == true)
        }
        if (rebuild) checkSize()
    }

    private fun count(edge: Edge, limit: Int): Int {
        var tile = this
        var count = 0
        while (count < limit && tile.flag(edge)) {
            val next = tile.neighbor(edge) ?: break
            tile = next
            count++
        }
        return count
    }

    private fun checkSize() {
        var up = count(Edge.UP, MAX_SIZE - 1)
        var down = count(Edge.DOWN, MAX_SIZE - 1 - up)
        val limit = if (up + down == 0) 1 else MAX_SIZE - 1
        var left = count(Edge.LEFT, limit)
        var right = count(Edge.RIGHT, limit - left)
        if (left + right == 0 && up + down > 0) {
            if (up > 0 && neighbor(Edge.UP)?.flag(Edge.UP) == false) { up = 1; down = 0 }
            else { up = 0; down = if (neighbor(Edge.DOWN)?.flag(Edge.DOWN) == false) 1 else 0 }
        }
        if (up + down == 0 && left + right > 0) {
            if (left > 0 && neighbor(Edge.LEFT)?.flag(Edge.LEFT) == false) {
                if (right == 0 || (neighbor(Edge.RIGHT)?.connectionsLeft ?: 0) == 0) { left = 1; right = 0 }
                else { left = 0; right = 1 }
            } else { left = 0; right = if (neighbor(Edge.RIGHT)?.flag(Edge.RIGHT) == false) 1 else 0 }
        }
        mapOf(Edge.UP to up, Edge.DOWN to down, Edge.LEFT to left, Edge.RIGHT to right).forEach { (edge, size) ->
            if (size == 0) { set(edge, false); neighbor(edge)?.set(edge.opposite, false) }
        }
        whole(up, down, left, right)
    }

    private fun whole(up: Int, down: Int, left: Int, right: Int) {
        if (minOf(up, down, left, right) < 0 || up + down + left + right == 0) { reset(); return }
        val tiles = buildList { for (x in -left..right) for (y in -up..down) add(Triple(x, y, screen(at(x, y)))) }
        if (tiles.any { it.third == null }) { tiles.forEach { it.third?.reset() }; return }
        var barrierUp = up
        var barrierDown = down
        var barrierLeft = left
        var barrierRight = right
        for ((x, y, tile) in tiles) {
            if (tile == null) continue
            if (tile.connectionsUp > y + up) barrierUp = -y - 1
            if (tile.connectionsDown > down - y) barrierDown = y - 1
            if (tile.connectionsLeft > x + left) barrierLeft = -x - 1
            if (tile.connectionsRight > right - x) barrierRight = x - 1
        }
        if (barrierUp != up || barrierDown != down || barrierLeft != left || barrierRight != right) {
            whole(barrierUp, barrierDown, barrierLeft, barrierRight)
            return
        }
        for ((x, y, tile) in tiles) {
            if (tile == null) continue
            tile.distances[Edge.UP.ordinal] = y + up
            tile.distances[Edge.DOWN.ordinal] = down - y
            tile.distances[Edge.LEFT.ordinal] = x + left
            tile.distances[Edge.RIGHT.ordinal] = right - x
            tile.channel = channel
            tile.resetMap()
            tile.refreshConnections(false)
            tile.sync()
        }
    }

    private fun reset() {
        distances.fill(0)
        connected.fill(false)
        resetMap()
        sync()
    }

    private fun resetMap() {
        mapPixels = null
        mapTick = Long.MIN_VALUE
        mapSamples = null
        mapRow = DisplayMap.SIZE
    }

    fun breakScreen() {
        val previous = Edge.entries.associateWith(::flag)
        val members = buildList { for (x in -connectionsLeft..connectionsRight) for (y in -connectionsUp..connectionsDown) screen(at(x, y))?.let(::add) }
        members.forEach { it.reset() }
        breaking = true
        for (edge in Edge.entries) {
            if (previous[edge] != true) continue
            val next = neighbor(edge) ?: continue
            edge.perpendicular.filter { previous[it] == true }.forEach { next.set(it, true) }
            next.set(edge, true)
            next.refreshConnections()
        }
        breaking = false
    }

    override fun preRemoveSideEffects(pos: BlockPos, state: BlockState) {
        breakScreen()
        super.preRemoveSideEffects(pos, state)
    }

    fun tick() {
        val world = level as? ServerLevel ?: return
        if (validateOnTick) {
            val positions = members()
            if (positions.all(world::hasChunkAt)) {
                validateOnTick = false
                if (positions.any { screen(it) == null }) refreshConnections()
            }
        }
        if (!isCorner) return
        if (channel == 1 && world.chunkSource.chunkMap.getPlayers(ChunkPos.containing(blockPos), false).isNotEmpty()) tickMap(world)
        if (channel == 4 && world.gameTime % 2L == 0L) tickTelemetry(world)
    }

    /**
     * Resamples the map every [MAP_INTERVAL] ticks a few rows per tick (the first image faster), then sends the
     * rectangle that changed.
     */
    private fun tickMap(world: ServerLevel) {
        if (mapRow >= DisplayMap.SIZE) {
            if (mapPixels != null && world.gameTime - mapTick < MAP_INTERVAL) return
            mapTick = world.gameTime
            mapRow = 0
        }
        val samples = mapSamples ?: MapSamples(DisplayMap.SIZE, DisplayMap.SIZE).also { mapSamples = it }
        val end = minOf(DisplayMap.SIZE, mapRow + if (mapPixels == null) FIRST_MAP_ROWS else MAP_ROWS)
        DisplayMap.sampleRows(world, DisplayMap.origin(blockPos), samples, DisplayMap.SCALE, mapRow, end)
        mapRow = end
        if (mapRow < DisplayMap.SIZE) return
        val pixels = DisplayMap.build(samples)
        val previous = mapPixels
        mapPixels = pixels
        val region = if (previous == null) DisplayMap.FULL else DisplayMap.changed(previous, pixels) ?: return
        DisplayNetwork.sendMap(this, region = region)
    }

    /** Follows the nearest telemetry unit within 32 blocks, looking for a nearer or replacement unit once every [TELEMETRY_SEARCH] ticks. */
    private fun tickTelemetry(world: ServerLevel) {
        val origin = corner.below(height - 1)
        val previous = telemetryUnit
        val cached = previous?.takeIf { !it.isRemoved && it.level === world && it.blockPos.distSqr(origin) < 1025 }
        if (cached == null && previous != null || world.gameTime - telemetrySearch >= TELEMETRY_SEARCH) {
            telemetrySearch = world.gameTime
            telemetryUnit = nearestTelemetry(world, origin)
        }
        val unit = telemetryUnit
        val data = unit?.data ?: TelemetryData()
        val image = unit?.linkedId?.takeIf { data.name.isNotEmpty() }
            ?.let { id -> world.server.allLevels.firstNotNullOfOrNull { it.getEntity(id) } }?.let(TelemetryPortrait::of)
        if (telemetry != data || portrait != image) { telemetry = data; portrait = image; sync() }
    }

    private fun nearestTelemetry(world: ServerLevel, origin: BlockPos): TelemetryBlockEntity? {
        var nearest: TelemetryBlockEntity? = null
        var distance = 1025.0
        for (x in ((origin.x - 32) shr 4)..((origin.x + 32) shr 4)) for (z in ((origin.z - 32) shr 4)..((origin.z + 32) shr 4)) {
            for (entity in world.chunkSource.getChunkNow(x, z)?.blockEntities?.values ?: continue) {
                if (entity !is TelemetryBlockEntity) continue
                val next = entity.blockPos.distSqr(origin)
                if (next < distance) { nearest = entity; distance = next }
            }
        }
        return nearest
    }

    private fun members() = buildList { for (x in 0 until width) for (y in 0 until height) add(corner.relative(Edge.RIGHT.direction(facing), x).below(y)) }

    private fun sync() {
        setChanged()
        val world = level ?: return
        if (world.isClientSide || breaking) return
        val state = world.getBlockState(blockPos)
        if (state.block !is DisplayBlock) return
        var next = state
        Edge.entries.forEach { next = next.setValue(it.property, distance(it) > 0) }
        if (state != next) world.setBlock(blockPos, next, Block.UPDATE_CLIENTS)
        world.sendBlockUpdated(blockPos, next, next, Block.UPDATE_CLIENTS)
    }

    override fun saveAdditional(output: ValueOutput) {
        super.saveAdditional(output)
        output.putInt("Channel", channel)
        output.putIntArray("Connections", distances)
        output.store("Telemetry", CompoundTag.CODEC, telemetry.save())
        output.storeNullable("Portrait", TelemetryPortrait.CODEC, portrait)
    }

    override fun loadAdditional(input: ValueInput) {
        super.loadAdditional(input)
        input.getIntArray("Connections").filter { it.size == distances.size }
            .ifPresent { next -> next.forEachIndexed { index, value -> distances[index] = value.coerceIn(0, MAX_SIZE - 1) } }
        Edge.entries.forEach { set(it, distance(it) > 0) }
        channel = input.getIntOr("Channel", 0).coerceIn(0, CHANNELS - 1)
        telemetry = TelemetryData.load(input.read("Telemetry", CompoundTag.CODEC).orElseGet(::CompoundTag))
        portrait = input.read("Portrait", TelemetryPortrait.CODEC).getOrNull()
    }

    override fun getUpdateTag(registries: HolderLookup.Provider) = CompoundTag().apply {
        putInt("Channel", channel)
        putIntArray("Connections", distances)
        if (channel == 4) {
            put("Telemetry", telemetry.save())
            storeNullable("Portrait", TelemetryPortrait.CODEC, portrait)
        }
    }
    override fun getUpdatePacket() = renderUpdatePacket()
    override fun setRemoved() {
        if (FMLEnvironment.getDist().isClient && level?.isClientSide == true) DisplayClient.release(this)
        super.setRemoved()
    }
    override fun onChunkUnloaded() {
        if (FMLEnvironment.getDist().isClient && level?.isClientSide == true) DisplayClient.release(this)
        super.onChunkUnloaded()
    }

    companion object {
        const val MAX_SIZE = 9
        const val VIEW_DISTANCE = 256
        const val CHANNELS = 5
        const val MAP_INTERVAL = 99L
        private const val MAP_ROWS = 4
        private const val FIRST_MAP_ROWS = 32
        private const val TELEMETRY_SEARCH = 40L
    }
}
