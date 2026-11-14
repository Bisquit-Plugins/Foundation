package host.bisquit.foundation.race

import host.bisquit.foundation.gadget.FlagDesign
import net.minecraft.core.HolderLookup
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.ListTag
import net.minecraft.nbt.StringTag
import net.minecraft.nbt.Tag
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.level.saveddata.SavedData
import java.util.UUID

data class RaceColor(val red: Double, val green: Double, val blue: Double) {
    val valid get() = listOf(red, green, blue).all { it.isFinite() && it in 0.0..1.0 }
    val rgb get() = ((red * 255).toInt() shl 16) or ((green * 255).toInt() shl 8) or (blue * 255).toInt()

    companion object {
        val WHITE = RaceColor(1.0, 1.0, 1.0)
    }
}

data class RaceTeam(
    val id: Int,
    val name: String,
    val color: RaceColor,
    val flag: FlagDesign,
    val owner: UUID,
    val members: Map<UUID, String>,
    val ticks: Long = 0,
    val reached: Map<ResourceLocation, Long> = emptyMap(),
    val publicOwnerName: String = "",
    val publicMemberCount: Int = 0,
    val pendingSchematics: Map<UUID, Set<ResourceLocation>> = emptyMap(),
) {
    val ownerName get() = members[owner] ?: publicOwnerName
    val memberCount get() = if (members.isEmpty()) publicMemberCount else members.size

    internal fun save(full: Boolean = true) = CompoundTag().apply {
        putInt("Id", this@RaceTeam.id)
        putString("Name", name)
        putDouble("Red", color.red)
        putDouble("Green", color.green)
        putDouble("Blue", color.blue)
        put("Flag", flag.save())
        putUUID("Owner", owner)
        putString("OwnerName", ownerName)
        putInt("MemberCount", memberCount)
        if (full) {
            putLong("Ticks", ticks)
            put("Members", ListTag().apply {
                members.forEach { (uuid, name) -> add(CompoundTag().apply {
                    putUUID("Uuid", uuid)
                    putString("Name", name)
                }) }
            })
            put("Reached", CompoundTag().apply { reached.forEach { (body, ticks) -> putLong(body.toString(), ticks) } })
            put("Schematics", CompoundTag().apply { pendingSchematics.forEach { (member, pages) ->
                put(member.toString(), ListTag().apply { pages.forEach { add(StringTag.valueOf(it.toString())) } })
            } })
        }
    }

    companion object {
        const val DEFAULT_NAME = "gui.space_race.unnamed"
        const val MAX_NAME_LENGTH = 25
        const val FLAG_WIDTH = 48
        const val FLAG_HEIGHT = 32

        fun validDesign(flag: FlagDesign) = flag.width == FLAG_WIDTH && flag.height == FLAG_HEIGHT &&
            flag.colors.size == FLAG_WIDTH * FLAG_HEIGHT && flag.colors.all { it in 0..0xffffff }

        fun validName(name: String) = name.length <= MAX_NAME_LENGTH && name.none { it.isISOControl() || it == '§' }

        internal fun load(tag: CompoundTag): RaceTeam? {
            val members = tag.getList("Members", Tag.TAG_COMPOUND.toInt()).let { list ->
                (0 until list.size).associate { index ->
                    val member = list.getCompound(index)
                    if (!member.hasUUID("Uuid")) return null
                    member.getUUID("Uuid") to member.getString("Name")
                }
            }
            val color = RaceColor(tag.getDouble("Red"), tag.getDouble("Green"), tag.getDouble("Blue"))
            val flagTag = tag.getCompound("Flag")
            if (flagTag.getInt("Width") != FLAG_WIDTH || flagTag.getInt("Height") != FLAG_HEIGHT ||
                flagTag.getIntArray("Colors").size != FLAG_WIDTH * FLAG_HEIGHT) return null
            val flag = FlagDesign.load(flagTag)
            val name = tag.getString("Name")
            if (!color.valid || !validDesign(flag) || !validName(name) || tag.getInt("Id") <= 0) return null
            val owner = if (tag.hasUUID("Owner")) tag.getUUID("Owner") else UUID(0, 0)
            if (members.isNotEmpty() && owner !in members) return null
            val reached = tag.getCompound("Reached").let { bodies ->
                bodies.allKeys.mapNotNull { key -> ResourceLocation.tryParse(key)?.let { it to bodies.getLong(key).coerceAtLeast(0) } }.toMap()
            }
            return RaceTeam(tag.getInt("Id"), name, color, flag, owner, members, tag.getLong("Ticks").coerceAtLeast(0), reached,
                if (members.isEmpty()) tag.getString("OwnerName") else "", if (members.isEmpty()) tag.getInt("MemberCount") else 0,
                tag.getCompound("Schematics").let { pending -> pending.allKeys.mapNotNull { key ->
                    val member = runCatching { UUID.fromString(key) }.getOrNull()?.takeIf { it in members } ?: return@mapNotNull null
                    member to pending.getList(key, Tag.TAG_STRING.toInt()).mapNotNull { ResourceLocation.tryParse(it.asString) }.toSet()
                }.toMap() })
        }
    }
}

