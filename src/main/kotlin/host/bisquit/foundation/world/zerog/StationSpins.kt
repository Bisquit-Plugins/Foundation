package host.bisquit.foundation.world.zerog

import com.mojang.serialization.Codec
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.world.station.ServerStations
import host.bisquit.foundation.world.station.StationGrid
import host.bisquit.foundation.world.station.StationOrbit
import host.bisquit.foundation.world.station.StationRecord
import net.minecraft.core.BlockPos
import net.minecraft.core.HolderLookup
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.NbtOps
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.LiquidBlock
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument
import net.minecraft.world.level.saveddata.SavedData
import net.neoforged.neoforge.event.entity.player.PlayerEvent
import net.neoforged.neoforge.event.tick.PlayerTickEvent
import net.neoforged.neoforge.network.PacketDistributor
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent
import java.util.Optional
import java.util.UUID
import java.util.WeakHashMap
import kotlin.math.abs

/** Every station's spin by station id, kept with the Overworld's saved data beside the station records. */
class StationSpins private constructor(spins: Map<Int, StationSpin>) : SavedData() {
    constructor() : this(mapOf())

    private val spins = HashMap(spins)

    /** Stations whose spin still changes each tick; settled ones are left alone until something drives them again. */
    private val changing = spins.filterValues { !it.settled }.keys.toHashSet()

    operator fun get(station: Int) = spins[station]

    operator fun set(station: Int, spin: StationSpin) {
        spins[station] = spin
        if (spin.settled) changing.remove(station) else changing.add(station)
        setDirty()
    }

    fun changing(): List<Int> = if (changing.isEmpty()) emptyList() else changing.toList()

    override fun save(tag: CompoundTag, registries: HolderLookup.Provider): CompoundTag {
        tag.put("spins", CODEC.encodeStart(NbtOps.INSTANCE, spins.mapKeys { it.key.toString() }).getOrThrow())
        return tag
    }

    companion object {
        const val NAME = "foundation_station_spin"
        val FACTORY = Factory(::StationSpins, ::load)
        private val CODEC = Codec.unboundedMap(Codec.STRING, StationSpin.CODEC)

        fun load(tag: CompoundTag, registries: HolderLookup.Provider) = StationSpins(
            tag.get("spins")?.let { CODEC.parse(NbtOps.INSTANCE, it).getOrThrow() }.orEmpty().mapKeys { it.key.toInt() },
        )

        fun of(server: MinecraftServer): StationSpins = server.overworld().dataStorage.computeIfAbsent(FACTORY, NAME)
    }
}

/** The station whose square holds [x], [z] in [level], if it is a station dimension and someone owns that square. */
internal fun stationAt(level: ServerLevel, x: Double, z: Double): StationRecord? {
    val orbit = StationOrbit.forDimension(level.dimension()) ?: return null
    val index = StationGrid.indexAt(x, z) ?: return null
    return ServerStations.book(level.server).at(orbit, index)
}

/** Spinning stations up and down on the server, independently per station. */
internal object ServerSpin {
    private val pending = WeakHashMap<ServerLevel, LinkedHashSet<BlockPos>>()

    /** After a thruster at [pos] is placed, turned or sees a neighbour change; stations are measured once at the end of the tick. */
    fun refresh(level: ServerLevel, pos: BlockPos) {
        pending.getOrPut(level, ::LinkedHashSet).add(pos)
    }

    fun refreshPending(level: ServerLevel) {
        val changed = pending.remove(level) ?: return
        changed.groupBy { stationAt(level, it.x + 0.5, it.z + 0.5) }.forEach { (station, positions) ->
            if (station != null) measure(level, station, positions)
        }
    }

    /**
     * Measures the station again from where it was last measured. A changed thruster not joined to that structure counts
     * only when the structure has no thrusters of its own; then the thruster's own structure becomes the station.
     */
    private fun measure(level: ServerLevel, station: StationRecord, changed: List<BlockPos>) {
        val spins = StationSpins.of(level.server)
        val spin = spins[station.id] ?: StationSpin()
        val bounds = spin.structure?.bounds
        if (bounds != null && ((bounds.minX() shr 4)..(bounds.maxX() shr 4)).any { x ->
            ((bounds.minZ() shr 4)..(bounds.maxZ() shr 4)).any { z -> !level.hasChunk(x, z) }
        }) return
        val part = parts(level, station)
        val savedStart = spin.structure?.start
        if (savedStart != null && !level.hasChunkAt(savedStart)) return
        val start = savedStart?.takeUnless { level.getBlockState(it).isAir } ?: changed.first()
        var scan = scanStructure(start, station.center, part)
        var moved = false
        for (pos in changed) {
            if (pos in scan.visited) {
                moved = true
                continue
            }
            if (scan.structure.thrusters > 0) continue
            scan = scanStructure(pos, station.center, part)
            moved = true
        }
        if (moved) update(level, station, spin.drivenBy(scan.structure))
    }

