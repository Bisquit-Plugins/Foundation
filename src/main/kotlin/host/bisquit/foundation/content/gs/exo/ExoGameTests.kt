package host.bisquit.foundation.content.gs.exo

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.test.CoreGameTests
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.world.InteractionHand
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.GameType
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.FarmBlock
import net.minecraft.world.level.block.RotatedPillarBlock
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate

@GameTestHolder(Foundation.ID)
@PrefixGameTestTemplate(false)
object ExoGameTests {
    private val GROUND = BlockPos(0, 1, 0)
    private val ABOVE = GROUND.above()

    private fun GameTestHelper.hit(pos: BlockPos) = absolutePos(pos).let { BlockHitResult(Vec3.atCenterOf(it), Direction.UP, it, false) }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun axeCutsGlowingLogIntoVioletLogAndJuice(helper: GameTestHelper) {
        helper.setBlock(GROUND, Barnards.GLOWING_LOG.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X))
        val axe = ItemStack(Items.IRON_AXE)
        helper.getBlockState(GROUND).useItemOn(axe, helper.level, helper.makeMockPlayer(GameType.SURVIVAL), InteractionHand.MAIN_HAND, helper.hit(GROUND))
        helper.assertBlockState(GROUND,
            { it.`is`(Barnards.VIOLET_LOG.get()) && it.getValue(RotatedPillarBlock.AXIS) == Direction.Axis.X }) { "glowing log was not cut" }
        helper.assertItemEntityPresent(Barnards.TREE_JUICE.get(), GROUND, 2.0)
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun reedFruitIsPickedByHand(helper: GameTestHelper) {
        helper.setBlock(GROUND, Barnards.GRASS.get())
        helper.setBlock(ABOVE, Barnards.REEDS.get().defaultBlockState().setValue(ReedsBlock.FRUITS, true))
        helper.getBlockState(ABOVE).useWithoutItem(helper.level, helper.makeMockPlayer(GameType.SURVIVAL), helper.hit(ABOVE))
        helper.assertBlockState(ABOVE, { it.`is`(Barnards.REEDS.get()) && !it.getValue(ReedsBlock.FRUITS) }) { "fruit was not picked" }
        helper.assertItemEntityPresent(Barnards.YELLOW_FRUITS.get(), ABOVE, 2.0)
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun dryFarmlandTurnsBackIntoBarnardaDirt(helper: GameTestHelper) {
        helper.setBlock(GROUND, Barnards.FARMLAND.get().defaultBlockState().setValue(FarmBlock.MOISTURE, 0))
        helper.getBlockState(GROUND).randomTick(helper.level, helper.absolutePos(GROUND), helper.level.random)
        helper.assertBlockPresent(Barnards.DIRT.get(), GROUND)
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun coveredGrassTurnsIntoItsPlanetsDirt(helper: GameTestHelper) {
        helper.setBlock(GROUND, Centauri.GRASS.get())
        helper.setBlock(ABOVE, Blocks.STONE)
        helper.succeedWhen {
            helper.getBlockState(GROUND).randomTick(helper.level, helper.absolutePos(GROUND), helper.level.random)
            helper.assertBlockPresent(Centauri.MUD.get(), GROUND)
        }
    }
}
