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
import host.bisquit.foundation.oxygen.Air
import host.bisquit.foundation.oxygen.test.testEnvironment
import host.bisquit.foundation.player.GearSlot
import host.bisquit.foundation.player.PlayerGear
import host.bisquit.foundation.rocket.RocketItem
import host.bisquit.foundation.survival.OxygenRules
import host.bisquit.foundation.survival.SurvivalState
import host.bisquit.foundation.world.spawning.meteorInterval
import host.bisquit.foundation.world.travel.Parachest
import io.netty.channel.embedded.EmbeddedChannel
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.Connection
import net.minecraft.network.PacketSendListener
import net.minecraft.network.protocol.Packet
import net.minecraft.network.protocol.PacketFlow
import net.minecraft.server.level.ClientInformation
import net.minecraft.server.level.ServerPlayer
import net.minecraft.server.network.CommonListenerCookie
import net.minecraft.server.network.ServerGamePacketListenerImpl
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.GameType
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent
import net.neoforged.neoforge.event.entity.player.PlayerEvent
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate
import java.util.UUID

@GameTestHolder(Foundation.ID)
@PrefixGameTestTemplate(false)
object AdminGameTests {
    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun inventoryCommandsPreserveGearAndComponents(helper: GameTestHelper) = withPlayer(helper) { player ->
        val gear = PlayerGear.inventory(player)
        gear[GearSlot.MASK] = stack("oxygen_mask")
        gear[GearSlot.LEFT_TANK] = stack("heavy_oxygen_tank").apply { damageValue = 137 }
        val expected = gear[GearSlot.LEFT_TANK].copy()
        helper.assertTrue(run(player, "gcinv save admin-test") == 1 && gear.isEmpty, "Save must clear gear")
        val saves = GearSaves.of(player.server)
        val serialized = saves.save(CompoundTag(), player.registryAccess())
        helper.assertTrue(serialized.getCompound(player.scoreboardName.lowercase()).contains("Items"), "Saved gear must be written to world data")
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

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun kitAndOperatorPermissions(helper: GameTestHelper) = withPlayer(helper) { player ->
        run(player, "gckit")
        helper.assertTrue(player.inventory.countItem(stack("emergency_kit").item) == 1, "Kit command must give an emergency kit")
        for (command in listOf("gckit", "gcinv clear admin-test", "dimensiontp sun", "gcastrominer reset", "gchouston admin-test")) {
            val source = player.createCommandSourceStack().withPermission(0).withSuppressedOutput()
            val parsed = player.server.commands.dispatcher.parse(command, source)
            val denied = try { player.server.commands.dispatcher.execute(parsed); false } catch (_: CommandSyntaxException) { true }
            helper.assertTrue(denied, "Non-operators must not run $command")
        }
        helper.assertTrue(player.inventory.countItem(stack("emergency_kit").item) == 1, "Denied kit command must not give an item")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY, skyAccess = true)
    @JvmStatic
    fun teleportRefusesUnreachableBodies(helper: GameTestHelper) = withPlayer(helper) { player ->
        val before = player.position()
        val refused = try { run(player, "dimensiontp foundation:sun"); false } catch (_: CommandSyntaxException) { true }
        helper.assertTrue(refused && player.position() == before, "A body with no destination must be refused without moving")
        val dispatcher = player.server.commands.dispatcher
        val source = player.createCommandSourceStack().withPermission(2)
        fun suggested(typed: String) = dispatcher.getCompletionSuggestions(dispatcher.parse("dimensiontp $typed", source)).join().list.map { it.text }
        helper.assertTrue("foundation:overworld" in suggested("foundation:") && "overworld" in suggested(""),
            "Reachable bodies must be suggested, with the namespace only once it is typed")
        helper.assertTrue("foundation:sun" !in suggested("foundation:"), "A body with no loaded destination must not be suggested")
        try {
            helper.assertTrue(run(player, "dimensiontp foundation:overworld") == 1 && player.y == 250.0, "Teleport must use the body's arrival rules")
        } finally {
            val bounds = AABB(helper.absoluteVec(Vec3.ZERO), helper.absoluteVec(Vec3(16.0, 16.0, 16.0))).inflate(0.0, 1000.0, 0.0)
            helper.level.getEntitiesOfClass(Parachest::class.java, bounds).forEach(Entity::discard)
        }
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun houstonConfirmsBeforeReturningHome(helper: GameTestHelper) = withPlayer(helper) { player ->
        player.setGameMode(GameType.CREATIVE)
        val home = helper.absolutePos(BlockPos(8, 2, 8))
        player.setRespawnPosition(helper.level.dimension(), home, 0f, true, false)
        player.moveTo(helper.absoluteVec(Vec3(3.5, 2.0, 3.5)))
        val before = player.position()
        helper.assertTrue(run(player, "gchouston", 0) == 0 && player.position() == before, "First Houston call must request confirmation")
        helper.assertTrue(run(player, "gchouston", 0) == 1, "The second Houston call must return home")
        helper.assertTrue(player.blockPosition() == home, "Houston must use the Overworld home position")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun minerCommandChangesTheCountUsedByTheLimit(helper: GameTestHelper) = withPlayer(helper) { player ->
        val owners = player.getData(MinerOwners.DATA)
        val id = UUID.randomUUID()
        owners.miners[id] = OwnedMiner(helper.level.dimension().location(), player.chunkPosition().toLong(), false)
        val previous = AdminConfig.minerLimit.get()
        try {
            AdminConfig.minerLimit.set(3)
            run(player, "gcastrominer set 3")
            helper.assertTrue(owners.count >= MinerOwners.LIMIT, "Set must change the count read by the deployment limit check")
            helper.assertTrue(owners.miners.size == 1 && id in owners.miners, "Count correction must preserve miner records")
            run(player, "gcastrominer set2 admin-test")
            helper.assertTrue(owners.count == 2 && owners.count < MinerOwners.LIMIT, "The legacy set<number> spelling must also change the limit check")
            run(player, "gcastrominer show")
            helper.assertTrue(owners.count == 2, "Show must leave the count alone")
            val restored = mockPlayer(helper)
            restored.load(player.saveWithoutId(CompoundTag()))
            MinerCounts.onLogin(PlayerEvent.PlayerLoggedInEvent(restored))
            helper.assertTrue(restored.getData(MinerOwners.DATA).count == 2, "Count adjustment must survive player saves and login")
            val clone = mockPlayer(helper)
            NeoForge.EVENT_BUS.post(PlayerEvent.Clone(clone, player, true))
            helper.assertTrue(clone.getData(MinerOwners.DATA).count == 2, "Count binding must happen after NeoForge copies attachments on death")
            run(player, "gcastrominer reset")
            helper.assertTrue(owners.count == 0, "Reset must clear the counter")
        } finally { AdminConfig.minerLimit.set(previous) }
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun configChangesDamageMeteorFrequencyAndRocketFuel(helper: GameTestHelper) {
        val damage = AdminConfig.suffocationDamage.get()
        val cooldown = AdminConfig.suffocationCooldown.get()
        val meteors = AdminConfig.meteorSpawnMultiplier.get()
        val fuel = AdminConfig.rocketFuelFactor.get()
        try {
            AdminConfig.suffocationDamage.set(5)
            AdminConfig.suffocationCooldown.set(50)
            val player = helper.makeMockPlayer(GameType.SURVIVAL).apply { moveTo(helper.absoluteVec(Vec3(8.5, 2.0, 8.5))) }
            val state = OxygenRules.tick(player, testEnvironment(), Air.NONE, SurvivalState())
            helper.assertTrue(player.health == player.maxHealth - 5, "Configured suffocation damage must hurt by five")
            helper.assertTrue(state.nextSuffocation == 50L, "Configured cooldown must count player ticks until the next suffocation")
            AdminConfig.meteorSpawnMultiplier.set(0.5)
            helper.assertTrue(meteorInterval(7f) == 10500, "Half meteor rate must double the roll interval")
            AdminConfig.meteorSpawnMultiplier.set(0.0)
            helper.assertTrue(meteorInterval(7f) == 0, "Zero meteor rate must disable meteors")
            AdminConfig.rocketFuelFactor.set(3)
            val rocket = requireNotNull(RocketItem.create(helper.level, stack("tier_1_rocket")))
            rocket.moveTo(helper.absoluteVec(Vec3(8.5, 2.0, 8.5)))
            helper.assertTrue(rocket.fuelTank.capacity == 3000, "Fuel factor must scale actual tank capacity")
            rocket.fuelTank.fluid = FluidStack(SpaceFluids.FUEL.source.get(), 30)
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

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun bossConfigScalesNewBossesOnce(helper: GameTestHelper) {
        val previous = AdminConfig.bossHealthMultiplier.get()
        val boss = requireNotNull(BossFeature.SKELETON.get().create(helper.level))
        val original = boss.maxHealth
        boss.moveTo(helper.absoluteVec(Vec3(8.5, 2.0, 8.5)))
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

    private fun run(player: ServerPlayer, command: String, permission: Int = 2): Int =
        player.server.commands.dispatcher.execute(command, player.createCommandSourceStack().withPermission(permission).withSuppressedOutput())

    internal fun mockPlayer(helper: GameTestHelper): ServerPlayer {
        val level = helper.level
        val profile = GameProfile(UUID.randomUUID(), "admin-test")
        val player = ServerPlayer(level.server, level, profile, ClientInformation.createDefault())
        val connection = Connection(PacketFlow.SERVERBOUND).also { EmbeddedChannel(it) }
        object : ServerGamePacketListenerImpl(level.server, connection, player, CommonListenerCookie.createInitial(profile, false)) {
            override fun send(packet: Packet<*>, listener: PacketSendListener?) {}
        }
        player.moveTo(helper.absoluteVec(Vec3(8.5, 2.0, 8.5)))
        return player
    }

    private fun withPlayer(helper: GameTestHelper, test: (ServerPlayer) -> Unit) {
        val player = mockPlayer(helper)
        helper.level.addNewPlayer(player)
        try { test(player) } finally {
            player.stopRiding()
            CelestialMap.forget(player.uuid)
            player.serverLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED)
        }
    }

    private fun stack(id: String) = ItemStack(BuiltInRegistries.ITEM.get(Foundation.id(id)))
}
