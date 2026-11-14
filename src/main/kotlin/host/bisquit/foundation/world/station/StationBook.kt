package host.bisquit.foundation.world.station

import com.mojang.authlib.GameProfile
import com.mojang.serialization.Codec
import com.mojang.serialization.codecs.RecordCodecBuilder
import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.map.Station
import net.minecraft.core.BlockPos
import net.minecraft.core.HolderLookup
import net.minecraft.core.UUIDUtil
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.NbtOps
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.level.saveddata.SavedData
import net.neoforged.neoforge.common.crafting.SizedIngredient
import java.util.UUID
import kotlin.math.roundToInt

/**
 * Where stations sit in their orbit's dimension. Station [index] is centred on grid point
 * `(index % COLUMNS, index / COLUMNS)`, [SPACING] blocks from the next. Its visitors are kept inside the [SIZE] square
 * around that point, which leaves a gap between neighbouring squares wider than the largest view distance.
 */
object StationGrid {
    const val SPACING = 2048
    const val SIZE = 1024
    const val COLUMNS = 64
    const val BASE_Y = 64

    fun center(index: Int) = BlockPos(index % COLUMNS * SPACING, BASE_Y, index / COLUMNS * SPACING)

    /** The grid point nearest to [x], [z], whose square is the only one a player there may be in. Null off the grid. */
    fun indexAt(x: Double, z: Double): Int? {
        val column = (x / SPACING).roundToInt()
        val row = (z / SPACING).roundToInt()
        return if (column in 0 until COLUMNS && row >= 0) row * COLUMNS + column else null
    }
}

/** One player's station: who may visit it, besides its [owner], and where in [orbit] it is. */
data class StationRecord(
    val id: Int,
    val orbit: StationOrbit,
    val index: Int,
    val owner: UUID,
    val ownerName: String,
    val name: String,
    val invited: Map<UUID, String> = emptyMap(),
    val openToAll: Boolean = false,
) {
    val center: BlockPos get() = StationGrid.center(index)

    fun admits(player: UUID) = !AdminConfig.spaceStationsRequirePermission.get() || openToAll || player == owner || player in invited

    /** Operators may visit every station. */
    fun admits(player: ServerPlayer) = admits(player.uuid) || player.server.playerList.isOp(player.gameProfile)

    val shown get() = Station(id, name, owner, ownerName)

    companion object {
        val CODEC: Codec<StationRecord> = RecordCodecBuilder.create { i ->
            i.group(
                Codec.INT.fieldOf("id").forGetter(StationRecord::id),
                StationOrbit.CODEC.fieldOf("orbit").forGetter(StationRecord::orbit),
                Codec.INT.fieldOf("index").forGetter(StationRecord::index),
                UUIDUtil.CODEC.fieldOf("owner").forGetter(StationRecord::owner),
                Codec.STRING.fieldOf("owner_name").forGetter(StationRecord::ownerName),
                Codec.STRING.fieldOf("name").forGetter(StationRecord::name),
                Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.STRING).optionalFieldOf("invited", mapOf()).forGetter(StationRecord::invited),
                Codec.BOOL.optionalFieldOf("open_to_all", false).forGetter(StationRecord::openToAll),
            ).apply(i, ::StationRecord)
        }
    }
}

/**
 * Every station on the server, kept with the Overworld's saved data, and the rules for building, seeing and sharing
 * them. A player owns at most one station per orbit.
 */
class StationBook private constructor(private var nextId: Int, records: List<StationRecord>) : SavedData() {
    constructor() : this(1, listOf())

    private val records = records.associateByTo(LinkedHashMap()) { it.id }

    /** Stations by orbit and grid index, which never change once a station is opened. */
    private val places = records.groupByTo(HashMap(), StationRecord::orbit).mapValuesTo(HashMap()) { (_, stations) ->
        stations.associateByTo(HashMap(), StationRecord::index)
    }

    val all: Collection<StationRecord> get() = records.values

    operator fun get(id: Int) = records[id]

    fun at(orbit: StationOrbit, index: Int) = places[orbit]?.get(index)

    fun ownedBy(player: UUID) = records.values.filter { it.owner == player }

    fun ownedBy(player: UUID, orbit: StationOrbit) = records.values.find { it.owner == player && it.orbit == orbit }

    /** Stations in [orbit] that [player] may travel to: their own, ones they are invited to, and every one for operators. */
    fun visible(player: ServerPlayer, orbit: StationOrbit) = records.values.filter { it.orbit == orbit && it.admits(player) }

