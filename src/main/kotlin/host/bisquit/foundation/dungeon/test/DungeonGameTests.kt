package host.bisquit.foundation.dungeon.test

import com.mojang.authlib.GameProfile
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.boss.Boss
import host.bisquit.foundation.core.test.CoreGameTests
import host.bisquit.foundation.dungeon.*
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.world.InteractionHand
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.GameType
import net.minecraft.world.level.block.entity.HopperBlockEntity
import net.minecraft.world.phys.AABB
import net.neoforged.neoforge.common.util.FakePlayerFactory
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate
import java.util.UUID

@GameTestHolder(Foundation.ID)
@PrefixGameTestTemplate(false)
object DungeonGameTests {
    @GameTest(template = CoreGameTests.EMPTY) @JvmStatic
    fun moonSpawner(helper: GameTestHelper) = spawner(helper, DungeonTier.MOON)
    @GameTest(template = CoreGameTests.EMPTY) @JvmStatic
    fun marsSpawner(helper: GameTestHelper) = spawner(helper, DungeonTier.MARS)
    @GameTest(template = CoreGameTests.EMPTY) @JvmStatic
    fun venusSpawner(helper: GameTestHelper) = spawner(helper, DungeonTier.VENUS)
    @GameTest(template = CoreGameTests.EMPTY) @JvmStatic
    fun ceresSpawner(helper: GameTestHelper) = spawner(helper, DungeonTier.CERES)
    @GameTest(template = CoreGameTests.EMPTY) @JvmStatic
    fun ioSpawner(helper: GameTestHelper) = spawner(helper, DungeonTier.IO)

