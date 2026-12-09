package host.bisquit.foundation.admin.test

import com.mojang.authlib.GameProfile
import com.mojang.brigadier.exceptions.CommandSyntaxException
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.admin.AdminRules
import host.bisquit.foundation.admin.GearSaves
import host.bisquit.foundation.admin.MinerCounts
import host.bisquit.foundation.boss.BossFeature
import host.bisquit.foundation.core.test.CoreGameTests
import host.bisquit.foundation.fluid.SpaceFluids
import host.bisquit.foundation.map.CelestialMap
import host.bisquit.foundation.miner.MinerOwners
import host.bisquit.foundation.miner.OwnedMiner
import host.bisquit.foundation.mob.test.loadTag
import host.bisquit.foundation.mob.test.savedTag
import host.bisquit.foundation.machine.transact
import host.bisquit.foundation.oxygen.Air
import host.bisquit.foundation.oxygen.test.testEnvironment
import host.bisquit.foundation.player.GearSlot
import host.bisquit.foundation.player.PlayerGear
import host.bisquit.foundation.rocket.RocketItem
import host.bisquit.foundation.survival.OxygenRules
import host.bisquit.foundation.survival.SurvivalState
import host.bisquit.foundation.world.spawning.meteorInterval
import io.netty.channel.ChannelFutureListener
import io.netty.channel.embedded.EmbeddedChannel
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import host.bisquit.foundation.core.test.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.NbtOps
import net.minecraft.network.Connection
import net.minecraft.network.protocol.Packet
import net.minecraft.network.protocol.PacketFlow
import net.minecraft.server.level.ClientInformation
import net.minecraft.server.level.ServerPlayer
import net.minecraft.server.network.CommonListenerCookie
import net.minecraft.server.network.ServerGamePacketListenerImpl
import net.minecraft.server.permissions.LevelBasedPermissionSet
import net.minecraft.server.permissions.PermissionSet
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EntitySpawnReason
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.GameType
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.storage.LevelData
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent
import net.neoforged.neoforge.event.entity.player.PlayerEvent
import net.neoforged.neoforge.transfer.fluid.FluidResource
import java.util.UUID

