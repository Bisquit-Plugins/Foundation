package host.bisquit.foundation.race

import com.mojang.datafixers.util.Pair
import com.mojang.serialization.Codec
import com.mojang.serialization.DataResult
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.gadget.FlagDesign
import net.minecraft.core.UUIDUtil
import net.minecraft.resources.Identifier
import net.minecraft.world.level.saveddata.SavedData
import net.minecraft.world.level.saveddata.SavedDataType
import java.util.UUID

data class RaceColor(val red: Double, val green: Double, val blue: Double) {
    val valid get() = listOf(red, green, blue).all { it.isFinite() && it in 0.0..1.0 }
    val rgb get() = ((red * 255).toInt() shl 16) or ((green * 255).toInt() shl 8) or (blue * 255).toInt()

    companion object {
        val WHITE = RaceColor(1.0, 1.0, 1.0)
        internal val MAP_CODEC: MapCodec<RaceColor> = RecordCodecBuilder.mapCodec { instance ->
            instance.group(
                Codec.DOUBLE.fieldOf("Red").forGetter(RaceColor::red),
                Codec.DOUBLE.fieldOf("Green").forGetter(RaceColor::green),
                Codec.DOUBLE.fieldOf("Blue").forGetter(RaceColor::blue),
            ).apply(instance, ::RaceColor)
        }
    }
}

/** A team; a copy without [members] is the public view an invited player sees, keeping only the owner's name and member count. */
data class RaceTeam(
    val id: Int,
    val name: String,
    val color: RaceColor,
    val flag: FlagDesign,
    val owner: UUID,
    val members: Map<UUID, String>,
    val ticks: Long = 0,
    val reached: Map<Identifier, Long> = emptyMap(),
    val publicOwnerName: String = "",
    val publicMemberCount: Int = 0,
    val pendingSchematics: Map<UUID, Set<Identifier>> = emptyMap(),
) {
    val ownerName get() = members[owner] ?: publicOwnerName
    val memberCount get() = if (members.isEmpty()) publicMemberCount else members.size

    fun publicView() = RaceTeam(id, name, color, flag, owner, emptyMap(), publicOwnerName = ownerName, publicMemberCount = memberCount)

    companion object {
        const val DEFAULT_NAME = "gui.space_race.unnamed"
        const val MAX_NAME_LENGTH = 25
        const val FLAG_WIDTH = 48
        const val FLAG_HEIGHT = 32

        fun validDesign(flag: FlagDesign) = validDesign(flag.width, flag.height, flag.colors)

        private fun validDesign(width: Int, height: Int, colors: List<Int>) = width == FLAG_WIDTH && height == FLAG_HEIGHT &&
            colors.size == FLAG_WIDTH * FLAG_HEIGHT && colors.all { it in 0..0xffffff }

        fun validName(name: String) = name.length <= MAX_NAME_LENGTH && name.none { it.isISOControl() || it == '§' }

        private val FLAG_CODEC: Codec<FlagDesign> = RecordCodecBuilder.create<Triple<Int, Int, List<Int>>> { instance ->
            instance.group(
                Codec.INT.fieldOf("Width").forGetter { it.first },
                Codec.INT.fieldOf("Height").forGetter { it.second },
                Codec.INT.listOf().fieldOf("Colors").forGetter { it.third },
            ).apply(instance, ::Triple)
        }.comapFlatMap({ (width, height, colors) ->
            if (validDesign(width, height, colors)) DataResult.success(FlagDesign(width, height, colors))
            else DataResult.error { "Invalid race flag" }
        }, { Triple(it.width, it.height, it.colors) })

        /** Members keep their order, which decides the next owner when the owner leaves. */
        private val MEMBERS_CODEC: Codec<Map<UUID, String>> =
            Codec.mapPair(UUIDUtil.CODEC.fieldOf("Uuid"), Codec.STRING.fieldOf("Name")).codec().listOf().xmap(
                { pairs -> pairs.associateTo(linkedMapOf<UUID, String>()) { it.first to it.second } },
                { members -> members.map { (uuid, name) -> Pair(uuid, name) } },
            )

        private val SCHEMATICS_CODEC: Codec<Map<UUID, Set<Identifier>>> =
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, Identifier.CODEC.listOf().xmap({ it.toSet() }, { it.toList() }))

        val CODEC: Codec<RaceTeam> = RecordCodecBuilder.create<RaceTeam> { instance ->
            instance.group(
                Codec.INT.fieldOf("Id").forGetter(RaceTeam::id),
                Codec.STRING.fieldOf("Name").forGetter(RaceTeam::name),
                RaceColor.MAP_CODEC.forGetter(RaceTeam::color),
                FLAG_CODEC.fieldOf("Flag").forGetter(RaceTeam::flag),
                UUIDUtil.CODEC.fieldOf("Owner").forGetter(RaceTeam::owner),
                MEMBERS_CODEC.optionalFieldOf("Members", emptyMap()).forGetter(RaceTeam::members),
                Codec.LONG.optionalFieldOf("Ticks", 0L).forGetter(RaceTeam::ticks),
                Codec.unboundedMap(Identifier.CODEC, Codec.LONG).optionalFieldOf("Reached", emptyMap()).forGetter(RaceTeam::reached),
                Codec.STRING.optionalFieldOf("OwnerName", "").forGetter(RaceTeam::ownerName),
                Codec.INT.optionalFieldOf("MemberCount", 0).forGetter(RaceTeam::memberCount),
                SCHEMATICS_CODEC.optionalFieldOf("Schematics", emptyMap()).forGetter(RaceTeam::pendingSchematics),
            ).apply(instance) { id, name, color, flag, owner, members, ticks, reached, ownerName, memberCount, schematics ->
                RaceTeam(id, name, color, flag, owner, members, ticks.coerceAtLeast(0), reached.mapValues { it.value.coerceAtLeast(0) },
                    if (members.isEmpty()) ownerName else "", if (members.isEmpty()) memberCount else 0,
                    schematics.filterKeys { it in members })
            }
        }.validate { team ->
            if (team.color.valid && validName(team.name) && team.id > 0 && (team.members.isEmpty() || team.owner in team.members))
                DataResult.success(team) else DataResult.error { "Invalid race team ${team.id}" }
        }
    }
}