/** Overworld-owned teams. Mutations replace immutable snapshots so packets and callers cannot change saved state. */
class RaceData : SavedData() {
    private val teams = linkedMapOf<Int, RaceTeam>()
    private val memberTeams = hashMapOf<UUID, Int>()
    private val invitations = mutableMapOf<UUID, Int>()
    private var nextId = 1
    private val welcomed = mutableSetOf<UUID>()
    val all get() = teams.values.toList()

    fun team(id: Int) = teams[id]
    fun teamOf(player: UUID) = memberTeams[player]?.let(teams::get)
    fun invitation(player: UUID) = invitations[player]?.takeIf { it in teams }

    fun hasSeenWelcome(player: UUID) = player in welcomed
    fun markWelcomeSeen(player: UUID) { if (welcomed.add(player)) setDirty() }

    fun shareSchematic(sender: UUID, page: ResourceLocation) {
        val team = teamOf(sender) ?: return
        teams[team.id] = team.copy(pendingSchematics = team.pendingSchematics + team.members.keys.filter { it != sender }
            .associateWith { team.pendingSchematics[it].orEmpty() + page })
        setDirty()
    }

    fun takeSchematics(player: UUID): Set<ResourceLocation> {
        val team = teamOf(player) ?: return emptySet()
        val pages = team.pendingSchematics[player] ?: return emptySet()
        teams[team.id] = team.copy(pendingSchematics = team.pendingSchematics - player)
        setDirty()
        return pages
    }

    fun create(owner: UUID, playerName: String, name: String, color: RaceColor, flag: FlagDesign): RaceTeam? {
        if (teamOf(owner) != null || !RaceTeam.validName(name) || !color.valid || !RaceTeam.validDesign(flag)) return null
        val team = RaceTeam(nextId++, name, color, flag.copy(colors = flag.colors.toList()), owner, mapOf(owner to playerName))
        store(team)
        setDirty()
        return team
    }

    fun personal(player: UUID, name: String): RaceTeam = teamOf(player) ?: requireNotNull(
        create(player, name, RaceTeam.DEFAULT_NAME, RaceColor.WHITE, FlagDesign.DEFAULT),
    )

    fun renameMember(player: UUID, name: String) {
        val team = teamOf(player) ?: return
        if (team.members[player] == name) return
        teams[team.id] = team.copy(members = team.members + (player to name))
        setDirty()
    }

    fun edit(sender: UUID, id: Int, name: String, color: RaceColor, flag: FlagDesign): Boolean {
        val team = teams[id] ?: return false
        if (team.owner != sender || !RaceTeam.validName(name) || !color.valid || !RaceTeam.validDesign(flag)) return false
        teams[id] = team.copy(name = name, color = color, flag = flag.copy(colors = flag.colors.toList()))
        setDirty()
        return true
    }

