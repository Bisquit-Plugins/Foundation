package host.bisquit.foundation.world.settlement.test

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.test.CoreGameTests
import host.bisquit.foundation.world.settlement.*
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.util.RandomSource
import net.minecraft.world.SimpleContainer
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.GameType
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration
import net.minecraft.world.level.levelgen.structure.BoundingBox
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate
import java.util.Optional

@GameTestHolder(Foundation.ID)
@PrefixGameTestTemplate(false)
object SettlementTests {
    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun probeShiftClickRoutesBatteriesAndPlayerInventory(helper: GameTestHelper) {
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        val probe = SimpleContainer(6)
        val menu = CrashedProbeMenu(1, player.inventory, probe)
        player.inventory.setItem(9, ItemStack(Items.DIRT, 4))
        menu.quickMoveStack(player, 6)
        helper.assertTrue(probe.isEmpty && player.inventory.getItem(0).count == 4, "Ordinary shift-clicked items must move between player inventory and hotbar")
        player.inventory.setItem(10, ItemStack(BuiltInRegistries.ITEM.get(Foundation.id("battery"))))
        menu.quickMoveStack(player, 7)
        helper.assertTrue(probe.getItem(0).`is`(BuiltInRegistries.ITEM.get(Foundation.id("battery"))),
            "Shift-clicked batteries must enter the first probe slot")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun villageLayoutIsDeterministicAndBounded(helper: GameTestHelper) {
        for (seed in 0L..63L) {
            val village = VillageLayout(RandomSource.create(seed), 2, 2)
            helper.assertTrue(village.pieces.first() is VillageStart, "Village lost its well")
            helper.assertTrue(village.pieces.any { it is VillageHouse || it is VillageWoodHut }, "Village has no house: $seed")
            helper.assertTrue(signature(village.pieces) == signature(VillageLayout(RandomSource.create(seed), 2, 2).pieces), "Village changes for seed $seed")
            village.weights.forEach { helper.assertTrue(it.count <= it.limit, "Village exceeds ${it.kind} limit") }
            for ((index, piece) in village.pieces.withIndex()) for (other in village.pieces.drop(index + 1))
                helper.assertTrue(!piece.boundingBox.intersects(other.boundingBox), "Village pieces overlap: $seed")
        }
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY, skyAccess = true)
    @JvmStatic
    fun villageHousePlacesItsDomeAndFourVillagers(helper: GameTestHelper) {
        val origin = helper.absolutePos(BlockPos(0, 9, 0))
        val house = VillageHouse(PieceData(BoundingBox(origin.x, origin.y, origin.z, origin.x + 16, origin.y + 8, origin.z + 16), Direction.NORTH))
        house.grounded = true
        house.build(placement(helper, house))
        helper.assertBlockPresent(settlementBlock("tin_decoration_block_1"), 8, 9, 8)
        helper.assertBlockPresent(Blocks.GLASS, 8, 18, 8)
        helper.assertTrue(house.villagersSpawned == 4, "House did not spawn four villagers")
        helper.assertTrue(helper.getEntities(BuiltInRegistries.ENTITY_TYPE.get(Foundation.id("alien_villager"))).size == 4,
            "Villagers escaped the house test")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY, skyAccess = true)
    @JvmStatic
    fun probeCarvesACraterAndUnpacksItsLoot(helper: GameTestHelper) {
        val groundY = 90
        for (x in 0..15) for (z in 0..15) for (y in groundY - 9..groundY) helper.setBlock(x, y, z, settlementBlock("venus_soft_rock"))
        val seed = (0L..1000L).map { it * 341873128712L }.first { 5 + RandomSource.create(it).nextInt(4) <= 6 }
        val feature = CrashedProbeFeature()
        val result = feature.place(FeaturePlaceContext(Optional.empty(), helper.level, helper.level.chunkSource.generator,
            RandomSource.create(seed), helper.absolutePos(BlockPos(16, groundY + 1, 16)), NoneFeatureConfiguration.INSTANCE))
        helper.assertTrue(result, "Probe feature refused flat ground")
        val radius = 5 + RandomSource.create(seed).nextInt(4)
        val pos = helper.absolutePos(BlockPos(8, groundY + 1 - radius, 8))
        val probe = helper.level.getBlockEntity(pos) as? CrashedProbeBlockEntity
        helper.assertTrue(probe != null && probe.lootTable == CrashedProbeBlockEntity.LOOT && probe.dropCore, "Probe has no loot or core")
        val inventory = requireNotNull(probe)
        helper.assertTrue((0 until inventory.containerSize).any { !inventory.getItem(it).isEmpty }, "Probe loot generated no items")
        helper.assertTrue(inventory.lootTable == null, "Probe loot was not consumed")
        helper.succeed()
    }

    private fun signature(pieces: List<SettlementPiece>) = pieces.map { listOf(it.kind, it.boundingBox.toString(), it.direction.toString(),
        it.data.details.toString()) }
    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun villageLampTorchesHangOnTheLampInEveryDirection(helper: GameTestHelper) {
        val torch = settlementBlock("glowstone_wall_torch")
        listOf(Direction.NORTH to BlockPos(4, 2, 4), Direction.EAST to BlockPos(11, 2, 4), Direction.SOUTH to BlockPos(4, 2, 11),
            Direction.WEST to BlockPos(11, 2, 11)).forEach { (direction, at) ->
            val origin = helper.absolutePos(at)
            val lamp = VillageTorch(PieceData(BoundingBox.orientBox(origin.x, origin.y, origin.z, 0, 0, 0, 3, 4, 2, direction), direction))
            lamp.grounded = true
            lamp.build(placement(helper, lamp))
        }
        val torches = BlockPos.betweenClosed(helper.absolutePos(BlockPos(0, 2, 0)), helper.absolutePos(BlockPos(15, 6, 15)))
            .filter { helper.level.getBlockState(it).`is`(torch) }.map { it.immutable() }
        helper.assertTrue(torches.size == 16, "Every lamp must have four torches, found ${torches.size}")
        torches.forEach { helper.assertTrue(helper.level.getBlockState(it).canSurvive(helper.level, it), "The torch at $it must hang on its lamp") }
        helper.succeed()
    }

    private fun placement(helper: GameTestHelper, piece: SettlementPiece): Placement {
        val min = helper.absolutePos(BlockPos.ZERO)
        return Placement(helper.level, RandomSource.create(1234), BoundingBox(min.x, helper.level.minBuildHeight, min.z, min.x + 15,
            helper.level.maxBuildHeight - 1, min.z + 15), piece)
    }
}