/** Server-wide teams. Mutations replace immutable snapshots so packets and callers cannot change saved state. */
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

    fun shareSchematic(sender: UUID, page: Identifier) {
        val team = teamOf(sender) ?: return
        teams[team.id] = team.copy(pendingSchematics = team.pendingSchematics + team.members.keys.filter { it != sender }
            .associateWith { team.pendingSchematics[it].orEmpty() + page })
        setDirty()
    }

    fun takeSchematics(player: UUID): Set<Identifier> {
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

    fun arrive(player: UUID, body: Identifier): Boolean {
        val team = teamOf(player) ?: return false
        if (body in team.reached) return false
        teams[team.id] = team.copy(reached = team.reached + (body to team.ticks))
        setDirty()
        return true
    }

    companion object {
        /** Invalid teams fail alone and are dropped from the partial result, as are teams claiming a member already placed. */
        val CODEC: Codec<RaceData> = RecordCodecBuilder.create { instance ->
            instance.group(
                Codec.INT.optionalFieldOf("NextId", 1).forGetter { it.nextId },
                UUIDUtil.CODEC.listOf().optionalFieldOf("Welcomed", emptyList()).forGetter { it.welcomed.toList() },
                RaceTeam.CODEC.listOf().optionalFieldOf("Teams", emptyList()).forGetter { it.all },
                Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.INT).optionalFieldOf("Invitations", emptyMap()).forGetter { it.invitations },
            ).apply(instance) { nextId, welcomed, teams, invitations ->
                RaceData().apply {
                    this.welcomed += welcomed
                    for (team in teams) if (team.members.isNotEmpty() && team.members.keys.none { teamOf(it) != null }) store(team)
                    this.nextId = maxOf(nextId, (this.teams.keys.maxOrNull() ?: 0) + 1)
                    invitations.filterTo(this.invitations) { it.value in this.teams }
                }
            }
        }

        val TYPE = SavedDataType(Foundation.id("races"), ::RaceData, CODEC)
    }
}
