package host.bisquit.foundation.utility.test

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.content.core.blocks.CoreBlocks
import host.bisquit.foundation.content.core.blocks.CoreMachines
import host.bisquit.foundation.content.core.blocks.CoreTechnical
import host.bisquit.foundation.content.core.blocks.PlatformCorner
import host.bisquit.foundation.content.core.items.CoreItems
import host.bisquit.foundation.content.mars.MarsBlocks
import host.bisquit.foundation.core.block.FacingBlock
import host.bisquit.foundation.core.test.CoreGameTests
import host.bisquit.foundation.power.PowerPartBlockEntity
import host.bisquit.foundation.utility.ArcLampBlock
import host.bisquit.foundation.utility.ArcLampBlockEntity
import host.bisquit.foundation.utility.ConcealedRedstoneBlock
import host.bisquit.foundation.utility.CryogenicBlockEntity
import host.bisquit.foundation.utility.DeconstructorBlockEntity
import host.bisquit.foundation.utility.EmergencyPostBlock
import host.bisquit.foundation.utility.EmergencyPostBlockEntity
import host.bisquit.foundation.utility.HydraulicPlatformBlock
import host.bisquit.foundation.utility.MagneticCraftingBlockEntity
import host.bisquit.foundation.utility.MagneticCraftingMenu
import host.bisquit.foundation.utility.PainterBlockEntity
import host.bisquit.foundation.utility.PlatformBlockEntity
import host.bisquit.foundation.utility.PlayerDetectorBlock
import host.bisquit.foundation.utility.TelemetryBlockEntity
import host.bisquit.foundation.utility.TelemetryLinks
import host.bisquit.foundation.utility.UtilityFeature
import host.bisquit.foundation.utility.UtilityMachines
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.component.DataComponents
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.util.RandomSource
import net.minecraft.world.InteractionHand
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.GameType
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.RepeaterBlock
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate

