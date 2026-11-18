package host.bisquit.foundation.world.station.test

import com.mojang.authlib.GameProfile
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.admin.test.AdminGameTests
import host.bisquit.foundation.core.test.CoreGameTests
import host.bisquit.foundation.world.station.ServerStations
import host.bisquit.foundation.world.station.StationBook
import host.bisquit.foundation.world.station.StationGrid
import host.bisquit.foundation.world.station.StationOrbit
import host.bisquit.foundation.world.station.StationPlatform
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.nbt.CompoundTag
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ClientInformation
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.GameType
import net.minecraft.world.level.block.Blocks
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate
import java.util.UUID
import kotlin.math.abs

@GameTestHolder(Foundation.ID)
@PrefixGameTestTemplate(false)
object StationGameTests {
    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun regionsNeverOverlapAndSurviveReload(helper: GameTestHelper) {
        val book = StationBook()
        repeat(300) { book.open(StationOrbit.entries[it % 3], profile("owner$it")) }
        for (orbit in StationOrbit.entries) {
            val indices = book.all.filter { it.orbit == orbit }.map { it.index }
            helper.assertTrue(indices.toSet().size == indices.size, "Two stations around $orbit share a region")
        }
        val half = StationGrid.SIZE / 2.0
        for (station in book.all) {
            val center = station.center
            val corners = listOf(-half to -half, -half to half, half to -half, half to half)
            helper.assertTrue(corners.all { (dx, dz) -> StationGrid.indexAt(center.x + dx, center.z + dz) == station.index },
                "The square of station ${station.id} reaches into another station's region")
        }
        val sample = book.all.filter { it.orbit == StationOrbit.MARS }.take(40)
        for (a in sample) for (b in sample) if (a !== b) {
            val gap = maxOf(abs(a.center.x - b.center.x), abs(a.center.z - b.center.z)) - StationGrid.SIZE
            helper.assertTrue(gap > 32 * 16, "Stations ${a.id} and ${b.id} are within view distance of each other")
        }

        val loaded = StationBook.load(book.save(CompoundTag(), helper.level.registryAccess()), helper.level.registryAccess())
        helper.assertTrue(loaded.all.toList() == book.all.toList(), "Stations changed across a save and load")
        val next = loaded.open(StationOrbit.MARS, profile("late"))
        helper.assertTrue(book.all.none { it.id == next.id }, "A reloaded book reused station id ${next.id}")
        helper.assertTrue(book.all.none { it.orbit == StationOrbit.MARS && it.index == next.index }, "A reloaded book reused a region")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun stationCostsItsMaterialsOncePerOrbit(helper: GameTestHelper) {
        val book = StationBook()
        val player = player(helper, "builder")
        helper.assertTrue(book.build(player, StationOrbit.OVERWORLD) == null, "Built a station with an empty inventory")

        give(player, "tin_ingot" to 32, "aluminum_ingot" to 16, "minecraft:iron_ingot" to 24)
        helper.assertTrue(book.build(player, StationOrbit.OVERWORLD) == null, "Built a station without the advanced wafer")
        helper.assertTrue(count(player, "tin_ingot") == 32, "A refused station took materials")

        give(player, "advanced_wafer" to 1)
        val station = book.build(player, StationOrbit.OVERWORLD)
        helper.assertTrue(station?.owner == player.uuid && station.orbit == StationOrbit.OVERWORLD, "The materials did not build a station")
        helper.assertTrue(player.inventory.isEmpty, "Building did not take all the materials")

        give(player, "tin_ingot" to 32, "aluminum_ingot" to 16, "minecraft:iron_ingot" to 24, "advanced_wafer" to 1)
        helper.assertTrue(book.cost(player, StationOrbit.OVERWORLD) == null, "A player who owns a station is offered another")
        helper.assertTrue(book.build(player, StationOrbit.OVERWORLD) == null, "Built a second station around the Overworld")
        helper.assertTrue(count(player, "tin_ingot") == 32, "A second station took materials")
        helper.assertTrue(book.build(player, StationOrbit.MARS) == null, "Built a Mars station with Overworld materials")

        give(player, "desh_ingot" to 64, "heavy_duty_plate_tier_4" to 10, "hematite" to 10)
        helper.assertTrue(book.build(player, StationOrbit.MARS) != null, "Mars materials did not build a Mars station")
        helper.assertTrue(book.ownedBy(player.uuid).size == 2, "Expected one station per orbit")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun onlyInvitedPlayersSeeAStation(helper: GameTestHelper) {
        val book = StationBook()
        val owner = player(helper, "owner")
        val guest = player(helper, "guest")
        val stranger = player(helper, "stranger")
        val station = book.open(StationOrbit.VENUS, owner.gameProfile)
        helper.assertTrue(book.visible(owner, StationOrbit.VENUS) == listOf(station), "The owner must see their station")
        helper.assertTrue(book.visible(owner, StationOrbit.OVERWORLD).isEmpty(), "A Venus station is not around the Overworld")
        book.invite(owner.uuid, guest.gameProfile)
        helper.assertTrue(book.visible(guest, StationOrbit.VENUS).map { it.id } == listOf(station.id), "An invited player must see the station")
        helper.assertTrue(book.visible(stranger, StationOrbit.VENUS).isEmpty(), "A stranger saw the station")
        book.setOpenToAll(owner.uuid, true)
        helper.assertTrue(book.visible(stranger, StationOrbit.VENUS).isNotEmpty(), "An open station must be visible to everyone")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun commandsChangeWhoIsInvited(helper: GameTestHelper) {
        val book = StationBook()
        val owner = profile("Owner")
        val guest = profile("Guest")
        val heir = profile("Heir")
        helper.assertFalse(book.invite(owner.id, guest), "/ssinvite worked for a player with no station")
        val stations = listOf(book.open(StationOrbit.OVERWORLD, owner), book.open(StationOrbit.MARS, owner))

        book.invite(owner.id, guest)
        helper.assertTrue(stations.all { book[it.id]?.admits(guest.id) == true }, "/ssinvite must reach every station the owner has")
        helper.assertFalse(book.uninvite(owner.id, "Nobody"), "/ssuninvite removed a player who was never invited")
        helper.assertTrue(book.uninvite(owner.id, "gUEST"), "/ssuninvite matches names in any case")
        helper.assertTrue(stations.none { book[it.id]?.admits(guest.id) == true }, "/ssuninvite left the guest on a station")

        book.invite(owner.id, owner)
        val previous = book.changeOwner(stations[0].id, heir)
        val changed = book[stations[0].id]
        helper.assertTrue(previous?.owner == owner.id && changed?.owner == heir.id, "/ssnewowner did not change the owner")
        helper.assertTrue(changed?.name == "Station: Heir", "The default name follows the new owner, got ${changed?.name}")
        helper.assertFalse(changed?.admits(owner.id) == true, "The old owner keeps access after /ssnewowner")
        helper.assertTrue(book.changeOwner(999, heir) == null, "/ssnewowner accepted a station that does not exist")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun platformKeepsTheOldShape(helper: GameTestHelper) {
        val base = helper.absolutePos(BlockPos(11, 3, 4))
        StationPlatform.place(helper.level, base, StationOrbit.OVERWORLD)
        val hull = BuiltInRegistries.BLOCK.get(Foundation.id("tin_decoration_block_2"))
        helper.assertTrue(helper.level.getBlockState(base).`is`(BuiltInRegistries.BLOCK.get(Foundation.id("space_station_base"))), "No arrival block")
        helper.assertTrue(helper.level.getBlockState(base.above()).isAir && helper.level.getBlockState(base.above(2)).isAir, "No room to arrive")
        helper.assertTrue(helper.level.getBlockState(base.below()).`is`(hull), "The arrival block must stand on the hall floor")
        helper.assertTrue(helper.level.getBlockState(base.offset(-10, -2, 0)).`is`(hull), "The deck floor is missing")

        val box = BlockPos.betweenClosed(base.offset(-12, -4, -5), base.offset(5, 6, 5)).map { helper.level.getBlockState(it) }
        helper.assertTrue(box.count { it.`is`(hull) } == 231, "1.12's platform has 231 hull blocks, got ${box.count { it.`is`(hull) }}")
        val windows = listOf(BlockPos(-2, 1, -3), BlockPos(2, 1, -3), BlockPos(3, 1, -2), BlockPos(3, 1, 2), BlockPos(-2, 1, 3), BlockPos(2, 1, 3))
        helper.assertTrue(windows.all { helper.level.getBlockState(base.offset(it)).`is`(Blocks.GLASS_PANE) }, "The windows are not where 1.12 put them")
        helper.assertTrue(box.count { it.`is`(Blocks.GLASS_PANE) } == windows.size, "Extra windows")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun buildCommandIsRefusedOutsideCreative(helper: GameTestHelper) {
        val player = AdminGameTests.mockPlayer(helper)
        val book = ServerStations.book(helper.level.server)
        fun run(command: String) = player.server.commands.dispatcher.execute(command, player.createCommandSourceStack().withSuppressedOutput())
        give(player, "tin_ingot" to 32, "aluminum_ingot" to 16, "minecraft:iron_ingot" to 24, "advanced_wafer" to 1)
        helper.assertTrue(run("ssbuild overworld") == 0 && book.ownedBy(player.uuid).isEmpty(), "Built a station outside creative")
        helper.assertTrue(count(player, "tin_ingot") == 32, "A refused command took materials")
        player.setGameMode(GameType.CREATIVE)
        helper.assertTrue(run("ssbuild jupiter") == 0 && book.ownedBy(player.uuid).isEmpty(), "Built a station in an orbit that does not exist")
        helper.succeed()
    }

    private fun profile(name: String) = GameProfile(UUID.nameUUIDFromBytes(name.toByteArray()), name)

    private fun player(helper: GameTestHelper, name: String) =
        ServerPlayer(helper.level.server, helper.level, GameProfile(UUID.randomUUID(), name), ClientInformation.createDefault())

    private fun item(id: String) = BuiltInRegistries.ITEM.get(if (':' in id) ResourceLocation.parse(id) else Foundation.id(id))

    private fun give(player: ServerPlayer, vararg stacks: Pair<String, Int>) =
        stacks.forEach { (id, count) -> player.inventory.add(ItemStack(item(id), count)) }

    private fun count(player: ServerPlayer, id: String) = player.inventory.countItem(item(id))
}
