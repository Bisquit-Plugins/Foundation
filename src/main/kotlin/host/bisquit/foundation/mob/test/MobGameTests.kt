package host.bisquit.foundation.mob.test

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.test.CoreGameTests
import host.bisquit.foundation.mob.*
import net.minecraft.core.BlockPos
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.nbt.CompoundTag
import net.minecraft.tags.EntityTypeTags
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.MobSpawnType
import net.minecraft.world.entity.ai.attributes.Attributes
import net.minecraft.world.entity.monster.Monster
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.storage.loot.LootTable
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.common.NeoForgeMod
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate
import kotlin.math.abs

@GameTestHolder(Foundation.ID)
@PrefixGameTestTemplate(false)
object MobGameTests {
    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 100)
    @JvmStatic
    fun evolvedZombieDoesNotConvertUnderwater(helper: GameTestHelper) {
        val zombie = helper.spawn(MobEntities.EVOLVED_ZOMBIE.get(), 4, 2, 4)
        zombie.isNoAi = true
        zombie.setNoGravity(true)
        val tag = zombie.saveWithoutId(CompoundTag())
        tag.putInt("InWaterTime", 599)
        zombie.load(tag)
        BlockPos.betweenClosed(3, 1, 3, 5, 5, 5).forEach { helper.setBlock(it, Blocks.WATER) }
        helper.runAfterDelay(60) {
            helper.assertTrue(zombie.isAlive && !zombie.isUnderWaterConverting, "An evolved zombie must retain its oxygen gear underwater")
            zombie.discard()
            helper.succeed()
        }
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun juicerApproachesJumpTarget(helper: GameTestHelper) {
        val juicer = helper.spawn(MobEntities.JUICER.get(), 4, 3, 4)
        juicer.isNoAi = true
        juicer.setNoGravity(true)
        val destination = helper.absolutePos(BlockPos(4, 6, 4))
        val tag = juicer.saveWithoutId(CompoundTag())
        tag.putLong("JumpTarget", destination.asLong())
        juicer.load(tag)
        helper.assertTrue(juicer.hanging && juicer.falling, "A saved jump must restore the shared hanging/falling flag")
        juicer.setPos(destination.x + 0.3, destination.y - 2.0, destination.z + 0.3)
        juicer.deltaMovement = Vec3.ZERO
        juicer.tick()
        helper.assertTrue(abs(juicer.deltaMovement.x - 0.1) < 0.0001 && abs(juicer.deltaMovement.z - 0.1) < 0.0001,
            "Juicer horizontal approach must halve the remaining distance")
        juicer.discard()
        helper.succeed()
    }

    private fun checkMob(helper: GameTestHelper, type: EntityType<out Monster>, health: Double, attack: Double) {
        val mob = helper.spawn(type, 0, 1, 0)
        helper.assertTrue(mob.maxHealth.toDouble() == health, "$type max health: ${mob.maxHealth}, expected $health")
        helper.assertTrue(mob.getAttributeValue(Attributes.ATTACK_DAMAGE) == attack,
            "$type attack damage: ${mob.getAttributeValue(Attributes.ATTACK_DAMAGE)}, expected $attack")
        helper.assertTrue((mob as? Breathless)?.canBreatheWithoutOxygen == true, "$type requires oxygen")
        val table = helper.level.server.reloadableRegistries().getLootTable(mob.lootTable)
        helper.assertTrue(table !== LootTable.EMPTY, "$type loot table did not load")
        helper.assertTrue(table.getPool("main") != null, "$type loot table has no pools")
        mob.discard()
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun evolvedZombie(helper: GameTestHelper) = checkMob(helper, MobEntities.EVOLVED_ZOMBIE.get(), 30.0, 3.0 + helper.level.mobDifficulty)

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun evolvedSkeleton(helper: GameTestHelper) = checkMob(helper, MobEntities.EVOLVED_SKELETON.get(), 25.0, 2.0)

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun evolvedSpider(helper: GameTestHelper) = checkMob(helper, MobEntities.EVOLVED_SPIDER.get(), 22.0, 2.0 + helper.level.mobDifficulty)

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun evolvedCreeper(helper: GameTestHelper) = checkMob(helper, MobEntities.EVOLVED_CREEPER.get(), 25.0, 2.0)

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun evolvedEnderman(helper: GameTestHelper) = checkMob(helper, MobEntities.EVOLVED_ENDERMAN.get(), 40.0, 7.0)

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun evolvedWitch(helper: GameTestHelper) = checkMob(helper, MobEntities.EVOLVED_WITCH.get(), 26.0, 2.0)

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun sludgeling(helper: GameTestHelper) = checkMob(helper, MobEntities.SLUDGELING.get(), 7.0, 2.0)

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun juicer(helper: GameTestHelper) = checkMob(helper, MobEntities.JUICER.get(), 20.0, 2.0)

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun evolvedColdBlaze(helper: GameTestHelper) = checkMob(helper, MobEntities.EVOLVED_COLD_BLAZE.get(), 20.0, 6.0)

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun creeperExplosionAndBaby(helper: GameTestHelper) {
        val creeper = helper.spawn(MobEntities.EVOLVED_CREEPER.get(), 0, 1, 0)
        val tag = creeper.saveWithoutId(CompoundTag())
        helper.assertTrue(tag.getByte("ExplosionRadius").toInt() == 3, "Evolved creeper explosion radius must be 3")
        val speed = creeper.getAttributeValue(Attributes.MOVEMENT_SPEED)
        creeper.setBaby(true)
        helper.assertTrue(creeper.isBaby && abs(creeper.bbWidth - 0.35f) < 0.0001f, "Baby creeper must be half size")
        helper.assertTrue(abs(creeper.getAttributeValue(Attributes.MOVEMENT_SPEED) - speed * 1.5) < 0.0001, "Baby creeper must move 50% faster")
        val restored = MobEntities.EVOLVED_CREEPER.get().create(helper.level)
        helper.assertTrue(restored != null, "Could not create evolved creeper")
        restored?.let {
            it.load(creeper.saveWithoutId(CompoundTag()))
            helper.assertTrue(it.isBaby, "Baby creeper state must survive saving")
        }
        creeper.discard()
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun skeletonSpawnsWithBow(helper: GameTestHelper) {
        val skeleton = helper.spawn(MobEntities.EVOLVED_SKELETON.get(), 0, 1, 0)
        skeleton.finalizeSpawn(helper.level, helper.level.getCurrentDifficultyAt(skeleton.blockPosition()), MobSpawnType.SPAWN_EGG, null)
        helper.assertTrue(skeleton.mainHandItem.`is`(Items.BOW), "Evolved skeleton must spawn holding a bow")
        skeleton.discard()
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun undeadAndArthropodTraits(helper: GameTestHelper) {
        listOf(MobEntities.EVOLVED_ZOMBIE.get(), MobEntities.EVOLVED_SKELETON.get()).forEach { type ->
            val mob = helper.spawn(type, 0, 1, 0)
            helper.assertTrue(mob.isInvertedHealAndHarm, "$type must have undead healing behavior")
            helper.assertTrue(!mob.canBeAffected(MobEffectInstance(MobEffects.POISON, 100)), "$type must resist poison")
            helper.assertTrue(!mob.canDrownInFluidType(NeoForgeMod.WATER_TYPE.value()), "$type must not drown")
            mob.discard()
        }
        listOf(MobEntities.EVOLVED_SPIDER.get(), MobEntities.SLUDGELING.get(), MobEntities.JUICER.get()).forEach { type ->
            helper.assertTrue(type.`is`(EntityTypeTags.ARTHROPOD), "$type must be an arthropod")
        }
        listOf(MobEntities.SLUDGELING.get(), MobEntities.JUICER.get()).forEach { type ->
            val mob = helper.spawn(type, 0, 1, 0)
            helper.assertTrue(!mob.canDrownInFluidType(NeoForgeMod.WATER_TYPE.value()), "$type must breathe underwater")
            mob.discard()
        }
        helper.succeed()
    }
}
