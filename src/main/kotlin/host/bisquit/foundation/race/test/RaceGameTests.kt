package host.bisquit.foundation.race.test

import com.mojang.authlib.GameProfile
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.admin.test.AdminGameTests
import host.bisquit.foundation.core.test.CoreGameTests
import host.bisquit.foundation.gadget.FlagDesign
import host.bisquit.foundation.gadget.FlagDesigns
import host.bisquit.foundation.machine.test.MachineGameTests
import host.bisquit.foundation.race.LeaveRacePayload
import host.bisquit.foundation.race.RaceAppearance
import host.bisquit.foundation.race.RaceColor
import host.bisquit.foundation.race.RaceData
import host.bisquit.foundation.race.RaceTeam
import host.bisquit.foundation.race.SpaceRaces
import host.bisquit.foundation.space.CelestialBodies
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.nbt.CompoundTag
import net.minecraft.server.level.ClientInformation
import net.minecraft.server.level.ServerPlayer
import net.neoforged.neoforge.event.entity.player.PlayerEvent
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate
import java.util.UUID

@GameTestHolder(Foundation.ID)
@PrefixGameTestTemplate(false)
object RaceGameTests {
    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun repeatedRaceMutationsAreIgnored(helper: GameTestHelper) {
        val player = AdminGameTests.mockPlayer(helper)
        val data = SpaceRaces.data(helper.level)
        val first = data.personal(player.uuid, player.gameProfile.name)
        MachineGameTests.deliverPacket(player, LeaveRacePayload)
        val after = requireNotNull(data.teamOf(player.uuid))
        helper.assertTrue(after.id != first.id, "One valid leave must still create the personal team")
        repeat(20) { MachineGameTests.deliverPacket(player, LeaveRacePayload) }
        helper.assertTrue(data.teamOf(player.uuid) == after, "Repeated leaves must not allocate teams or trigger broadcasts")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun offlineSchematicsAndWelcomeStateSurviveSaving(helper: GameTestHelper) {
        val data = RaceData()
        val owner = UUID.randomUUID()
        val member = UUID.randomUUID()
        val team = data.personal(owner, "Owner")
        data.invite(owner, team.id, member)
        data.accept(member, "Member", team.id)
        val page = Foundation.id("moon_buggy")
        data.shareSchematic(owner, page)
        data.markWelcomeSeen(member)
        val restored = RaceData.load(data.save(CompoundTag(), helper.level.registryAccess()), helper.level.registryAccess())
        helper.assertTrue(restored.hasSeenWelcome(member) && !restored.hasSeenWelcome(owner), "The welcome popup is remembered per player")
        helper.assertTrue(restored.takeSchematics(member) == setOf(page), "An offline teammate receives the saved schematic")
        helper.assertTrue(restored.takeSchematics(member).isEmpty() && restored.takeSchematics(owner).isEmpty(),
            "Shared pages are delivered once and not queued for their discoverer")
        helper.succeed()
    }

    private val flag = FlagDesign(48, 32, List(48 * 32) { if (it % 48 < 24) 0xff0000 else 0x0000ff })
    private val color = RaceColor(0.25, 0.5, 1.0)

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun creatingStoresAppearanceAndAllowsDuplicateNames(helper: GameTestHelper) {
        val data = RaceData()
        val owner = UUID.randomUUID()
        val first = requireNotNull(data.create(owner, "Owner", "Explorers", color, flag))
        helper.assertTrue(first.name == "Explorers" && first.color == color && first.flag == flag, "Creation must preserve name, color and pixels")
        helper.assertTrue(first.owner == owner && first.members.keys == setOf(owner), "Creation must make the sender the only member and owner")
        helper.assertTrue(data.create(UUID.randomUUID(), "Other", "Explorers", color, flag) != null, "Legacy permits duplicate team names")
        helper.assertTrue(data.create(owner, "Owner", "Another", color, flag) == null, "A player cannot own two teams")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun invitationsAreRequiredAndConsumed(helper: GameTestHelper) {
        val data = RaceData()
        val owner = UUID.randomUUID()
        val invited = UUID.randomUUID()
        val stranger = UUID.randomUUID()
        val team = data.personal(owner, "Owner")
        val personal = data.personal(invited, "Invited")
        helper.assertFalse(data.accept(stranger, "Stranger", team.id), "A stranger must not join without an invite")
        helper.assertFalse(data.invite(stranger, team.id, invited), "Only the owner may invite")
        helper.assertTrue(data.invite(owner, team.id, invited), "The owner can invite")
        helper.assertTrue(data.accept(invited, "Invited", team.id), "An invited player can join")
        helper.assertTrue(data.teamOf(invited)?.id == team.id && data.team(personal.id) == null, "Joining replaces the solo team")
        helper.assertFalse(data.accept(invited, "Invited", team.id), "An invite is consumed")
        helper.assertTrue(data.invitation(invited) == null, "The invite must be cleared")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun membersCannotEditOrRemove(helper: GameTestHelper) {
        val data = RaceData()
        val owner = UUID.randomUUID()
        val member = UUID.randomUUID()
        val team = data.personal(owner, "Owner")
        data.invite(owner, team.id, member)
        data.accept(member, "Member", team.id)
        helper.assertFalse(data.edit(member, team.id, "Stolen", color, flag), "Members cannot edit another owner's team")
        helper.assertFalse(data.remove(member, team.id, owner), "Members cannot remove the owner")
        helper.assertFalse(data.remove(member, team.id, member), "Removing requires ownership; leaving is separate")
        helper.assertFalse(data.remove(owner, team.id, owner), "Removing cannot evict the owner")
        helper.assertTrue(data.edit(owner, team.id, "Explorers", color, flag), "Owners can edit")
        helper.assertTrue(data.remove(owner, team.id, member), "Owners can remove members")
        helper.assertTrue(data.teamOf(member)?.name == RaceTeam.DEFAULT_NAME && data.teamOf(member)?.owner == member,
            "A removed player receives a default personal team")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun leavePreservesOtherMembersAndTransfersOwnership(helper: GameTestHelper) {
        val data = RaceData()
        val owner = UUID.randomUUID()
        val member = UUID.randomUUID()
        val team = data.personal(owner, "Owner")
        data.invite(owner, team.id, member)
        data.accept(member, "Member", team.id)
        helper.assertTrue(data.leave(owner), "An owner can leave")
        helper.assertTrue(data.team(team.id)?.owner == member && data.teamOf(owner)?.id != team.id,
            "Leaving transfers ownership without deleting other members")
        helper.assertTrue(data.teamOf(owner)?.members?.keys == setOf(owner), "Leaving creates a solo team")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun rejectsInvalidAppearance(helper: GameTestHelper) {
        val data = RaceData()
        val owner = UUID.randomUUID()
        val team = data.personal(owner, "Owner")
        val invalid = listOf(FlagDesign(1, 1, listOf(0)), flag.copy(colors = flag.colors.toMutableList().apply { this[0] = -1 }),
            flag.copy(colors = flag.colors.toMutableList().apply { this[0] = 0x1000000 }))
        for (design in invalid) {
            helper.assertFalse(data.edit(owner, team.id, "Explorers", color, design), "Invalid flag dimensions or RGB must be rejected")
            helper.assertTrue(data.create(UUID.randomUUID(), "Other", "Explorers", color, design) == null, "Creation also validates flags")
        }
        helper.assertTrue(RaceAppearance("Test", color, 48, 32, listOf(0)).flag() == null, "A truncated wire flag is rejected")
        helper.assertTrue(RaceAppearance("Test", color, Int.MAX_VALUE, 32, flag.colors).flag() == null, "Untrusted dimensions never allocate a flag")
        for (badColor in listOf(RaceColor(Double.NaN, 0.0, 0.0), RaceColor(1.1, 0.0, 0.0), RaceColor(0.0, -0.1, 0.0)))
            helper.assertFalse(data.edit(owner, team.id, "Explorers", badColor, flag), "Invalid normalized colors must be rejected")
        helper.assertFalse(data.edit(owner, team.id, "x".repeat(26), color, flag), "The legacy textbox permits at most 25 characters")
        helper.assertTrue(data.team(team.id) == team, "Rejected updates must leave data unchanged")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun survivesSavingAndLoading(helper: GameTestHelper) {
        val data = RaceData()
        val owner = UUID.randomUUID()
        val member = UUID.randomUUID()
        val invited = UUID.randomUUID()
        val team = requireNotNull(data.create(owner, "Owner", "Explorers", color, flag))
        data.invite(owner, team.id, member)
        data.accept(member, "Member", team.id)
        data.invite(owner, team.id, invited)
        data.tick(setOf(member))
        data.arrive(member, CelestialBodies.MOON.location())
        val saved = data.save(CompoundTag(), helper.level.registryAccess())
        val restored = RaceData.load(saved, helper.level.registryAccess())
        helper.assertTrue(restored.all == data.all, "All appearance, ownership, members, elapsed time and arrivals must survive NBT")
        helper.assertTrue(restored.invitation(invited) == team.id, "Outstanding invites survive NBT")
        helper.assertTrue(restored.teamOf(member)?.id == team.id && restored.teamOf(invited) == null, "Loaded teams are found by member")
        val fresh = restored.personal(UUID.randomUUID(), "Next")
        helper.assertTrue(fresh.id > team.id, "Team ids are not reused after loading")
        val public = requireNotNull(RaceTeam.load(team.save(false)))
        helper.assertTrue(public.flag == flag && public.members.isEmpty() && public.reached.isEmpty(),
            "Public sync includes the flag without private membership or progression")
        helper.assertTrue(public.ownerName == "Owner" && public.memberCount == 1, "Join previews retain owner and member count")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun teamFlagAndFriendship(helper: GameTestHelper) {
        val owner = player(helper, "race-owner")
        val member = player(helper, "race-member")
        val stranger = UUID.randomUUID()
        val data = SpaceRaces.data(helper.level)
        val team = requireNotNull(data.create(owner.uuid, owner.gameProfile.name, "Explorers", color, flag))
        data.invite(owner.uuid, team.id, member.uuid)
        data.accept(member.uuid, member.gameProfile.name, team.id)
        helper.assertTrue(FlagDesigns.designFor(member) == flag, "A member's planted flag uses the team design")
        helper.assertTrue(SpaceRaces.sameTeam(owner.uuid, member.uuid, helper.level), "Members are friends")
        helper.assertFalse(SpaceRaces.sameTeam(owner.uuid, stranger, helper.level), "A stranger is not a friend")
        helper.assertFalse(SpaceRaces.sameTeam(stranger, stranger, helper.level), "Missing teams must not match")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun arrivalEventRecordsOnlyFirstTime(helper: GameTestHelper) {
        val player = player(helper, "race-arrival")
        val data = SpaceRaces.data(helper.level)
        val team = data.personal(player.uuid, player.gameProfile.name)
        data.tick(setOf(player.uuid))
        val moon = requireNotNull(player.registryAccess().registryOrThrow(CelestialBodies.REGISTRY).get(CelestialBodies.MOON)).destination
        val dimension = requireNotNull(moon).dimension
        SpaceRaces.changedDimension(PlayerEvent.PlayerChangedDimensionEvent(player, helper.level.dimension(), dimension))
        val first = data.team(team.id)?.reached?.get(CelestialBodies.MOON.location())
        helper.assertTrue(first != null, "A dimension arrival must record the body")
        data.tick(setOf(player.uuid))
        SpaceRaces.changedDimension(PlayerEvent.PlayerChangedDimensionEvent(player, helper.level.dimension(), dimension))
        helper.assertTrue(data.team(team.id)?.reached?.get(CelestialBodies.MOON.location()) == first,
            "A second arrival must preserve the original elapsed time")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun timerPausesWhenEveryoneIsOffline(helper: GameTestHelper) {
        val data = RaceData()
        val owner = UUID.randomUUID()
        val member = UUID.randomUUID()
        val team = data.personal(owner, "Owner")
        data.invite(owner, team.id, member)
        data.accept(member, "Member", team.id)
        data.tick(emptySet())
        helper.assertTrue(data.team(team.id)?.ticks == 0L, "Offline teams do not spend race time")
        val offline = data.personal(UUID.randomUUID(), "Offline")
        data.tick(setOf(owner, member))
        helper.assertTrue(data.team(team.id)?.ticks == 1L, "Two online members advance the team only once per tick")
        helper.assertTrue(data.team(offline.id)?.ticks == 0L, "Teams without an online member keep their time")
        helper.succeed()
    }

    private fun player(helper: GameTestHelper, name: String) = ServerPlayer(helper.level.server, helper.level,
        GameProfile(UUID.randomUUID(), name), ClientInformation.createDefault())
}