    /** What [player] pays for a station in [orbit], or null when they already own one there. */
    fun cost(player: ServerPlayer, orbit: StationOrbit) = orbit.cost.takeIf { !AdminConfig.disableSpaceStationCreation.get() && ownedBy(player.uuid,
        orbit) == null }

    /** Takes the materials from [player] (nothing in creative) and opens their station, or null when refused. */
    fun build(player: ServerPlayer, orbit: StationOrbit): StationRecord? {
        val cost = cost(player, orbit) ?: return null
        if (!player.abilities.instabuild && !pay(player.inventory, cost)) return null
        return open(orbit, player.gameProfile)
    }

    /** Opens a station for [owner] at the lowest grid index free in [orbit]. */
    fun open(orbit: StationOrbit, owner: GameProfile): StationRecord {
        val taken = records.values.filter { it.orbit == orbit }.mapTo(HashSet()) { it.index }
        val index = generateSequence(0) { it + 1 }.first { it !in taken }
        return StationRecord(nextId++, orbit, index, owner.id, owner.name, defaultName(owner.name)).also(::put)
    }

    fun rename(owner: UUID, id: Int, name: String): Boolean {
        val trimmed = name.trim()
        val station = records[id]?.takeIf { it.owner == owner && trimmed.isNotEmpty() && trimmed.length <= Station.MAX_NAME_LENGTH } ?: return false
        put(station.copy(name = trimmed))
        return true
    }

    /** Lets [guest] onto every station [owner] has. False when they have none. */
    fun invite(owner: UUID, guest: GameProfile) = updateOwned(owner) { it.copy(invited = it.invited + (guest.id to guest.name)) }

    fun setOpenToAll(owner: UUID, open: Boolean) = updateOwned(owner) { it.copy(openToAll = open) }

    /** Takes the player called [name] off every station [owner] has. False when they were on none. */
    fun uninvite(owner: UUID, name: String): Boolean {
        val stations = ownedBy(owner).filter { station -> station.invited.values.any { it.equals(name, ignoreCase = true) } }
        stations.forEach { station -> put(station.copy(invited = station.invited.filterValues { !it.equals(name, ignoreCase = true) })) }
        return stations.isNotEmpty()
    }

    /** Gives station [id] to [owner], renaming it if it still had its owner's default name. Returns the station as it was. */
    fun changeOwner(id: Int, owner: GameProfile): StationRecord? {
        val station = records[id] ?: return null
        val name = if (station.name == defaultName(station.ownerName)) defaultName(owner.name) else station.name
        put(station.copy(owner = owner.id, ownerName = owner.name, name = name, invited = station.invited - owner.id - station.owner))
        return station
    }

    private fun updateOwned(owner: UUID, change: (StationRecord) -> StationRecord): Boolean {
        val owned = ownedBy(owner)
        owned.forEach { put(change(it)) }
        return owned.isNotEmpty()
    }

    private fun put(station: StationRecord) {
        records[station.id] = station
        places.getOrPut(station.orbit, ::HashMap)[station.index] = station
        setDirty()
    }

    override fun save(tag: CompoundTag, registries: HolderLookup.Provider): CompoundTag {
        tag.putInt("next_id", nextId)
        tag.put("stations", StationRecord.CODEC.listOf().encodeStart(NbtOps.INSTANCE, records.values.toList()).getOrThrow())
        return tag
    }

    companion object {
        const val NAME = "foundation_stations"
        val FACTORY = Factory(::StationBook, ::load)

        fun load(tag: CompoundTag, registries: HolderLookup.Provider) = StationBook(
            tag.getInt("next_id").coerceAtLeast(1),
            tag.get("stations")?.let { StationRecord.CODEC.listOf().parse(NbtOps.INSTANCE, it).getOrThrow() } ?: listOf(),
        )

        private fun defaultName(owner: String) = "Station: $owner"
    }
}

/** Takes [cost] out of [inventory] if it holds all of it; otherwise takes nothing. */
internal fun pay(inventory: Inventory, cost: List<SizedIngredient>): Boolean {
    val stacks = (0 until inventory.containerSize).map(inventory::getItem)
    if (cost.any { need -> stacks.filter(need.ingredient()::test).sumOf { it.count } < need.count() }) return false
    for (need in cost) {
        var left = need.count()
        for (stack in stacks.filter(need.ingredient()::test)) {
            val taken = minOf(left, stack.count)
            stack.shrink(taken)
            left -= taken
        }
    }
    inventory.setChanged()
    return true
}