    private fun spawner(helper: GameTestHelper, tier: DungeonTier) {
        val spawner = placeSpawner(helper, tier)
        val spectator = player(helper, GameType.SPECTATOR)
        spawner.serverTick()
        helper.assertTrue(spawner.bossId == null, "Spectators must not trigger a dungeon boss")
        spectator.discard()
        spawner.serverTick()
        val player = player(helper)
        spawner.serverTick()
        val first = helper.level.getEntity(requireNotNull(spawner.bossId) { "No boss spawned" }) as Boss
        helper.assertTrue(first.type == tier.bossType && first.spawnerPos == spawner.blockPos, "The tier's boss must be linked to its spawner")
        spawner.serverTick()
        helper.assertTrue(spawner.bossId == first.uuid, "An occupied room must not spawn another boss")
        val saved = spawner.saveWithoutMetadata(helper.level.registryAccess())
        val restored = DungeonSpawnerBlockEntity(spawner.blockPos, spawner.blockState)
        restored.loadWithComponents(saved, helper.level.registryAccess())
        helper.assertTrue(restored.bossId == first.uuid && restored.roomBounds == spawner.roomBounds, "Active boss and room must survive saving")
        first.discard()
        helper.assertTrue(spawner.bossId == null && spawner.cooldownUntil == 0L, "Removal must reset without a death cooldown")
        spawner.serverTick()
        helper.assertTrue(spawner.bossId == null, "Respawn requires leaving and re-entering the room")
        player.discard()
        spawner.serverTick()
        val returning = player(helper)
        spawner.serverTick()
        val second = helper.level.getEntity(requireNotNull(spawner.bossId) { "Removal prevented respawn" }) as Boss
        helper.assertTrue(second.uuid != first.uuid, "A removed boss must be replaceable")
        returning.discard()
        spawner.serverTick()
        helper.assertTrue(second.isRemoved && spawner.bossId == null, "Abandoning the room must reset the fight")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 230) @JvmStatic
    fun moonDefeat(helper: GameTestHelper) = defeat(helper, DungeonTier.MOON)
    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 230) @JvmStatic
    fun marsDefeat(helper: GameTestHelper) = defeat(helper, DungeonTier.MARS)
    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 230) @JvmStatic
    fun venusDefeat(helper: GameTestHelper) = defeat(helper, DungeonTier.VENUS)
    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 230) @JvmStatic
    fun ceresDefeat(helper: GameTestHelper) = defeat(helper, DungeonTier.CERES)
    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 230) @JvmStatic
    fun ioDefeat(helper: GameTestHelper) = defeat(helper, DungeonTier.IO)

    private fun defeat(helper: GameTestHelper, tier: DungeonTier) {
        val spawner = placeSpawner(helper, tier)
        val chest = placeChest(helper, tier)
        spawner.linkChest(chest.blockPos)
        val player = player(helper)
        spawner.serverTick()
        val boss = helper.level.getEntity(requireNotNull(spawner.bossId) { "No boss spawned" }) as Boss
        boss.isNoAi = true
        boss.isNoGravity = true
        boss.kill()
        helper.runAfterDelay(100) {
            helper.assertTrue(chest.isEmpty && spawner.cooldownUntil == 0L, "Rewards must wait for the death animation")
            spawner.serverTick()
            helper.assertTrue(spawner.bossId == boss.uuid, "A dying boss must still occupy the spawner")
        }
        helper.runAfterDelay(205) {
            helper.assertTrue(!chest.isEmpty && chest.locked && !chest.lootPending, "Defeat must generate loot before locking the chest")
            val reward = contents(chest).first().copy()
            helper.assertTrue(spawner.bossId == null && spawner.cooldownUntil > System.currentTimeMillis(), "Defeat must start the 15-minute cooldown")
            val remaining = spawner.cooldownUntil - System.currentTimeMillis()
            helper.assertTrue(remaining <= DungeonSpawnerBlockEntity.COOLDOWN_MILLIS && remaining > DungeonSpawnerBlockEntity.COOLDOWN_MILLIS - 10000,
                "Cooldown must last fifteen minutes")
            val restored = DungeonSpawnerBlockEntity(spawner.blockPos, spawner.blockState)
            restored.loadWithComponents(spawner.saveWithoutMetadata(helper.level.registryAccess()), helper.level.registryAccess())
            helper.assertTrue(restored.cooldownUntil == spawner.cooldownUntil && restored.chestPos == chest.blockPos,
                "Cooldown and chest link must survive saving")
            spawner.serverTick()
            helper.assertTrue(spawner.bossId == null, "Cooldown must prevent a new fight")
            val chestCopy = DungeonChestBlockEntity(chest.blockPos, chest.blockState)
            chestCopy.setLevel(helper.level)
            chestCopy.loadWithComponents(chest.saveWithoutMetadata(helper.level.registryAccess()), helper.level.registryAccess())
            helper.assertTrue(chestCopy.locked && !chestCopy.lootPending && contents(chestCopy).any { ItemStack.matches(it, reward) },
                "Locked generated treasure must survive saving")
            helper.assertTrue(chest.tryUnlock(player, ItemStack(tier.key)), "The dropped tier's key must unlock the reward")
            helper.assertTrue(contents(chest).any { ItemStack.matches(it, reward) }, "Generating chest loot must preserve the guaranteed reward")
            val expired = spawner.saveWithoutMetadata(helper.level.registryAccess())
            expired.putLong("CooldownUntil", System.currentTimeMillis() - 1)
            spawner.loadWithComponents(expired, helper.level.registryAccess())
            spawner.serverTick()
            helper.assertTrue(spawner.bossId == null, "An expired cooldown still requires entering the room again")
            player.discard()
            spawner.serverTick()
            val returning = player(helper)
            spawner.serverTick()
            val respawned = helper.level.getEntity(requireNotNull(spawner.bossId) { "Expired cooldown prevented respawn" }) as Boss
            respawned.discard()
            returning.discard()
            helper.succeed()
        }
    }

    @GameTest(template = CoreGameTests.EMPTY) @JvmStatic
    fun moonChest(helper: GameTestHelper) = chest(helper, DungeonTier.MOON)
    @GameTest(template = CoreGameTests.EMPTY) @JvmStatic
    fun marsChest(helper: GameTestHelper) = chest(helper, DungeonTier.MARS)
    @GameTest(template = CoreGameTests.EMPTY) @JvmStatic
    fun venusChest(helper: GameTestHelper) = chest(helper, DungeonTier.VENUS)
    @GameTest(template = CoreGameTests.EMPTY) @JvmStatic
    fun ceresChest(helper: GameTestHelper) = chest(helper, DungeonTier.CERES)
    @GameTest(template = CoreGameTests.EMPTY) @JvmStatic
    fun ioChest(helper: GameTestHelper) = chest(helper, DungeonTier.IO)

    private fun chest(helper: GameTestHelper, tier: DungeonTier) {
        val chest = placeChest(helper, tier)
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        helper.useBlock(BlockPos(0, 20, 2), player)
        helper.assertTrue(chest.createMenu(0, player.inventory, player) == null && chest.lootPending, "Locked chest must not open or generate loot")
        val wrong = ItemStack(DungeonTier.entries.first { it != tier }.key)
        player.setItemInHand(InteractionHand.MAIN_HAND, wrong)
        helper.useBlock(BlockPos(0, 20, 2), player)
        helper.assertTrue(wrong.count == 1 && chest.locked, "Wrong tier's key must have no effect")
        val key = ItemStack(tier.key, 2)
        player.setItemInHand(InteractionHand.MAIN_HAND, key)
        helper.assertTrue(chest.blockState.getDestroyProgress(player, helper.level, chest.blockPos) == 0f, "Locked chest must resist survival mining")
        helper.useBlock(BlockPos(0, 20, 2), player)
        helper.assertTrue(key.count == 1 && !chest.locked, "The matching key must unlock and be consumed")
        helper.assertTrue(!chest.lootPending && contents(chest).isNotEmpty(), "Unlocking must generate the tier's loot table")
        helper.assertTrue(chest.createMenu(0, player.inventory, player) != null, "Unlocked chest must create a vanilla chest menu")
        val loot = contents(chest).map(ItemStack::copy)
        chest.tryUnlock(player, key)
        helper.assertTrue(key.count == 1 && contents(chest).zip(loot).all { (a, b) -> ItemStack.matches(a, b) },
            "Opening again must neither consume a key nor reroll loot")
        val restored = DungeonChestBlockEntity(chest.blockPos, chest.blockState)
        restored.loadWithComponents(chest.saveWithoutMetadata(helper.level.registryAccess()), helper.level.registryAccess())
        helper.assertTrue(!restored.locked && !restored.lootPending && contents(restored).zip(loot).all { (a, b) -> ItemStack.matches(a, b) },
            "Unlocked contents must survive saving")
        val offered = ItemStack(Items.DIAMOND)
        helper.assertTrue(HopperBlockEntity.addItem(null, chest, offered, Direction.UP).count == 1, "Hoppers must not insert items")
        helper.assertTrue(chest.getSlotsForFace(Direction.DOWN).isEmpty() && !chest.canTakeItemThroughFace(0, chest.getItem(0), Direction.DOWN),
            "Hoppers must not extract items")
        chest.receiveTreasure(ItemStack(Items.DIAMOND))
        helper.assertTrue(contents(chest).single().`is`(Items.DIAMOND), "A reused chest must only gain guaranteed treasure after its loot table was consumed")
        helper.assertTrue(chest.removeItem(contentsSlot(chest), 1).isEmpty, "Locked rewards must not be extractable")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun unlinkedTreasureFindsNearestChest(helper: GameTestHelper) {
        for (tier in DungeonTier.entries) {
            val player = player(helper)
            val spawner = placeSpawner(helper, tier)
            val chest = placeChest(helper, tier)
            chest.onLoad()
            spawner.serverTick()
            val boss = helper.level.getEntity(requireNotNull(spawner.bossId)) as Boss
            spawner.bossDefeated(boss, ItemStack(Items.DIAMOND))
            val drops = helper.level.getEntitiesOfClass(ItemEntity::class.java, AABB(boss.blockPosition()).inflate(1.0))
                .filter { it.item.`is`(Items.DIAMOND) }
            helper.assertTrue(drops.isEmpty() && contents(chest).any { it.`is`(Items.DIAMOND) }, "An unlinked boss must refill the nearest chest of its tier")
            drops.forEach { it.discard() }
            boss.discard()
            player.discard()
            spawner.serverTick()
        }
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun loadedSpawnerAdoptsItsBossOnce(helper: GameTestHelper) {
        val spawner = placeSpawner(helper, DungeonTier.MOON)
        val boss = DungeonTier.MOON.bossType.create(helper.level) as Boss
        boss.setPos(spawner.blockPos.x + 0.5, spawner.blockPos.y + 1.0, spawner.blockPos.z + 0.5)
        boss.isNoAi = true
        helper.level.addFreshEntity(boss)
        spawner.serverTick()
        helper.assertTrue(spawner.bossId == boss.uuid && boss.spawnerPos == spawner.blockPos, "A loaded spawner must adopt the boss already in its room")
        boss.discard()
        val stray = DungeonTier.MOON.bossType.create(helper.level) as Boss
        stray.setPos(spawner.blockPos.x + 0.5, spawner.blockPos.y + 1.0, spawner.blockPos.z + 0.5)
        stray.isNoAi = true
        helper.level.addFreshEntity(stray)
        spawner.serverTick()
        helper.assertTrue(spawner.bossId == null, "A removed boss must not make the spawner search for another")
        stray.discard()
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun pendingTreasureFallsBackWhenLinkedChestIsGone(helper: GameTestHelper) {
        val spawner = placeSpawner(helper, DungeonTier.MOON)
        val chest = placeChest(helper, DungeonTier.MOON)
        chest.onLoad()
        val registries = helper.level.registryAccess()
        spawner.loadWithComponents(spawner.saveWithoutMetadata(registries).apply {
            putLong("Chest", helper.absolutePos(BlockPos(0, 20, 5)).asLong())
            put("PendingTreasure", ItemStack(Items.DIAMOND).save(registries))
        }, registries)
        spawner.serverTick()
        helper.assertTrue(contents(chest).any { it.`is`(Items.DIAMOND) }, "Treasure waiting for a missing chest must go to the nearest chest of its tier")
        helper.assertTrue(!spawner.saveWithoutMetadata(registries).contains("PendingTreasure"), "Delivered treasure must stop holding the spawner")
        helper.succeed()
    }

    private fun placeSpawner(helper: GameTestHelper, tier: DungeonTier): DungeonSpawnerBlockEntity {
        val relative = BlockPos(0, 20, 0)
        helper.setBlock(relative, tier.spawnerBlock)
        val pos = helper.absolutePos(relative)
        val spawner = helper.level.getBlockEntity(pos) as DungeonSpawnerBlockEntity
        spawner.setRoom(AABB(pos.x.toDouble(), pos.y.toDouble(), pos.z.toDouble(), pos.x + 1.0, pos.y + 8.0, pos.z + 1.0))
        return spawner
    }

    private fun placeChest(helper: GameTestHelper, tier: DungeonTier): DungeonChestBlockEntity {
        val relative = BlockPos(0, 20, 2)
        helper.setBlock(relative, tier.chestBlock)
        return (helper.level.getBlockEntity(helper.absolutePos(relative)) as DungeonChestBlockEntity).also { it.prepareLoot(1L) }
    }

    /** A server player, since dungeon rooms watch the level's player list. */
    private fun player(helper: GameTestHelper, type: GameType = GameType.SURVIVAL): Player {
        val player = FakePlayerFactory.get(helper.level, GameProfile(UUID.randomUUID(), "dungeon-test")).apply { setGameMode(type) }
        val pos = helper.absolutePos(BlockPos(0, 21, 0))
        player.setPos(pos.x + 0.5, pos.y.toDouble(), pos.z + 0.5)
        player.isInvulnerable = true
        player.isNoGravity = true
        helper.level.addFreshEntity(player)
        return player
    }

    private fun contents(chest: DungeonChestBlockEntity) = (0 until chest.containerSize).map(chest::getItem).filterNot(ItemStack::isEmpty)
    private fun contentsSlot(chest: DungeonChestBlockEntity) = (0 until chest.containerSize).first { !chest.getItem(it).isEmpty }
}