@GameTestHolder(Foundation.ID)
@PrefixGameTestTemplate(false)
object UtilityGameTests {
    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun painterShiftClickMovesOnePaintableAndLeavesDyesInPlayerInventory(helper: GameTestHelper) {
        val pos = BlockPos(5, 2, 5)
        helper.setBlock(pos, CoreMachines.CHROMATIC_APPLICATOR.get())
        val painter = helper.getBlockEntity<PainterBlockEntity>(pos)
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        player.inventory.setItem(9, ItemStack(CoreBlocks.VACUUM_GLASS.get(), 16))
        player.inventory.setItem(10, ItemStack(Items.RED_DYE, 8))
        val menu = UtilityMachines.PAINTER_MENU.open(0, player.inventory, painter)
        menu.quickMoveStack(player, 2)
        helper.assertTrue(painter.inventory[1].count == 1 && player.inventory.getItem(9).count == 15,
            "Painter shift-click must move exactly one paintable to slot one")
        menu.quickMoveStack(player, 2)
        helper.assertTrue(painter.inventory[1].count == 1, "Shift-click must not merge another item into an occupied paint slot")
        menu.quickMoveStack(player, 3)
        helper.assertTrue(painter.inventory[0].isEmpty && painter.inventory[1].count == 1,
            "Dyes must never shift-click into either painter slot")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun deconstructorShiftClickNeverFillsOutputs(helper: GameTestHelper) {
        val pos = BlockPos(5, 2, 5)
        helper.setBlock(pos, CoreMachines.DECONSTRUCTOR.get())
        val machine = helper.getBlockEntity<DeconstructorBlockEntity>(pos)
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        machine.inventory[1] = ItemStack(Items.COBBLESTONE, 64)
        player.inventory.setItem(9, ItemStack(Items.DIAMOND, 4))
        val menu = UtilityMachines.DECONSTRUCTOR_MENU.open(0, player.inventory, machine)
        menu.quickMoveStack(player, 11)
        helper.assertTrue((2..10).all { machine.inventory[it].isEmpty }, "A full input must not route shift-clicked items to outputs")
        machine.inventory[1] = ItemStack.EMPTY
        player.inventory.setItem(9, ItemStack(Items.DIAMOND, 4))
        menu.quickMoveStack(player, 11)
        helper.assertTrue(machine.inventory[1].count == 4, "Shift-click must still fill the deconstructor input")
        helper.assertTrue(menu.getSlot(2).mayPlace(ItemStack(Items.DIAMOND)), "Output slots must retain legacy manual placement")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun partialShiftCraftKeepsEveryOutput(helper: GameTestHelper) {
        helper.setBlock(POS, CoreMachines.MAGNETIC_CRAFTING_TABLE.get())
        val table = helper.getBlockEntity<MagneticCraftingBlockEntity>(POS)
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        player.moveTo(helper.absoluteVec(Vec3(8.5, 2.0, 8.5)))
        for (slot in 0 until 36) player.inventory.setItem(slot, ItemStack(Items.STONE, 64))
        player.inventory.setItem(0, ItemStack(Items.OAK_PLANKS, 63))
        table.grid.setItem(0, ItemStack(Items.OAK_LOG))
        val menu = MagneticCraftingMenu(1, player.inventory, table)
        helper.assertTrue(!menu.quickMoveStack(player, 0).isEmpty, "One plank must fit in the inventory")
        val dropped = helper.level.getEntitiesOfClass(ItemEntity::class.java, player.boundingBox.inflate(2.0))
            .filter { it.item.`is`(Items.OAK_PLANKS) }.sumOf { it.item.count }
        helper.assertTrue(player.inventory.countItem(Items.OAK_PLANKS) == 64 && dropped == 3 && table.grid.isEmpty,
            "Partial shift crafting must give one plank, drop three and consume exactly one log")
        helper.assertTrue(menu.quickMoveStack(player, 0).isEmpty, "An exhausted recipe must not craft again")
        menu.removed(player)
        helper.succeed()
    }

    private val POS = BlockPos(7, 2, 7)

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 200)
    @JvmStatic
    fun lampRestoresAirWhenBroken(helper: GameTestHelper) {
        val lamp = lamp(helper)
        val bright = BlockPos(7, 4, 4)
        helper.startSequence().thenWaitUntil { helper.assertBlockPresent(CoreTechnical.BRIGHT_AIR.get(), bright) }
            .thenExecute { helper.destroyBlock(lamp) }
            .thenWaitUntil { helper.assertBlockPresent(Blocks.AIR, bright) }.thenSucceed()
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 200)
    @JvmStatic
    fun redstoneTurnsLampOff(helper: GameTestHelper) {
        val lamp = lamp(helper)
        val bright = BlockPos(7, 4, 4)
        helper.startSequence().thenWaitUntil { helper.assertBlockPresent(CoreTechnical.BRIGHT_AIR.get(), bright) }
            .thenExecute { helper.setBlock(lamp.east(), Blocks.REDSTONE_BLOCK) }
            .thenWaitUntil {
                helper.assertBlockPresent(Blocks.AIR, bright)
                helper.assertTrue(helper.getBlockState(lamp).getValue(ArcLampBlock.POWERED), "redstone should turn off the lamp")
            }.thenSucceed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun placedLampAimsWhereThePlayerLooks(helper: GameTestHelper) {
        val pos = BlockPos(7, 2, 7)
        helper.setBlock(pos.below(), Blocks.STONE)
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        for ((rear, yaw, pitch, expected) in listOf(
            Quad(Direction.DOWN, 270f, 30f, Direction.EAST),
            Quad(Direction.DOWN, 0f, 60f, Direction.SOUTH),
            Quad(Direction.UP, 90f, -40f, Direction.WEST),
            Quad(Direction.NORTH, 0f, 80f, Direction.DOWN),
        )) {
            val state = CoreMachines.ARC_LAMP.get().defaultBlockState().setValue(ArcLampBlock.FACING, rear)
            helper.setBlock(pos, state)
            player.yRot = yaw
            player.xRot = pitch
            state.block.setPlacedBy(helper.level, helper.absolutePos(pos), state, player, ItemStack.EMPTY)
            val beam = helper.getBlockEntity<ArcLampBlockEntity>(pos).beam
            helper.assertTrue(beam == expected, "A lamp mounted $rear placed looking $expected must aim $expected, got $beam")
        }
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 200)
    @JvmStatic
    fun cubeLampLightsTheGroundAroundItsPostUntilPowered(helper: GameTestHelper) {
        for (x in 1..14) for (z in 1..14) helper.setBlock(BlockPos(x, 1, z), Blocks.STONE)
        for (y in 2..4) helper.setBlock(BlockPos(7, y, 7), Blocks.STONE)
        val lamp = BlockPos(7, 5, 7)
        helper.setBlock(lamp, CoreMachines.CUBE_ARC_LAMP.get())
        val ground = BlockPos(11, 2, 7)
        val above = BlockPos(7, 7, 7)
        helper.startSequence().thenWaitUntil { helper.assertBlockPresent(CoreTechnical.BRIGHT_AIR.get(), ground) }
            .thenExecute {
                helper.assertBlockPresent(Blocks.AIR, above)
                helper.setBlock(lamp.east(), Blocks.REDSTONE_BLOCK)
            }
            .thenWaitUntil { helper.assertBlockPresent(Blocks.AIR, ground) }.thenSucceed()
    }

    private data class Quad(val rear: Direction, val yaw: Float, val pitch: Float, val expected: Direction)

    private fun lamp(helper: GameTestHelper): BlockPos {
        val pos = BlockPos(7, 4, 10)
        helper.setBlock(pos.below(), Blocks.STONE)
        helper.setBlock(BlockPos(7, 4, 3), Blocks.STONE)
        helper.setBlock(pos, CoreMachines.ARC_LAMP.get().defaultBlockState().setValue(ArcLampBlock.FACING, Direction.DOWN))
        return pos
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 100)
    @JvmStatic
    fun emergencyPostGivesKitOnce(helper: GameTestHelper) {
        helper.setBlock(POS, CoreMachines.EMERGENCY_POST.get().defaultBlockState().setValue(EmergencyPostBlock.KIT, true))
        val post = helper.getBlockEntity<EmergencyPostBlockEntity>(POS)
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        post.click(player, Direction.NORTH, InteractionHand.MAIN_HAND)
        helper.runAfterDelay(13) {
            post.click(player, Direction.NORTH, InteractionHand.MAIN_HAND)
            player.inventory.setItem(9, player.mainHandItem.copy())
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY)
            post.click(player, Direction.NORTH, InteractionHand.MAIN_HAND)
            helper.assertTrue(player.inventory.countItem(CoreItems.EMERGENCY_KIT.get()) == 1, "the post should give its kit once")
            helper.assertTrue(!post.blockState.getValue(EmergencyPostBlock.KIT), "the post should now be empty")
            helper.succeed()
        }
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 100)
    @JvmStatic
    fun emergencyPostOpensOnRedstone(helper: GameTestHelper) {
        helper.setBlock(POS, CoreMachines.EMERGENCY_POST.get())
        helper.setBlock(POS.north(), Blocks.STONE)
        val post = helper.getBlockEntity<EmergencyPostBlockEntity>(POS)
        helper.startSequence()
            .thenExecute { helper.setBlock(POS.above(), Blocks.REDSTONE_BLOCK) }
            .thenWaitUntil { helper.assertTrue(post.open == 14, "a signal should open every flap except the blocked north one") }
            .thenExecute { helper.setBlock(POS.above(), Blocks.AIR) }
            .thenWaitUntil { helper.assertTrue(post.open == 0, "losing the signal should close the flaps") }
            .thenSucceed()
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 200)
    @JvmStatic
    fun fourPlatformsCarryPlayerUp(helper: GameTestHelper) {
        val lower = BlockPos(5, 2, 5)
        val upper = lower.above(6)
        for (main in listOf(lower, upper)) PlatformBlockEntity.corners(main).forEach { (pos, _) -> helper.setBlock(pos, CoreMachines.HYDRAULIC_PLATFORM.get()) }
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        val from = helper.absolutePos(lower)
        player.setPos(from.x + 1.0, from.y + 0.875, from.z + 1.0)
        val platform = helper.getBlockEntity<PlatformBlockEntity>(lower)
        helper.startSequence().thenWaitUntil {
            helper.assertTrue(platform.corner == PlatformCorner.NW, "four platform blocks should form a lift")
            helper.assertTrue(helper.getBlockState(upper).getValue(HydraulicPlatformBlock.CORNER) == PlatformCorner.NW, "upper platform should form")
        }.thenExecute { helper.assertTrue(platform.start(player, 1), "jump should start the lift") }
            .thenWaitUntil {
                helper.assertTrue(player.y >= helper.absolutePos(upper).y + 0.875, "the lift should carry the player to the upper floor")
                helper.assertTrue(!PlatformBlockEntity.riding(player), "the lift should release its rider")
            }.thenSucceed()
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 100)
    @JvmStatic
    fun liftRejectsBlockedShaft(helper: GameTestHelper) {
        val lower = BlockPos(5, 2, 5)
        val upper = lower.above(6)
        for (main in listOf(lower, upper)) PlatformBlockEntity.corners(main).forEach { (pos, _) -> helper.setBlock(pos, CoreMachines.HYDRAULIC_PLATFORM.get()) }
        helper.setBlock(lower.above(3), Blocks.STONE)
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        val from = helper.absolutePos(lower)
        player.setPos(from.x + 1.0, from.y + 0.875, from.z + 1.0)
        val platform = helper.getBlockEntity<PlatformBlockEntity>(lower)
        helper.succeedWhen {
            helper.assertTrue(platform.corner == PlatformCorner.NW, "platform should form")
            helper.assertTrue(!platform.start(player, 1), "a blocked shaft must not carry a player through stone")
        }
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 350)
    @JvmStatic
    fun deconstructorSalvagesAndUsesPower(helper: GameTestHelper) {
        helper.setBlock(POS, CoreMachines.DECONSTRUCTOR.get())
        val machine = helper.getBlockEntity<DeconstructorBlockEntity>(POS)
        machine.energy.stored = machine.energy.capacity
        var supplied = machine.energy.capacity
        helper.onEachTick {
            if (!machine.inventory[1].isEmpty) supplied += machine.energy.receiveEnergy(machine.energyUsage, false)
        }
        machine.inventory[1] = ItemStack(Items.DIAMOND_BLOCK)
        helper.assertTrue(machine.salvage(machine.inventory[1]).sumOf { it.count } == 9, "a diamond block should resolve to nine salvageable diamonds")
        val rolled = machine.rollSalvage(machine.salvage(machine.inventory[1]), RandomSource.create(0))
        helper.assertTrue(rolled.sumOf { it.count } == 8, "seeded 75% rolls should salvage eight of these nine diamonds")
        helper.succeedWhen {
            helper.assertTrue(machine.inventory[1].isEmpty, "the crafted input should be consumed")
            val diamonds = (2..10).sumOf { machine.inventory[it].count }
            helper.assertTrue(diamonds in 0..9 && (2..10).all { machine.inventory[it].isEmpty || machine.inventory[it].`is`(Items.DIAMOND) },
                "only original ingredients may survive the 75% rolls")
            helper.assertTrue(supplied - machine.energy.stored >= 200 * machine.energyUsage, "deconstruction should consume power throughout the cycle")
        }
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun deconstructorRejectsMultiOutputRecipes(helper: GameTestHelper) {
        helper.setBlock(POS, CoreMachines.DECONSTRUCTOR.get())
        val machine = helper.getBlockEntity<DeconstructorBlockEntity>(POS)
        helper.assertTrue(machine.salvage(ItemStack(Items.IRON_BARS)).isEmpty(), "multi-output recipes must not multiply salvage")
        val damaged = ItemStack(Items.IRON_PICKAXE).apply { damageValue = 1 }
        helper.assertTrue(machine.salvage(damaged).isEmpty(), "Damaged tools must not match an undamaged recipe result")
        val top = helper.level.getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(POS), Direction.UP)
        val bottom = helper.level.getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(POS), Direction.DOWN)
        helper.assertTrue(top?.slots == 1 && bottom?.slots == 9, "hoppers insert from other sides and extract from below")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun painterAppliesMixedColor(helper: GameTestHelper) {
        helper.setBlock(POS, CoreMachines.CHROMATIC_APPLICATOR.get())
        val painter = helper.getBlockEntity<PainterBlockEntity>(POS)
        painter.inventory[0] = ItemStack(Items.RED_DYE)
        painter.button(1)
        painter.inventory[0] = ItemStack(Items.BLUE_DYE)
        painter.button(1)
        painter.inventory[1] = ItemStack(CoreBlocks.CLEAR_VACUUM_GLASS.get())
        painter.button(0)
        helper.assertTrue(painter.color == 0x7F6493, "red and blue should mix with the old per-channel averaging")
        helper.assertTrue(painter.inventory[1].get(DataComponents.DYED_COLOR) == null, "Paint must change the palette without adding a permanent item color")
        helper.assertTrue(painter.clearGlass == 0x826797 && painter.inventory[0].count == 1, "the painter should remember the glass palette and keep the dye")
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        painter.inventory[1] = ItemStack(CoreBlocks.SQUARE_LIGHTING_PANEL.get())
        painter.button(0, player)
        helper.assertTrue(player.getData(UtilityFeature.panelColor) == 0x826797, "painting a lighting panel should save the player's panel palette")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun craftingTableKeepsGridAndHopperRecipe(helper: GameTestHelper) {
        helper.setBlock(POS, CoreMachines.MAGNETIC_CRAFTING_TABLE.get())
        val table = helper.getBlockEntity<MagneticCraftingBlockEntity>(POS)
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        table.grid.setItem(0, ItemStack(Items.OAK_LOG, 2))
        val menu = MagneticCraftingMenu(0, player.inventory, table)
        helper.assertTrue(table.consume(player), "the grid should craft planks")
        menu.removed(player)
        helper.assertTrue(table.grid.getItem(0).`is`(Items.OAK_LOG), "closing should keep the crafting grid")
        val partial = table.automation.extractItem(9, 1, false)
        helper.assertTrue(partial.`is`(Items.OAK_PLANKS) && partial.count == 1 && table.buffer.count == 3, "hopper extraction should buffer a partial result")
        helper.assertTrue(table.grid.getItem(0).isEmpty, "crafting should consume one input")
        val saved = table.saveWithoutMetadata(helper.level.registryAccess())
        table.loadCustomOnly(saved, helper.level.registryAccess())
        helper.assertTrue(table.memory[0].`is`(Items.OAK_LOG) && table.buffer.count == 3, "memory and partial output should survive saving")
        helper.assertTrue(table.automation.insertItem(0, ItemStack(Items.OAK_LOG), false).isEmpty, "hoppers should refill the remembered recipe")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 150)
    @JvmStatic
    fun detectorStopsPowerForPlayersInFront(helper: GameTestHelper) {
        val pos = BlockPos(7, 7, 14)
        helper.setBlock(pos, CoreBlocks.CONCEALED_DETECTOR.get().defaultBlockState().setValue(FacingBlock.FACING, Direction.NORTH))
        val player = helper.makeMockPlayer(GameType.CREATIVE)
        player.isNoGravity = true
        player.isInvulnerable = true
        val behind = helper.absolutePos(pos.south())
        player.setPos(behind.x + 0.5, behind.y.toDouble(), behind.z + 0.5)
        helper.level.addFreshEntity(player)
        helper.assertTrue(!helper.getBlockState(pos).getValue(PlayerDetectorBlock.DETECTED), "a player behind the detector should not trigger it")
        helper.startSequence().thenExecute {
            val front = helper.absolutePos(pos.north(4))
            player.setPos(front.x + 0.5, front.y.toDouble(), front.z + 0.5)
        }.thenWaitUntil {
            helper.assertTrue(helper.getBlockState(pos).getValue(PlayerDetectorBlock.DETECTED), "a player in front should trigger the detector")
            helper.assertTrue(helper.level.getSignal(helper.absolutePos(pos), Direction.NORTH) == 0, "A detected player must suppress redstone")
        }.thenExecute { player.discard() }.thenWaitUntil {
            helper.assertTrue(!helper.getBlockState(pos).getValue(PlayerDetectorBlock.DETECTED), "the detector should turn off after the player leaves")
            helper.assertTrue(helper.level.getSignal(helper.absolutePos(pos), Direction.NORTH) == 15, "The empty detector must emit power")
        }.thenSucceed()
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 100)
    @JvmStatic
    fun concealedWireCarriesAndLosesSignal(helper: GameTestHelper) {
        val start = BlockPos(3, 3, 7)
        helper.setBlock(start, Blocks.REDSTONE_BLOCK)
        for (i in 1..6) helper.setBlock(start.east(i), CoreBlocks.CONCEALED_REDSTONE.get())
        helper.startSequence().thenWaitUntil {
            helper.assertTrue(helper.getBlockState(start.east(6)).getValue(ConcealedRedstoneBlock.POWER) == 10, "six wires should attenuate a signal to ten")
        }.thenExecute { helper.setBlock(start, Blocks.AIR) }.thenWaitUntil {
            helper.assertTrue((1..6).all { helper.getBlockState(start.east(it)).getValue(ConcealedRedstoneBlock.POWER) == 0 },
                "wire must lose power when the source is removed")
        }.thenSucceed()
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 100)
    @JvmStatic
    fun concealedRepeaterWorksWithoutSupport(helper: GameTestHelper) {
        helper.setBlock(POS, CoreBlocks.CONCEALED_REPEATER.get().defaultBlockState().setValue(RepeaterBlock.FACING, Direction.WEST))
        helper.setBlock(POS.west(), Blocks.REDSTONE_BLOCK)
        helper.succeedWhen {
            helper.assertTrue(helper.getBlockState(POS).`is`(CoreBlocks.CONCEALED_REPEATER.get()) && helper.getBlockState(POS)
                .getValue(RepeaterBlock.POWERED), "the concealed repeater should work in mid-air")
        }
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun chamberPlacesAndRemovesUpperParts(helper: GameTestHelper) {
        helper.setBlock(POS, MarsBlocks.CRYOGENIC_CHAMBER.get())
        val main = helper.absolutePos(POS)
        for (height in 1..2) helper.assertTrue(helper.getBlockEntity<PowerPartBlockEntity>(POS.above(height)).main == main,
            "upper chamber parts should point at the main block")
        helper.destroyBlock(POS.above(2))
        helper.assertBlockPresent(Blocks.AIR, POS)
        helper.assertBlockPresent(Blocks.AIR, POS.above())
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun chamberUpperPartsSurviveReloadAndActivateTheChamber(helper: GameTestHelper) {
        helper.setBlock(POS, MarsBlocks.CRYOGENIC_CHAMBER.get())
        for (height in 1..2) helper.getBlockEntity<PowerPartBlockEntity>(POS.above(height)).onLoad()
        helper.runAfterDelay(3) {
            val player = helper.makeMockPlayer(GameType.SURVIVAL)
            val main = helper.absolutePos(POS)
            for (height in 1..2) {
                val pos = POS.above(height)
                helper.assertTrue(helper.getBlockEntity<PowerPartBlockEntity>(pos).main == main,
                    "reloaded upper chamber parts should retain their main block")
                val absolute = helper.absolutePos(pos)
                helper.getBlockState(pos).useWithoutItem(helper.level, player,
                    BlockHitResult(Vec3.atCenterOf(absolute), Direction.NORTH, absolute, false))
                helper.assertTrue(player.isSleeping && player.sleepingPos.orElse(null) == main,
                    "using either upper part should activate the chamber")
                player.stopSleepInBed(true, true)
            }
            helper.succeed()
        }
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun chamberReloadRestoresMissingUpperParts(helper: GameTestHelper) {
        helper.setBlock(POS, MarsBlocks.CRYOGENIC_CHAMBER.get())
        for (height in 1..2) {
            helper.getBlockEntity<PowerPartBlockEntity>(POS.above(height)).main = null
            helper.setBlock(POS.above(height), Blocks.AIR)
        }
        helper.getBlockEntity<CryogenicBlockEntity>(POS).onLoad()
        val main = helper.absolutePos(POS)
        for (height in 1..2) helper.assertTrue(helper.getBlockEntity<PowerPartBlockEntity>(POS.above(height)).main == main,
            "loading a chamber should restore missing upper parts")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun chamberHealsAndEnforcesCooldown(helper: GameTestHelper) {
        helper.setBlock(POS, MarsBlocks.CRYOGENIC_CHAMBER.get())
        val chamber = helper.getBlockEntity<CryogenicBlockEntity>(POS)
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        player.health = 10f
        helper.assertTrue(chamber.sleep(player) && player.isSleeping, "the chamber should put the player to sleep")
        player.stopSleepInBed(false, false)
        helper.assertTrue(player.health == 15f && player.getData(UtilityFeature.cryoCooldown) > 0,
            "completed cryogenic sleep should heal five health and start a cooldown")
        helper.assertTrue(!chamber.sleep(player), "the chamber should reject reuse during cooldown")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun chamberIgnoresCooldownInCreativeMode(helper: GameTestHelper) {
        helper.setBlock(POS, MarsBlocks.CRYOGENIC_CHAMBER.get())
        val chamber = helper.getBlockEntity<CryogenicBlockEntity>(POS)
        val player = helper.makeMockPlayer(GameType.CREATIVE)
        player.setData(UtilityFeature.cryoCooldown, 6000)
        helper.assertTrue(chamber.sleep(player) && player.isSleeping, "creative players should ignore an existing cooldown")
        player.stopSleepInBed(false, false)
        helper.assertTrue(chamber.sleep(player) && player.isSleeping, "creative players should be able to use the chamber again immediately")
        player.stopSleepInBed(true, true)
        player.setData(UtilityFeature.cryoCooldown, 0)
        helper.assertTrue(chamber.sleep(player), "creative players without a cooldown should be able to use the chamber")
        player.stopSleepInBed(false, false)
        helper.assertTrue(player.getData(UtilityFeature.cryoCooldown) == 0, "creative use should not start a cooldown")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun telemetryLinksAndPersistsHealth(helper: GameTestHelper) {
        helper.setBlock(POS, CoreMachines.TELEMETRY_UNIT.get())
        val telemetry = helper.getBlockEntity<TelemetryBlockEntity>(POS)
        val cow = helper.spawn(EntityType.COW, POS.east(2))
        cow.health = cow.maxHealth / 2
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        val module = ItemStack(CoreItems.FREQUENCY_MODULE.get())
        player.setItemInHand(InteractionHand.MAIN_HAND, module)
        TelemetryLinks.onEntityClick(PlayerInteractEvent.EntityInteract(player, InteractionHand.MAIN_HAND, cow))
        val absolute = helper.absolutePos(POS)
        helper.getBlockState(POS).useItemOn(module, helper.level, player, InteractionHand.MAIN_HAND, BlockHitResult(Vec3.atCenterOf(absolute),
            Direction.UP, absolute, false))
        helper.assertTrue(telemetry.data.health == cow.health && telemetry.data.healthPercent == 50, "telemetry should report the linked entity's health")
        val saved = telemetry.saveWithoutMetadata(helper.level.registryAccess())
        telemetry.link(null)
        telemetry.loadCustomOnly(saved, helper.level.registryAccess())
        telemetry.sample()
        helper.assertTrue(telemetry.linkedId == cow.uuid && telemetry.data.healthPercent == 50, "the entity link should survive saving")
        helper.succeed()
    }
}
