package host.bisquit.foundation.display.test

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.content.core.blocks.CoreMachines
import host.bisquit.foundation.content.core.items.CoreItems
import host.bisquit.foundation.core.test.CoreGameTests
import host.bisquit.foundation.display.DisplayBlock
import host.bisquit.foundation.display.DisplayBlockEntity
import host.bisquit.foundation.display.DisplayMap
import host.bisquit.foundation.display.MapRegion
import host.bisquit.foundation.display.MapSamples
import host.bisquit.foundation.display.TelemetryText
import host.bisquit.foundation.utility.TelemetryBlockEntity
import host.bisquit.foundation.utility.TelemetryData
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.network.chat.Component
import net.minecraft.world.InteractionHand
import net.minecraft.world.entity.EntityType
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.GameType
import net.minecraft.world.level.block.Blocks
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate

@GameTestHolder(Foundation.ID)
@PrefixGameTestTemplate(false)
object DisplayGameTests {
    private val START = BlockPos(2, 4, 7)

    private fun screen(helper: GameTestHelper, pos: BlockPos) = helper.getBlockEntity<DisplayBlockEntity>(pos)
    private fun place(helper: GameTestHelper, pos: BlockPos, facing: Direction = Direction.NORTH) {
        helper.setBlock(pos, CoreMachines.DISPLAY_SCREEN.get().defaultBlockState().setValue(DisplayBlock.FACING, facing))
    }