    fun invite(sender: UUID, id: Int, target: UUID): Boolean {
        val team = teams[id] ?: return false
        if (team.owner != sender || target in team.members) return false
        invitations[target] = id
        setDirty()
        return true
    }

    fun accept(player: UUID, name: String, id: Int): Boolean {
        val team = teams[id] ?: return false
        if (invitation(player) != id || player in team.members) return false
        detach(player)
        store(team.copy(members = team.members + (player to name)))
        invitations.remove(player)
        setDirty()
        return true
    }

    fun remove(sender: UUID, id: Int, member: UUID): Boolean {
        val team = teams[id] ?: return false
        val name = team.members[member] ?: return false
        if (sender != team.owner || member == team.owner) return false
        detach(member)
        personal(member, name)
        return true
    }

    fun leave(player: UUID): Boolean {
        val team = teamOf(player) ?: return false
        val name = team.members.getValue(player)
        detach(player)
        personal(player, name)
        return true
    }

    private fun detach(player: UUID) {
        val team = teamOf(player) ?: return
        val members = team.members - player
        memberTeams.remove(player)
        if (members.isEmpty()) {
            teams.remove(team.id)
            invitations.entries.removeIf { it.value == team.id }
        } else {
            teams[team.id] = team.copy(members = members, owner = if (player == team.owner) members.keys.first() else team.owner,
                pendingSchematics = team.pendingSchematics - player)
        }
        setDirty()
    }

    /** Puts a team whose membership may have grown; members only leave through [detach]. */
    private fun store(team: RaceTeam) {
        teams[team.id] = team
        team.members.keys.forEach { memberTeams[it] = team.id }
    }

    /** Advances every team with an online member by one tick. */
    fun tick(online: Collection<UUID>) {
        online.mapNotNullTo(hashSetOf()) { memberTeams[it] }.forEach { id ->
            teams[id]?.let { teams[id] = it.copy(ticks = it.ticks + 1) }
            setDirty()
        }
    }

    fun arrive(player: UUID, body: ResourceLocation): Boolean {
        val team = teamOf(player) ?: return false
        if (body in team.reached) return false
        teams[team.id] = team.copy(reached = team.reached + (body to team.ticks))
        setDirty()
        return true
    }

    override fun save(tag: CompoundTag, registries: HolderLookup.Provider): CompoundTag = tag.apply {
        putInt("NextId", nextId)
        put("Welcomed", ListTag().apply { welcomed.forEach { add(CompoundTag().apply { putUUID("Player", it) }) } })
        put("Teams", ListTag().apply { all.forEach { add(it.save()) } })
        put("Invitations", ListTag().apply {
            invitations.forEach { (player, id) -> add(CompoundTag().apply { putUUID("Player", player); putInt("Team", id) }) }
        })
    }

    companion object {
        val FACTORY = Factory(::RaceData, ::load)

        fun load(tag: CompoundTag, registries: HolderLookup.Provider) = RaceData().apply {
            val list = tag.getList("Teams", Tag.TAG_COMPOUND.toInt())
            val welcome = tag.getList("Welcomed", Tag.TAG_COMPOUND.toInt())
            for (index in 0 until welcome.size) welcome.getCompound(index).let { if (it.hasUUID("Player")) welcomed.add(it.getUUID("Player")) }
            for (index in 0 until list.size) {
                val team = RaceTeam.load(list.getCompound(index)) ?: continue
                if (team.members.isEmpty() || team.members.keys.any { teamOf(it) != null }) continue
                store(team)
            }
            nextId = maxOf(tag.getInt("NextId"), (teams.keys.maxOrNull() ?: 0) + 1)
            val invites = tag.getList("Invitations", Tag.TAG_COMPOUND.toInt())
            for (index in 0 until invites.size) {
                val invite = invites.getCompound(index)
                if (invite.hasUUID("Player") && invite.getInt("Team") in teams) invitations[invite.getUUID("Player")] = invite.getInt("Team")
            }
        }
    }
}