object AdminGameTests {
    @GameTest
    @JvmStatic
    fun inventoryCommandsPreserveGearAndComponents(helper: GameTestHelper) = withPlayer(helper) { player ->
        val gear = PlayerGear.inventory(player)
        gear[GearSlot.MASK] = stack("oxygen_mask")
        gear[GearSlot.LEFT_TANK] = stack("heavy_oxygen_tank").apply { damageValue = 137 }
        val expected = gear[GearSlot.LEFT_TANK].copy()
        helper.assertTrue(run(player, "gcinv save admin-test") == 1 && gear.isEmpty, "Save must clear gear")
        val saves = GearSaves.of(player.level().server)
        val serialized = GearSaves.CODEC.encodeStart(NbtOps.INSTANCE, saves).orThrow as CompoundTag
        helper.assertTrue(serialized.getCompoundOrEmpty("inventories").getCompoundOrEmpty(player.scoreboardName.lowercase()).contains("Items"),
            "Saved gear must be written to world data")
        helper.assertTrue(run(player, "gcinv restore admin-test") == 1, "Restore must succeed")
        helper.assertTrue(ItemStack.matches(PlayerGear.inventory(player)[GearSlot.LEFT_TANK], expected), "Restore must preserve tank damage")
        helper.assertTrue(!PlayerGear.inventory(player)[GearSlot.MASK].isEmpty, "Restore must preserve the mask")
        helper.assertTrue(run(player, "gcinv restore admin-test") == 0, "A save can be restored only once")
        run(player, "gcinv clear admin-test")
        helper.assertTrue(PlayerGear.inventory(player).isEmpty, "Clear must empty gear")
        PlayerGear.inventory(player)[GearSlot.MASK] = stack("oxygen_mask")
        val drops = mutableListOf<ItemEntity>()
        val old = player.captureDrops(drops)
        try { run(player, "gcinv drop admin-test") } finally { player.captureDrops(old) }
        helper.assertTrue(PlayerGear.inventory(player).isEmpty && drops.single().item.`is`(stack("oxygen_mask").item), "Drop must transfer gear into drops")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun kitAndOperatorPermissions(helper: GameTestHelper) = withPlayer(helper) { player ->
        run(player, "emergencykit")
        helper.assertTrue(player.inventory.countItem(stack("emergency_kit").item) == 1, "Kit command must give an emergency kit")
        for (command in listOf("emergencykit", "gcinv clear admin-test", "dimensiontp sun", "astrominer reset", "houston admin-test")) {
            val dispatcher = player.level().server.commands.dispatcher
            val parsed = dispatcher.parse(command, player.createCommandSourceStack().withPermission(LevelBasedPermissionSet.ALL).withSuppressedOutput())
            val denied = try { dispatcher.execute(parsed); false } catch (_: CommandSyntaxException) { true }
            helper.assertTrue(denied, "Non-operators must not run $command")
        }
        helper.assertTrue(player.inventory.countItem(stack("emergency_kit").item) == 1, "Denied kit command must not give an item")
        helper.succeed()
    }

    @GameTest(skyAccess = true)
    @JvmStatic
    fun teleportRefusesUnreachableBodies(helper: GameTestHelper) = withPlayer(helper) { player ->
        val before = player.position()
        val refused = try { run(player, "dimensiontp foundation:sun"); false } catch (_: CommandSyntaxException) { true }
        helper.assertTrue(refused && player.position() == before, "A body with no destination must be refused without moving")
        val dispatcher = player.level().server.commands.dispatcher
        val source = player.createCommandSourceStack().withPermission(LevelBasedPermissionSet.GAMEMASTER)
        fun suggested(typed: String) = dispatcher.getCompletionSuggestions(dispatcher.parse("dimensiontp $typed", source)).join().list.map { it.text }
        helper.assertTrue("foundation:overworld" in suggested("foundation:") && "overworld" in suggested(""),
            "Reachable bodies must be suggested, with the namespace only once it is typed")
        helper.assertTrue("foundation:sun" !in suggested("foundation:"), "A body with no loaded destination must not be suggested")
        val ground = helper.absolutePos(BlockPos(4, 1, 4))
        helper.setBlock(BlockPos(4, 1, 4), Blocks.STONE)
        player.teleportTo(ground.x + 0.5, ground.y + 5.0, ground.z + 0.5)
        helper.assertTrue(run(player, "dimensiontp foundation:overworld") == 1 && player.vehicle == null &&
            player.blockPosition() == ground.above(), "Teleport must put the player on the surface without a vehicle")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun teleportWithLanderArrivesFromTheSky(helper: GameTestHelper) = withPlayer(helper) { player ->
        helper.assertTrue(run(player, "dimensiontp overworld lander_enabled") == 1 && player.y == 250.0,
            "With the lander option the player must arrive from the sky as after a flight, got y ${player.y}")
        val dispatcher = player.level().server.commands.dispatcher
        val source = player.createCommandSourceStack().withPermission(LevelBasedPermissionSet.GAMEMASTER)
        val suggested = dispatcher.getCompletionSuggestions(dispatcher.parse("dimensiontp mars lander_enabled ", source)).join().list.map { it.text }
        helper.assertTrue((1..6).all { "t$it" in suggested }, "The Mars landers t1 to t6 must be suggested after the lander option, got $suggested")
        for (command in listOf("mars lander_enabled t6", "mars lander_enabled t2 admin-test", "mars admin-test lander_enabled t4")) {
            val parsed = dispatcher.parse("dimensiontp $command", source)
            helper.assertTrue(parsed.exceptions.isEmpty() && !parsed.reader.canRead() && parsed.context.command != null, "`dimensiontp $command` must parse")
        }
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun houstonConfirmsBeforeReturningHome(helper: GameTestHelper) = withPlayer(helper) { player ->
        player.setGameMode(GameType.CREATIVE)
        val home = helper.absolutePos(BlockPos(8, 2, 8))
        player.setRespawnPosition(ServerPlayer.RespawnConfig(LevelData.RespawnData.of(helper.level.dimension(), home, 0f, 0f), true), false)
        player.snapTo(helper.absoluteVec(Vec3(3.5, 2.0, 3.5)))
        val before = player.position()
        helper.assertTrue(run(player, "houston", LevelBasedPermissionSet.ALL) == 0 && player.position() == before, "First Houston call must request confirmation")
        helper.assertTrue(run(player, "houston", LevelBasedPermissionSet.ALL) == 1, "The second Houston call must return home")
        helper.assertTrue(player.blockPosition() == home, "Houston must use the Overworld home position")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun minerCommandChangesTheCountUsedByTheLimit(helper: GameTestHelper) = withPlayer(helper) { player ->
        val owners = player.getData(MinerOwners.DATA)
        val id = UUID.randomUUID()
        owners.miners[id] = OwnedMiner(helper.level.dimension().identifier(), player.chunkPosition().pack(), false)
        val previous = AdminConfig.minerLimit.get()
        try {
            AdminConfig.minerLimit.set(3)
            run(player, "astrominer set 3")
            helper.assertTrue(owners.count >= MinerOwners.LIMIT, "Set must change the count read by the deployment limit check")
            helper.assertTrue(owners.miners.size == 1 && id in owners.miners, "Count correction must preserve miner records")
            run(player, "astrominer set2 admin-test")
            helper.assertTrue(owners.count == 2 && owners.count < MinerOwners.LIMIT, "The legacy set<number> spelling must also change the limit check")
            run(player, "astrominer show")
            helper.assertTrue(owners.count == 2, "Show must leave the count alone")
            val restored = mockPlayer(helper)
            restored.loadTag(player.savedTag())
            MinerCounts.onLogin(PlayerEvent.PlayerLoggedInEvent(restored))
            helper.assertTrue(restored.getData(MinerOwners.DATA).count == 2, "Count adjustment must survive player saves and login")
            val clone = mockPlayer(helper)
            NeoForge.EVENT_BUS.post(PlayerEvent.Clone(clone, player, true))
            helper.assertTrue(clone.getData(MinerOwners.DATA).count == 2, "Count binding must happen after NeoForge copies attachments on death")
            run(player, "astrominer reset")
            helper.assertTrue(owners.count == 0, "Reset must clear the counter")
        } finally { AdminConfig.minerLimit.set(previous) }
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun configChangesDamageMeteorFrequencyAndRocketFuel(helper: GameTestHelper) {
        val damage = AdminConfig.suffocationDamage.get()
        val cooldown = AdminConfig.suffocationCooldown.get()
        val meteors = AdminConfig.meteorSpawnMultiplier.get()
        val fuel = AdminConfig.rocketFuelFactor.get()
        try {
            AdminConfig.suffocationDamage.set(5)
            AdminConfig.suffocationCooldown.set(50)
            val player = helper.makeMockPlayer(GameType.SURVIVAL).apply { snapTo(helper.absoluteVec(Vec3(8.5, 2.0, 8.5))) }
            val state = OxygenRules.tick(player, testEnvironment(), Air.NONE, SurvivalState())
            helper.assertTrue(player.health == player.maxHealth - 5, "Configured suffocation damage must hurt by five")
            helper.assertTrue(state.nextSuffocation == 50L, "Configured cooldown must count player ticks until the next suffocation")
            AdminConfig.meteorSpawnMultiplier.set(0.5)
            helper.assertTrue(meteorInterval(7f) == 10500, "Half meteor rate must double the roll interval")
            AdminConfig.meteorSpawnMultiplier.set(0.0)
            helper.assertTrue(meteorInterval(7f) == 0, "Zero meteor rate must disable meteors")
            AdminConfig.rocketFuelFactor.set(3)
            val rocket = requireNotNull(RocketItem.create(helper.level, stack("tier_1_rocket")))
            rocket.snapTo(helper.absoluteVec(Vec3(8.5, 2.0, 8.5)))
            val fuel = FluidResource.of(SpaceFluids.FUEL.source.get())
            helper.assertTrue(rocket.fuelTank.getCapacityAsInt(0, fuel) == 3000, "Fuel factor must scale actual tank capacity")
            transact { rocket.fuelTank.insert(fuel, 30, it) }
            rocket.launchNow()
            repeat(3) { rocket.tick() }
            helper.assertTrue(rocket.fuel < 30 && rocket.fuel % 3 == 0, "Fuel factor must scale consumption as well as capacity")
        } finally {
            AdminConfig.suffocationDamage.set(damage)
            AdminConfig.suffocationCooldown.set(cooldown)
            AdminConfig.meteorSpawnMultiplier.set(meteors)
            AdminConfig.rocketFuelFactor.set(fuel)
        }
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun bossConfigScalesNewBossesOnce(helper: GameTestHelper) {
        val previous = AdminConfig.bossHealthMultiplier.get()
        val boss = requireNotNull(BossFeature.SKELETON.get().create(helper.level, EntitySpawnReason.TRIGGERED))
        val original = boss.maxHealth
        boss.snapTo(helper.absoluteVec(Vec3(8.5, 2.0, 8.5)))
        try {
            AdminConfig.bossHealthMultiplier.set(2.0)
            helper.level.addFreshEntity(boss)
            helper.assertTrue(boss.maxHealth == original * 2 && boss.health == boss.maxHealth, "Boss health must scale at spawn")
            AdminRules.onEntityJoin(EntityJoinLevelEvent(boss, helper.level))
            helper.assertTrue(boss.maxHealth == original * 2, "Rejoining must not scale a boss twice")
        } finally {
            boss.discard()
            AdminConfig.bossHealthMultiplier.set(previous)
        }
        helper.succeed()
    }

    private fun run(player: ServerPlayer, command: String, permission: PermissionSet = LevelBasedPermissionSet.GAMEMASTER): Int =
        player.level().server.commands.dispatcher.execute(command, player.createCommandSourceStack().withPermission(permission).withSuppressedOutput())

    internal fun mockPlayer(helper: GameTestHelper): ServerPlayer {
        val level = helper.level
        val profile = GameProfile(UUID.randomUUID(), "admin-test")
        val player = ServerPlayer(level.server, level, profile, ClientInformation.createDefault())
        val connection = Connection(PacketFlow.SERVERBOUND).also { EmbeddedChannel(it) }
        object : ServerGamePacketListenerImpl(level.server, connection, player, CommonListenerCookie.createInitial(profile, false)) {
            override fun send(packet: Packet<*>, listener: ChannelFutureListener?) {}
        }
        player.snapTo(helper.absoluteVec(Vec3(8.5, 2.0, 8.5)))
        return player
    }

    private fun withPlayer(helper: GameTestHelper, test: (ServerPlayer) -> Unit) {
        val player = mockPlayer(helper)
        helper.level.addNewPlayer(player)
        try { test(player) } finally {
            player.stopRiding()
            CelestialMap.forget(player.uuid)
            player.level().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED)
        }
    }

    private fun stack(id: String) = ItemStack(BuiltInRegistries.ITEM.getValue(Foundation.id(id)))
}
