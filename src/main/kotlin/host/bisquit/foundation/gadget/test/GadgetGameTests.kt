package host.bisquit.foundation.gadget.test

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.test.CoreGameTests
import host.bisquit.foundation.gadget.FlagDesign
import host.bisquit.foundation.gadget.GadgetFeature
import host.bisquit.foundation.gadget.MeteorChunkItem
import host.bisquit.foundation.gadget.gadgetItem
import host.bisquit.foundation.race.RaceColor
import host.bisquit.foundation.race.SpaceRaces
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.component.DataComponents
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.chat.Component
import net.minecraft.world.InteractionHand
import net.minecraft.world.entity.EntityType
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.component.CustomData
import net.minecraft.world.level.GameType
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate
import java.util.UUID

@GameTestHolder(Foundation.ID)
@PrefixGameTestTemplate(false)
object GadgetGameTests {
    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun plantedFlagFollowsItsOwnersUpdatedTeamDesign(helper: GameTestHelper) {
        val owner = UUID.randomUUID()
        val name = "flag-${owner.toString().take(8)}"
        val races = SpaceRaces.data(helper.level)
        val color = RaceColor.WHITE
        val team = checkNotNull(races.create(owner, name, "Flag test", color, FlagDesign.DEFAULT))
        val flag = helper.spawn(GadgetFeature.flag.get(), BlockPos(6, 2, 6))
        flag.ownerName = name
        val changed = FlagDesign.DEFAULT.copy(colors = List(48 * 32) { 0x123456 })
        helper.assertTrue(races.edit(owner, team.id, team.name, color, changed), "The owner must be able to change the team flag")
        flag.tickCount = 21
        flag.tick()
        helper.assertTrue(flag.design == changed, "An already planted flag must refresh its owner's team design")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun flagChargePlacementAndDrop(helper: GameTestHelper) {
        helper.setBlock(4, 1, 4, Blocks.STONE)
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        player.moveTo(helper.absoluteVec(Vec3(4.5, 3.0, 4.5)), 0f, 90f)
        val stack = ItemStack(gadgetItem("flag"))
        player.setItemInHand(InteractionHand.MAIN_HAND, stack)
        stack.item.use(helper.level, player, InteractionHand.MAIN_HAND)
        stack.item.releaseUsing(stack, helper.level, player, 72000 - 19)
        helper.assertTrue(helper.getEntities(GadgetFeature.flag.get()).isEmpty() && stack.count == 1, "Flag needs a full second of planting")
        stack.item.releaseUsing(stack, helper.level, player, 72000 - 20)
        val flag = helper.getEntities(GadgetFeature.flag.get()).single()
        helper.assertTrue(stack.isEmpty, "Planting must consume the flag")
        helper.assertTrue(!helper.level.noCollision(player, flag.boundingBox), "Planted flags must block entity movement")
        helper.assertTrue(flag.ownerName == player.gameProfile.name && flag.design == FlagDesign.DEFAULT, "Flag must carry its owner's default design")
        flag.design = FlagDesign(2, 1, listOf(0xff0000, 0x0000ff))
        val restored = requireNotNull(GadgetFeature.flag.get().create(helper.level))
        restored.load(flag.saveWithoutId(CompoundTag()))
        helper.assertTrue(restored.design == flag.design && restored.facingAngle == flag.facingAngle, "Flag colors and facing must survive saving")
        flag.hurt(helper.level.damageSources().playerAttack(player), 5f)
        helper.assertTrue(flag.isRemoved, "Breaking must remove the flag")
        helper.assertTrue(helper.getEntities(EntityType.ITEM).any { it.item.`is`(gadgetItem("flag")) }, "Broken flag must return its item")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun schematicWallPlacementAndDrop(helper: GameTestHelper) {
        for (x in 4..8) for (y in 2..6) helper.setBlock(x, y, 5, Blocks.STONE)
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        player.moveTo(helper.absoluteVec(Vec3(5.5, 3.0, 8.5)), 180f, 0f)
        val stack = ItemStack(gadgetItem("buggy_schematic"))
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("Wall plan"))
        val expected = stack.copy()
        player.setItemInHand(InteractionHand.MAIN_HAND, stack)
        val pos = helper.absolutePos(BlockPos(5, 3, 5))
        val event = PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, pos,
            BlockHitResult(Vec3.atCenterOf(pos), Direction.SOUTH, pos, false))
        NeoForge.EVENT_BUS.post(event)
        val schematic = helper.getEntities(GadgetFeature.hangingSchematic.get()).single()
        helper.assertTrue(event.isCanceled && stack.isEmpty, "Using a schematic on a wall must hang and consume it")
        helper.assertTrue(ItemStack.matches(schematic.item, expected), "Hanging entity must keep the exact item and its components")
        val restored = requireNotNull(GadgetFeature.hangingSchematic.get().create(helper.level))
        restored.load(schematic.saveWithoutId(CompoundTag()))
        helper.assertTrue(ItemStack.matches(restored.item, expected) && restored.boundingBox == schematic.boundingBox &&
            restored.direction == schematic.direction, "Schematic item and wall attachment must survive saving")
        schematic.hurt(helper.level.damageSources().playerAttack(player), 1f)
        helper.assertTrue(schematic.isRemoved && helper.getEntities(EntityType.ITEM).any { ItemStack.matches(it.item, expected) },
            "Breaking must return the original schematic")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun meteorItemDamagesOnImpact(helper: GameTestHelper) = meteorImpact(helper, false)

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun hotMeteorItemBurnsOnImpact(helper: GameTestHelper) = meteorImpact(helper, true)

    private fun meteorImpact(helper: GameTestHelper, hot: Boolean) {
        val target = helper.spawn(EntityType.IRON_GOLEM, Vec3(8.5, 3.0, 5.5))
        target.isNoAi = true
        target.setNoGravity(true)
        val health = target.health
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        player.moveTo(helper.absoluteVec(Vec3(3.5, 3.0, 5.5)), -90f, 0f)
        val stack = ItemStack(gadgetItem(if (hot) "hot_meteor_chunk" else "meteor_chunk"))
        player.setItemInHand(InteractionHand.MAIN_HAND, stack)
        stack.item.use(helper.level, player, InteractionHand.MAIN_HAND)
        val meteor = helper.getEntities(GadgetFeature.meteorChunk.get()).single()
        repeat(5) { if (!meteor.isRemoved) meteor.tick() }
        helper.assertTrue(stack.isEmpty && target.health < health, "Thrown meteor must consume its item and damage the target")
        helper.assertTrue(target.isOnFire == hot, "Only the hot chunk must ignite its target")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun grappleItemSticksAndAttachesShooter(helper: GameTestHelper) {
        for (y in 1..7) for (z in 3..7) helper.setBlock(10, y, z, Blocks.STONE)
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        player.moveTo(helper.absoluteVec(Vec3(3.5, 3.0, 5.5)), -90f, 0f)
        val stack = ItemStack(gadgetItem("grapple"))
        player.setItemInHand(InteractionHand.MAIN_HAND, stack)
        player.inventory.setItem(1, ItemStack(Items.STRING, 2))
        stack.item.use(helper.level, player, InteractionHand.MAIN_HAND)
        stack.item.releaseUsing(stack, helper.level, player, 72000)
        val grapple = helper.getEntities(GadgetFeature.grapple.get()).single()
        repeat(4) { grapple.tick() }
        helper.assertTrue(grapple.stuck && grapple.attached && grapple.shooter === player, "Hook must stick to the block and attach its shooter")
        helper.assertTrue(player.deltaMovement.x > 0, "Attached grapple must pull the shooter toward the hook")
        helper.assertTrue(player.inventory.getItem(1).count == 1 && !stack.isDamageableItem, "Shot must consume one string without adding item durability")
        helper.assertTrue(player.mayFly(), "Attached shooter must be exempt from floating kicks")
        grapple.discard()
        helper.assertTrue(!player.mayFly(), "Releasing the grapple must remove its flight permission")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY, skyAccess = true)
    @JvmStatic
    fun smallAsteroidIsHarmless(helper: GameTestHelper) {
        val height = maxOf(3.0, -helper.absolutePos(BlockPos.ZERO).y.toDouble())
        val target = helper.spawn(EntityType.IRON_GOLEM, Vec3(8.5, height, 5.5))
        target.isNoAi = true
        target.setNoGravity(true)
        val health = target.health
        val asteroid = helper.spawn(GadgetFeature.smallAsteroid.get(), Vec3(5.5, height + 1, 5.5))
        asteroid.deltaMovement = Vec3(1.5, 0.0, 0.0)
        repeat(2) { asteroid.tick() }
        helper.assertTrue(target.health == health, "Drifting asteroids must pass mobs without damaging them")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun meteorCoolingAndGroundPickup(helper: GameTestHelper) {
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        val hot = ItemStack(gadgetItem("hot_meteor_chunk"), 2)
        hot.set(DataComponents.CUSTOM_NAME, Component.literal("Cooling stones"))
        player.setItemInHand(InteractionHand.OFF_HAND, hot)
        hot.item.inventoryTick(hot, helper.level, player, 40, false)
        helper.assertTrue(player.offhandItem === hot && MeteorChunkItem.coolsAt(hot) == helper.level.gameTime + MeteorChunkItem.COOLING_TICKS,
            "A hot chunk must start a 1800-tick cooling deadline on its first inventory tick")
        hot.item.inventoryTick(hot, helper.level, player, 40, false)
        helper.assertTrue(player.offhandItem === hot, "A hot chunk must stay hot before its deadline")
        CustomData.update(DataComponents.CUSTOM_DATA, hot) { it.putLong("MeteorCoolsAt", helper.level.gameTime) }
        hot.item.inventoryTick(hot, helper.level, player, 40, false)
        val cooled = player.offhandItem
        helper.assertTrue(cooled.`is`(gadgetItem("meteor_chunk")) && cooled.count == 2 &&
            cooled.get(DataComponents.CUSTOM_NAME) == hot.get(DataComponents.CUSTOM_NAME) && MeteorChunkItem.coolsAt(cooled) == null,
                "Cooling must replace the hot variant without losing count or components")
        helper.setBlock(8, 3, 5, Blocks.STONE)
        val meteor = helper.spawn(GadgetFeature.meteorChunk.get(), Vec3(5.5, 3.5, 5.5))
        meteor.pickup = 1
        meteor.hot = true
        meteor.deltaMovement = Vec3(1.5, 0.0, 0.0)
        repeat(3) { meteor.tick() }
        helper.assertTrue(meteor.stuck, "Meteor must embed in the block")
        val saved = meteor.saveWithoutId(CompoundTag())
        saved.putInt("Age", 400)
        meteor.load(saved)
        meteor.tick()
        helper.assertTrue(!meteor.hot, "Thrown hot chunks must cool after their burning lifetime")
        meteor.playerTouch(player)
        helper.assertTrue(meteor.isRemoved && player.inventory.countItem(gadgetItem("meteor_chunk")) == 3,
            "Embedded chunks must return a cold item on pickup")
        helper.succeed()
    }
}
