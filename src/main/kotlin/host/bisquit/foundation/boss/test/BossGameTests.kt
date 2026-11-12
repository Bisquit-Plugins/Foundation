package host.bisquit.foundation.boss.test

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.boss.*
import host.bisquit.foundation.core.test.CoreGameTests
import host.bisquit.foundation.mob.MobEntities
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.nbt.CompoundTag
import net.minecraft.tags.EntityTypeTags
import net.minecraft.world.InteractionHand
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.entity.projectile.LargeFireball
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.GameType
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.event.tick.EntityTickEvent
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate
import kotlin.math.abs

@GameTestHolder(Foundation.ID)
@PrefixGameTestTemplate(false)
object BossGameTests {
    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun ghastFireballLaunchSurvivesReload(helper: GameTestHelper) {
        val fireball = LargeFireball(EntityType.FIREBALL, helper.level)
        val origin = helper.absoluteVec(Vec3(4.0, 10.0, 4.0))
        fireball.setPos(origin)
        prepareBossFireball(fireball, Vec3(1.0, 0.0, 0.0))
        val restored = LargeFireball(EntityType.FIREBALL, helper.level)
        restored.load(fireball.saveWithoutId(CompoundTag()))
        restored.tick()
        finishBossFireballLaunch(EntityTickEvent.Post(restored))
        helper.assertTrue(restored.position() == origin && abs(restored.deltaMovement.x - 0.095) < 1e-6,
            "A reloaded boss fireball must accelerate from rest without advancing on its first tick")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun tntLaunchStartsAtRestAndPreservesAcceleration(helper: GameTestHelper) {
        val projectile = helper.spawn(BossFeature.TNT.get(), Vec3(4.0, 10.0, 4.0))
        projectile.launch(Vec3(8.0, 1.0, 0.0))
        val origin = projectile.position()
        helper.assertTrue(projectile.deltaMovement == Vec3.ZERO, "TNT starts at rest before acceleration")
        projectile.tick()
        helper.assertTrue(projectile.position() == origin && projectile.deltaMovement.length() > 0.09,
            "The first tick must accelerate without advancing the projectile")
        val tag = projectile.saveWithoutId(CompoundTag())
        val restored = TntProjectile(BossFeature.TNT.get(), helper.level)
        restored.load(tag)
        projectile.tick()
        val expected = projectile.deltaMovement
        projectile.discard()
        restored.tick()
        helper.assertTrue(expected.distanceToSqr(restored.deltaMovement) < 1e-12, "TNT must retain its acceleration across a reload")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun skeletonHealth(helper: GameTestHelper) = health(helper, BossFeature.SKELETON.get(), 150f)

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun creeperHealth(helper: GameTestHelper) = health(helper, BossFeature.CREEPER.get(), 200f)

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun queenHealth(helper: GameTestHelper) = health(helper, BossFeature.QUEEN.get(), 150f)

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun blazeHealth(helper: GameTestHelper) = health(helper, BossFeature.BLAZE.get(), 200f)

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun ghastHealth(helper: GameTestHelper) = health(helper, BossFeature.GHAST.get(), 300f)

    private fun <T : Boss> health(helper: GameTestHelper, type: EntityType<T>, expected: Float) {
        val boss = helper.spawnWithNoFreeWill(type, 0, 2, 0)
        helper.assertTrue(boss.canBreatheWithoutOxygen, "Dungeon bosses must breathe in their body's atmosphere")
        helper.assertTrue(boss.maxHealth == expected && boss.health == expected, "${type.descriptionId} must spawn with $expected health")
        boss.discard()
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 230)
    @JvmStatic
    fun skeletonDefeat(helper: GameTestHelper) = defeat(helper, BossFeature.SKELETON.get(), "tier_1_dungeon_key")

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 230)
    @JvmStatic
    fun creeperDefeat(helper: GameTestHelper) = defeat(helper, BossFeature.CREEPER.get(), "tier_2_dungeon_key")

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 230)
    @JvmStatic
    fun queenDefeat(helper: GameTestHelper) = defeat(helper, BossFeature.QUEEN.get(), "tier_3_dungeon_key")

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 230)
    @JvmStatic
    fun blazeDefeat(helper: GameTestHelper) = defeat(helper, BossFeature.BLAZE.get(), "dungeon_key_tier_4")

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 230)
    @JvmStatic
    fun ghastDefeat(helper: GameTestHelper) = defeat(helper, BossFeature.GHAST.get(), "dungeon_key_tier_5")

    private fun <T : Boss> defeat(helper: GameTestHelper, type: EntityType<T>, key: String) {
        val pos = helper.absolutePos(BlockPos.ZERO)
        helper.setBlock(BlockPos.ZERO, Blocks.STRUCTURE_BLOCK)
        val spawner = FakeSpawner(pos)
        helper.level.setBlockEntity(spawner)
        val boss = helper.spawnWithNoFreeWill(type, 0, 2, 0)
        boss.linkSpawner(pos)
        val saved = CompoundTag()
        boss.addAdditionalSaveData(saved)
        boss.readAdditionalSaveData(saved)
        helper.assertTrue(boss.spawnerPos == pos && boss.spawner === spawner, "Spawner link must survive saving")
        boss.health = 0f
        boss.die(boss.damageSources().genericKill())
        helper.runAfterDelay(100) {
            helper.assertTrue(spawner.defeats == 0 && !boss.isRemoved, "Defeat and rewards must wait for the death animation")
        }
        helper.runAfterDelay(205) {
            helper.assertTrue(spawner.defeats == 1 && spawner.removals == 0, "Death must notify the linked spawner exactly once")
            helper.assertTrue(!spawner.treasure.isEmpty, "Dungeon treasure must resolve to a real item")
            val item = BuiltInRegistries.ITEM.get(Foundation.id(key))
            val drops = helper.level.getEntitiesOfClass(ItemEntity::class.java, AABB(pos).inflate(5.0))
            helper.assertTrue(drops.any { it.item.`is`(item) }, "Boss must drop $key")
            helper.assertTrue(boss.isRemoved, "Boss must be removed after the death animation")
            helper.succeed()
        }
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun removalDoesNotDefeatBoss(helper: GameTestHelper) {
        val pos = helper.absolutePos(BlockPos.ZERO)
        helper.setBlock(BlockPos.ZERO, Blocks.STRUCTURE_BLOCK)
        val spawner = FakeSpawner(pos)
        helper.level.setBlockEntity(spawner)
        val boss = helper.spawnWithNoFreeWill(BossFeature.SKELETON.get(), 0, 2, 0)
        boss.linkSpawner(pos)
        boss.discard()
        helper.assertTrue(spawner.removals == 1 && spawner.defeats == 0, "An abandoned boss must be removable without unlocking treasure")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun tntDamagesTarget(helper: GameTestHelper) {
        val target = helper.spawnWithNoFreeWill(EntityType.PIG, 2, 20, 2)
        target.isNoGravity = true
        val projectile = helper.spawn(BossFeature.TNT.get(), Vec3(1.0, 20.3, 2.5))
        projectile.deltaMovement = Vec3(1.0, 0.0, 0.0)
        helper.succeedWhen {
            helper.assertTrue(target.health < target.maxHealth, "TNT impact must damage a living target")
            helper.assertTrue(projectile.isRemoved, "TNT must explode on impact")
        }
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun iceSpikeDamagesTarget(helper: GameTestHelper) {
        val target = helper.spawnWithNoFreeWill(EntityType.COW, 2, 20, 2)
        target.isNoGravity = true
        val projectile = helper.spawn(MobEntities.ICE_SPIKE.get(), Vec3(1.0, 20.3, 2.5))
        projectile.deltaMovement = Vec3(1.0, 0.0, 0.0)
        helper.succeedWhen { helper.assertTrue(target.health < target.maxHealth, "Ice spike impact must deal 10 damage") }
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun webSlowsTargetWithoutDamage(helper: GameTestHelper) {
        val target = helper.spawnWithNoFreeWill(EntityType.COW, 2, 20, 2)
        target.isNoGravity = true
        val projectile = helper.spawn(BossFeature.WEB.get(), Vec3(1.0, 20.3, 2.5))
        projectile.deltaMovement = Vec3(1.0, 0.0, 0.0)
        helper.succeedWhen {
            val effect = target.getEffect(MobEffects.MOVEMENT_SLOWDOWN)
            helper.assertTrue(effect != null && effect.amplifier == 2 && effect.duration > 0, "Web must inflict slowness III")
            helper.assertTrue(target.health == target.maxHealth, "Legacy webs impair movement without dealing damage")
            helper.assertTrue(projectile.isRemoved, "Web must disappear on a living target")
        }
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun creeperOnlyTakesFireballDamage(helper: GameTestHelper) {
        val creeper = helper.spawnWithNoFreeWill(BossFeature.CREEPER.get(), 0, 20, 0)
        helper.assertTrue(!creeper.hurt(creeper.damageSources().generic(), 20f), "Creeper must reject ordinary damage")
        val tnt = TntProjectile(BossFeature.TNT.get(), helper.level)
        helper.assertTrue(creeper.hurt(creeper.damageSources().fireball(tnt, null), 20f), "Creeper must accept fireball damage despite fire immunity")
        helper.assertTrue(creeper.health == 180f, "Fireball damage must reduce health")
        creeper.discard()
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun tntReflectsTowardAttackerAim(helper: GameTestHelper) {
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        player.yRot = 0f
        player.xRot = 0f
        val tnt = TntProjectile(BossFeature.TNT.get(), helper.level)
        tnt.deltaMovement = Vec3(1.0, 0.0, 0.0)
        helper.assertTrue(tnt.hurt(tnt.damageSources().playerAttack(player), 1f), "Player must be able to reflect TNT")
        helper.assertTrue(tnt.owner === player && tnt.deltaMovement.z > 0.99, "Reflected TNT must belong to and follow its attacker")
        helper.assertTrue(BossFeature.TNT.get().`is`(EntityTypeTags.REDIRECTABLE_PROJECTILE), "TNT must support vanilla melee deflection")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun blazeCapsSwordDamageAndRejectsBareHands(helper: GameTestHelper) {
        val blaze = helper.spawnWithNoFreeWill(BossFeature.BLAZE.get(), 0, 20, 0)
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        helper.assertTrue(!blaze.hurt(blaze.damageSources().playerAttack(player), 10f), "Blaze must reject bare hands")
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack(Items.WOODEN_SWORD))
        helper.assertTrue(blaze.hurt(blaze.damageSources().playerAttack(player), 2f), "Sword hits must damage blaze")
        helper.assertTrue(blaze.health == 197f, "Every sword hit must deal exactly 3 damage")
        blaze.discard()
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun queenEvadesAtHealthThresholdAndResistsPoison(helper: GameTestHelper) {
        val queen = helper.spawnWithNoFreeWill(BossFeature.QUEEN.get(), 0, 20, 0)
        queen.hurt(queen.damageSources().generic(), 51f)
        helper.assertTrue(queen.shouldEvade, "Crossing two thirds health must start the queen's ceiling phase")
        helper.assertTrue(!queen.addEffect(MobEffectInstance(MobEffects.POISON, 100)), "Queen must resist poison")
        helper.assertTrue(queen.type.`is`(EntityTypeTags.SENSITIVE_TO_BANE_OF_ARTHROPODS), "Queen must retain arthropod weakness")
        queen.discard()
        helper.succeed()
    }

    private class FakeSpawner(pos: BlockPos) :
        BlockEntity(BlockEntityType.STRUCTURE_BLOCK, pos, Blocks.STRUCTURE_BLOCK.defaultBlockState()), BossSpawner {
        override val roomBounds = AABB(pos).inflate(8.0)
        var defeats = 0
        var removals = 0
        var treasure = ItemStack.EMPTY
        override fun bossDefeated(boss: Boss, treasure: ItemStack) { defeats++; this.treasure = treasure.copy() }
        override fun bossRemoved(boss: Boss) { removals++ }
    }
}