    private fun wall(helper: GameTestHelper, width: Int): List<DisplayBlockEntity> {
        for (x in 0 until width) {
            val top = START.east(x)
            place(helper, top)
            place(helper, top.below())
            helper.useBlock(top)
            if (x > 0) helper.useBlock(top.west())
        }
        return (0 until width).flatMap { x -> listOf(screen(helper, START.east(x)), screen(helper, START.east(x).below())) }
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun wallJoinsAndSharesChannel(helper: GameTestHelper) {
        val tiles = wall(helper, 3)
        helper.assertTrue(tiles.all { it.width == 3 && it.height == 2 }, "the complete 3 by 2 rectangle should join")
        helper.assertTrue(tiles.count { it.isCorner } == 1 && tiles.map { it.corner }.distinct().size == 1, "the wall should have one corner")
        val before = tiles[0].channel
        helper.useBlock(START.below().east())
        helper.assertTrue(tiles.all { it.channel == (before + 1) % DisplayBlockEntity.CHANNELS }, "clicking any screen should advance the entire wall")
        helper.setBlock(START.north(), Blocks.REDSTONE_BLOCK)
        helper.assertTrue(tiles.all { it.channel == (before + 1) % DisplayBlockEntity.CHANNELS }, "redstone neighbor changes must not change the channel")
        val extra = START.east(3)
        place(helper, extra)
        helper.useBlock(extra)
        helper.assertTrue(screen(helper, extra).width == 1 && screen(helper, extra).height == 1 && tiles.all { it.width == 3 && it.height == 2 },
            "a single screen must not take part of a taller rectangle")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun brokenMiddleSplitsIntoPairsAndSingle(helper: GameTestHelper) {
        wall(helper, 3)
        helper.destroyBlock(START.east())
        val left = screen(helper, START)
        val right = screen(helper, START.east(2))
        val middle = screen(helper, START.east().below())
        helper.assertTrue(left.width == 1 && left.height == 1 && right.width == 1 && right.height == 2,
            "legacy split should be top-left single and right column, got left ${left.width}x${left.height}, " +
                "right ${right.width}x${right.height}, middle ${middle.width}x${middle.height}")
        helper.assertTrue(middle.width == 2 && middle.height == 1 && screen(helper, START.below()).corner == middle.corner,
            "the bottom-left two screens should become a horizontal pair")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun maximumAndThinStripsAreRefused(helper: GameTestHelper) {
        val tiles = wall(helper, 10)
        helper.assertTrue(tiles.take(18).all { it.width == 9 && it.height == 2 }, "the first nine columns should join")
        helper.assertTrue(tiles.drop(18).all { it.width == 1 && it.height == 2 }, "the tenth column must not extend the screen past nine")
        val strip = BlockPos(3, 8, 7)
        for (x in 0..2) place(helper, strip.east(x))
        helper.useBlock(strip)
        helper.useBlock(strip.east())
        helper.assertTrue(screen(helper, strip).width == 2 && screen(helper, strip.east(2)).width == 1, "3 by 1 strips should be refused")
        for (x in 0..1) place(helper, BlockPos(3 + x, 2, 11), Direction.UP)
        helper.useBlock(BlockPos(3, 2, 11))
        helper.assertTrue(screen(helper, BlockPos(3, 2, 11)).width == 1, "floor screens stay single")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun tallAssemblyJoinsUpToMaxHeight(helper: GameTestHelper) {
        val start = BlockPos(3, 13, 7)
        for (y in 0 until 10) {
            val row = start.below(y)
            place(helper, row)
            place(helper, row.east())
            helper.useBlock(row)
            if (y > 0) helper.useBlock(row.above())
        }
        helper.assertTrue((0 until 9).all { y -> screen(helper, start.below(y)).let { it.width == 2 && it.height == DisplayBlockEntity.MAX_SIZE } },
            "a two-wide column clicked top to bottom must join into one screen of the maximum height")
        helper.assertTrue(screen(helper, start.below(9)).let { it.width == 2 && it.height == 1 }, "the row past the maximum height must stay a separate pair")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun wrenchSplitsAndRotatedScreenStillWorks(helper: GameTestHelper) {
        wall(helper, 3)
        val player = helper.makeMockPlayer(GameType.CREATIVE)
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack(CoreItems.STANDARD_WRENCH.get()))
        helper.useBlock(START, player)
        val rotated = screen(helper, START)
        helper.assertTrue(rotated.facing == Direction.EAST && rotated.width == 1 && rotated.height == 1, "wrench rotation must split the old screen")
        val before = rotated.channel
        helper.useBlock(START)
        helper.assertTrue(rotated.channel == (before + 1) % DisplayBlockEntity.CHANNELS, "a rotated screen must still accept channel changes")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun screenStateSurvivesSaving(helper: GameTestHelper) {
        val tiles = wall(helper, 3)
        for (original in tiles) {
            val copy = DisplayBlockEntity(original.blockPos, original.blockState)
            copy.loadCustomOnly(original.saveWithoutMetadata(helper.level.registryAccess()), helper.level.registryAccess())
            helper.assertTrue(copy.channel == original.channel && copy.width == 3 && copy.height == 2 && copy.corner == original.corner &&
                copy.isCorner == original.isCorner,
                "channel, dimensions, offsets and corner must survive saving")
        }
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY, skyAccess = true)
    @JvmStatic
    fun mapSamplesKnownBlocksAndTintsHeights(helper: GameTestHelper) {
        val origin = BlockPos(5, 20, 5)
        helper.setBlock(origin, Blocks.RED_CONCRETE)
        helper.setBlock(origin.east(), Blocks.BLUE_CONCRETE)
        helper.setBlock(origin.south(), Blocks.SNOW_BLOCK)
        helper.setBlock(origin.south().east().above(2), Blocks.GRASS_BLOCK)
        val samples = MapSamples(2, 2)
        DisplayMap.sampleRows(helper.level, helper.absolutePos(origin), samples, 1, 0, 2)
        val blocks = listOf(Blocks.RED_CONCRETE, Blocks.BLUE_CONCRETE, Blocks.SNOW_BLOCK, Blocks.GRASS_BLOCK)
        val positions = listOf(origin, origin.east(), origin.south(), origin.south().east().above(2))
        positions.forEachIndexed { index, position ->
            val pos = helper.absolutePos(position)
            helper.assertTrue(samples.colors[index] == blocks[index].defaultBlockState().getMapColor(helper.level, pos).col && samples.heights[index] == pos.y,
                "map pixels must use the top block's color and height")
        }
        val tinted = MapSamples(2, 2)
        intArrayOf(0x804020, 0x804020, 0x804020, 0).copyInto(tinted.colors)
        intArrayOf(68, 162, 21, 68).copyInto(tinted.heights)
        val colors = DisplayMap.build(tinted)
        helper.assertTrue(colors.contentEquals(intArrayOf(0xFF804020.toInt(), 0xFFFF8040.toInt(), 0xFF804020.toInt(), 0xFF000000.toInt())),
            "Height tint must use the legacy multiplier only above sea level")
        val pixels = IntArray(DisplayMap.SIZE * DisplayMap.SIZE) { colors[it % 4] }
        val changed = pixels.copyOf().also { it[5 + 7 * DisplayMap.SIZE] = 0xFF123456.toInt(); it[9 + 3 * DisplayMap.SIZE] = 0xFF654321.toInt() }
        val region = DisplayMap.changed(pixels, changed)
        helper.assertTrue(region == MapRegion(5, 3, 5, 5) && DisplayMap.changed(pixels, pixels.copyOf()) == null,
            "A map update must cover exactly the changed pixels")
        val received = pixels.copyOf()
        DisplayMap.decode(DisplayMap.encode(changed, requireNotNull(region)), region) { x, y, color -> received[x + y * DisplayMap.SIZE] = color }
        helper.assertTrue(received.contentEquals(changed), "Applying a map update must reproduce the new image")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun telemetryZombieAndNoLinkLines(helper: GameTestHelper) {
        val pos = BlockPos(7, 4, 7)
        helper.setBlock(pos, CoreMachines.TELEMETRY_UNIT.get())
        val unit = helper.getBlockEntity<TelemetryBlockEntity>(pos)
        val zombie = helper.spawn(EntityType.ZOMBIE, pos.east(2))
        zombie.isNoAi = true
        zombie.setNoGravity(true)
        zombie.isInvulnerable = true
        zombie.health = zombie.maxHealth / 2
        unit.link(zombie)
        val lines = TelemetryText.lines(unit.data)
        helper.assertTrue(lines[0].string == zombie.name.string && lines[2].string.endsWith(": 50%") && lines[3].string.startsWith("40 "),
            "zombies should show their name, health and pulse")
        helper.assertTrue(lines[4].string.isEmpty() && lines[5].string.isEmpty(), "zombies should not show player oxygen or food")
        unit.link(null)
        val noLink = TelemetryText.lines(unit.data)
        helper.assertTrue(noLink[1].string == Component.translatable("gui.foundation.display.nolink").string, "an unlinked unit should show no link")
        helper.assertTrue(noLink[3].string.isEmpty(), "An unlinked unit must not display a clock")
        helper.assertTrue(TelemetryText.lines(TelemetryData())[3].string == "06:00:00", "A screen without a telemetry unit must display the time")
        val rocket = TelemetryText.lines(TelemetryData(name = "Rocket", fuel = 75, countdown = 200, speed = 0.5))
        helper.assertTrue(rocket[2].string.endsWith(": 10") && rocket[4].string.contains("10.00") && rocket[5].string.endsWith(": 75%"),
            "rocket lines should convert countdown ticks and speed")
        unit.link(zombie)
        place(helper, pos.south(5))
        repeat(4) { helper.useBlock(pos.south(5)) }
        val display = screen(helper, pos.south(5))
        helper.startSequence().thenWaitUntil {
            helper.assertTrue(display.telemetry.healthPercent == 50, "The display must find a nonadjacent telemetry unit within 32 blocks")
            helper.assertTrue(display.portrait?.id == zombie.uuid && display.portrait?.type == BuiltInRegistries.ENTITY_TYPE.getKey(EntityType.ZOMBIE),
                "the display should supply the entity identity missing from the unit's data")
        }.thenExecute {
            val copy = DisplayBlockEntity(display.blockPos, display.blockState)
            copy.loadCustomOnly(display.saveWithoutMetadata(helper.level.registryAccess()), helper.level.registryAccess())
            helper.assertTrue(copy.telemetry == display.telemetry && copy.portrait == display.portrait,
                "the telemetry snapshot and preview identity should survive saving")
            unit.link(null)
        }.thenWaitUntil {
            helper.assertTrue(display.telemetry.name.isEmpty() && display.portrait == null, "unlinking must reach the display's synchronized snapshot")
        }.thenSucceed()
    }
}