    /** The structure is not measured again. */
    fun removed(level: ServerLevel, pos: BlockPos) {
        val station = stationAt(level, pos.x + 0.5, pos.z + 0.5) ?: return
        val spin = StationSpins.of(level.server)[station.id] ?: return
        val structure = spin.structure ?: return
        update(level, station, spin.drivenBy(structure.without(pos)))
    }

    /** Steps the spin of every station in [level] that is still changing, before its entities move. */
    fun tick(level: ServerLevel) {
        val orbit = StationOrbit.forDimension(level.dimension()) ?: return
        val spins = StationSpins.of(level.server)
        val changing = spins.changing()
        if (changing.isEmpty()) return
        val book = ServerStations.book(level.server)
        for (id in changing) {
            val station = book[id]?.takeIf { it.orbit == orbit } ?: continue
            spins[id]?.tick()?.let { update(level, station, it) }
        }
    }

    fun spinAt(level: ServerLevel, x: Double, z: Double) = stationAt(level, x, z)?.let { StationSpins.of(level.server)[it.id] }

    private fun update(level: ServerLevel, station: StationRecord, spin: StationSpin) {
        StationSpins.of(level.server)[station.id] = spin
        SpinSync.broadcast(level, station, spin.view)
    }

    /** The station's blocks: nothing outside its square or in an unloaded chunk is part of it. */
    private fun parts(level: ServerLevel, station: StationRecord): (BlockPos) -> SpinPart? {
        val center = station.center
        val half = StationGrid.SIZE / 2
        return { pos ->
            val inside = abs(pos.x - center.x) <= half && abs(pos.z - center.z) <= half && !level.isOutsideBuildHeight(pos) && level.isLoaded(pos)
            if (inside) spinPart(level, pos) else null
        }
    }
}

/**
 * Block mass: by hardness from 0.1 to 30, a quarter of that for wood, 1 for still liquid. Air and flowing
 * liquid are not part of a station. Thrusters run unless powered by redstone.
 */
internal fun spinPart(level: Level, pos: BlockPos): SpinPart? {
    val state = level.getBlockState(pos)
    val mass = when {
        state.isAir -> return null
        state.block is LiquidBlock -> if (state.fluidState.isSource) 1.0 else return null
        else -> state.getDestroySpeed(level, pos).toDouble().coerceIn(0.1, 30.0) / if (state.instrument() == NoteBlockInstrument.BASS) 4 else 1
    }
    val thrust = if (state.block is SpinThrusterBlock && !level.hasNeighborSignal(pos)) {
        if (state.getValue(SpinThrusterBlock.REVERSED)) Thrust.REVERSE else Thrust.FORWARD
    } else null
    return SpinPart(mass, thrust)
}

/** A station's spin as sent to the players in it; null when they are in no spinning station. */
data class SpinPayload(val spin: SpinView?) : CustomPacketPayload {
    override fun type() = TYPE

    companion object {
        val TYPE = CustomPacketPayload.Type<SpinPayload>(Foundation.id("station_spin"))
        val CODEC = ByteBufCodecs.optional(SpinView.STREAM_CODEC).map({ SpinPayload(it.orElse(null)) }, { Optional.ofNullable(it.spin) })
    }
}

/** Keeps each player's client told the spin of the station square they are in. */
object SpinSync {
    /** On a client: the spin of the station its player is in. */
    @Volatile
    var client: SpinView? = null

    private val sent = HashMap<UUID, Pair<StationOrbit, Int?>?>()
    private val sentViews = WeakHashMap<ServerPlayer, SpinPayload>()

    fun register(event: RegisterPayloadHandlersEvent) {
        event.registrar("1").playToClient(SpinPayload.TYPE, SpinPayload.CODEC) { payload, _ -> client = payload.spin }
    }

    internal fun onPlayerTick(event: PlayerTickEvent.Post) {
        val player = event.entity as? ServerPlayer ?: return
        val square = StationOrbit.forDimension(player.level().dimension())?.let { it to StationGrid.indexAt(player.x, player.z) }
        if (sent.containsKey(player.uuid) && sent[player.uuid] == square) return
        sent[player.uuid] = square
        send(player, SpinPayload(ServerSpin.spinAt(player.serverLevel(), player.x, player.z)?.view))
    }

    /** The client forgets its spin on changing dimension or respawning, so it is sent again. */
    internal fun forget(event: PlayerEvent) {
        sent.remove(event.entity.uuid)
        sentViews.remove(event.entity)
    }

    internal fun broadcast(level: ServerLevel, station: StationRecord, spin: SpinView) {
        val payload = SpinPayload(spin)
        for (player in level.players()) if (StationGrid.indexAt(player.x, player.z) == station.index) send(player, payload)
    }

    private fun send(player: ServerPlayer, payload: SpinPayload) {
        if (sentViews[player] == payload) return
        PacketDistributor.sendToPlayer(player, payload)
        sentViews[player] = payload
    }
}
