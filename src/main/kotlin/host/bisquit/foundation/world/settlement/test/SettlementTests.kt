package host.bisquit.foundation.world.settlement.test

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.test.CoreGameTests
import host.bisquit.foundation.gadget.GadgetFeature
import host.bisquit.foundation.logistics.CargoMachine
import host.bisquit.foundation.utility.MagneticCraftingBlockEntity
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
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration
import net.minecraft.world.level.levelgen.structure.BoundingBox
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate
import java.util.Optional

@GameTestHolder(Foundation.ID)
@PrefixGameTestTemplate(false)
object SettlementTests {
    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun controlRoomEntranceUsesAsteroidDecoration(helper: GameTestHelper) {
        val config = BaseConfiguration.random(148, RandomSource.create(1)).copy(hangar = false, baseType = BaseType.HUMANOID)
        val origin = helper.absolutePos(BlockPos(2, 2, 2))
        val data = baseData(config, BoundingBox(origin.x, origin.y, origin.z, origin.x + 8, origin.y + 6, origin.z + 7), Direction.NORTH, 8, 6, 7)
        data.details.putInt("Room", RoomType.CONTROL.ordinal)
        val room = BaseRoom(data)
        room.build(placement(helper, room))
        helper.assertTrue(helper.level.getBlockState(origin.offset(4, 0, 0)).`is`(settlementBlock("asteroid_decoration")),
            "Control room entrance must use asteroid decoration")
        helper.succeed()
    }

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
    fun medicalRoomContainsLegacyCraftingMatrices(helper: GameTestHelper) {
        val config = BaseConfiguration.random(148, RandomSource.create(1)).copy(hangar = false, baseType = BaseType.HUMANOID)
        val origin = helper.absolutePos(BlockPos(2, 2, 2))
        val data = baseData(config, BoundingBox(origin.x, origin.y, origin.z, origin.x + 8, origin.y + 6, origin.z + 7), Direction.NORTH, 8, 6, 7)
        data.details.putInt("Room", RoomType.MEDICAL.ordinal)
        val room = BaseRoom(data)
        room.build(placement(helper, room))
        for (x in 4..6) {
            val pos = origin.offset(x, 1, 3)
            val table = helper.level.getBlockEntity(pos) as MagneticCraftingBlockEntity
            val semi = (((pos.y * 379 + pos.x) * 373 + pos.z) * 7) and 15
            val expected = when (semi % 4) {
                1 -> mapOf(1 to Items.IRON_INGOT, 3 to Items.IRON_INGOT)
                2 -> mapOf(semi % 9 to if (semi % 13 < 6) Items.CREEPER_HEAD else Items.ZOMBIE_HEAD)
                3 -> mapOf(0 to Items.IRON_INGOT, 1 to Items.IRON_INGOT, 3 to Items.IRON_INGOT, 4 to Items.STICK, 7 to Items.STICK)
                else -> emptyMap()
            }
            helper.assertTrue((0..8).all { slot -> expected[slot]?.let { table.grid.getItem(slot).`is`(it) } ?: table.grid.getItem(slot).isEmpty },
                "Medical room's crafting matrix differs from legacy")
        }
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun storeRoomContainsLegacyCargo(helper: GameTestHelper) {
        val config = BaseConfiguration.random(148, RandomSource.create(1)).copy(hangar = false, baseType = BaseType.HUMANOID)
        val origin = helper.absolutePos(BlockPos(2, 2, 2))
        val data = baseData(config, BoundingBox(origin.x, origin.y, origin.z, origin.x + 8, origin.y + 6, origin.z + 7), Direction.NORTH, 8, 6, 7)
        data.details.putInt("Room", RoomType.STORE.ordinal)
        val room = BaseRoom(data)
        room.build(placement(helper, room))
        val pos = origin.offset(2, 1, 2)
        val loader = helper.level.getBlockEntity(pos) as CargoMachine
        helper.assertTrue(loader.locked && (1..14).all(loader::isSlotLocked), "Generated store loaders must lock every cargo slot")
        val semi = (((pos.y * 379 + pos.x) * 373 + pos.z) * 7) and 15
        val counts = (1..14).map { loader.inventory[it] }.groupBy { BuiltInRegistries.ITEM.getKey(it.item).path }
            .mapValues { (_, stacks) -> stacks.sumOf { it.count } }
        helper.assertTrue(counts == mapOf("poisonous_potato" to 256, "rotten_flesh" to 64, "steel_pole" to semi % 31 + 2,
            "slimeling_cargo" to semi % 2 + 1, "thermal_cloth" to semi % 23 + 41, "oil_canister" to 5, "ghast_tear" to 3),
                "Store cargo differs from legacy: $counts")
        val unloader = helper.level.getBlockEntity(origin.offset(2, 1, 4)) as CargoMachine
        helper.assertTrue((1..14).all { unloader.inventory[it].isEmpty }, "The old generator only stocked loaders")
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

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun baseLayoutAndConfigurationFollowLegacyRanges(helper: GameTestHelper) {
        for (seed in 0L..63L) {
            fun layout(): BaseLayout {
                val random = RandomSource.create(seed)
                return BaseLayout(BaseConfiguration.random(148, random), random, 0, 0, 15)
            }
            val base = layout()
            val config = base.configuration
            helper.assertTrue(config.y in 146..150 && config.roomDepth in 5..7 && config.roomsNo in 2..3, "Base configuration outside ranges")
            helper.assertTrue(config.roomHeight == if (config.hangar) 6 else config.baseType.height, "Base height outside ranges")
            helper.assertTrue(!config.hangar || config.roomTypes.take(4).contains(RoomType.STORE), "Hangar has no lower cargo room")
            helper.assertTrue(signature(base.pieces) == signature(layout().pieces), "Base changes for seed $seed")
            val serialization = StructurePieceSerializationContext.fromLevel(helper.level)
            for (piece in base.pieces) {
                val saved = piece.createTag(serialization)
                val restored = Settlements.pieceTypes.getValue(piece.kind).get().load(serialization, saved)
                helper.assertTrue(restored is BasePiece && restored.configuration == config && restored.direction == piece.direction &&
                    restored.data.details == piece.data.details, "Base piece lost configuration when saved: ${piece.kind}")
            }
            for ((index, piece) in base.pieces.withIndex()) for (other in base.pieces.drop(index + 1)) {
                val a = piece.boundingBox; val b = other.boundingBox
                val overlaps = a.minX() < b.maxX() && a.maxX() > b.minX() && a.minY() < b.maxY() && a.maxY() > b.minY() && a.minZ() < b.maxZ() &&
                    a.maxZ() > b.minZ()
                helper.assertTrue(!overlaps, "Base interiors overlap at seed $seed: ${piece.kind}, ${other.kind}")
            }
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

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun baseCrewRoomPlacesWallsAndStockedBrewingStands(helper: GameTestHelper) {
        val random = RandomSource.create(1)
        val config = BaseConfiguration.random(148, random).copy(hangar = false, baseType = BaseType.HUMANOID)
        val origin = helper.absolutePos(BlockPos(2, 2, 2))
        val data = baseData(config, BoundingBox(origin.x, origin.y, origin.z, origin.x + 8, origin.y + 6, origin.z + 7), Direction.NORTH, 8, 6, 7)
        data.details.putInt("Room", RoomType.CREW.ordinal)
        val room = BaseRoom(data)
        room.build(placement(helper, room))
        helper.assertBlockPresent(settlementBlock("tin_decoration_block_2"), 2, 2, 2)
        val stand = helper.level.getBlockEntity(origin.offset(2, 2, 1)) as? BrewingStandBlockEntity
        helper.assertTrue(stand != null && (0..2).all { !stand.getItem(it).isEmpty }, "Base brewing stand lost its potions")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun engineeringRoomPlacesWorkbenchPartsAndSchematics(helper: GameTestHelper) {
        val config = BaseConfiguration.random(148, RandomSource.create(3)).copy(hangar = false, baseType = BaseType.HUMANOID)
        val origin = helper.absolutePos(BlockPos(2, 2, 2))
        val data = baseData(config, BoundingBox(origin.x, origin.y, origin.z, origin.x + 8, origin.y + 6, origin.z + 7), Direction.NORTH, 8, 6, 7)
        data.details.putInt("Room", RoomType.ENGINEERING.ordinal)
        val room = BaseRoom(data)
        room.build(placement(helper, room))
        helper.assertBlockPresent(settlementBlock("nasa_workbench"), 6, 3, 6)
        helper.assertBlockPresent(settlementBlock("multiblock_part"), 6, 4, 6)
        helper.assertTrue(helper.getEntities(GadgetFeature.hangingSchematic.get()).size == 2, "Engineering room lost its two schematics")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun baseRoomPalettesSupportEverySpeciesAndOrientation(helper: GameTestHelper) {
        val origin = helper.absolutePos(BlockPos(3, 2, 3))
        for (type in BaseType.entries) for (hangar in listOf(false, true)) for (direction in Direction.Plane.HORIZONTAL) for (roomType in RoomType.entries) {
            for (x in 1..13) for (y in 1..11) for (z in 1..13) helper.level.setBlock(helper.absolutePos(BlockPos(x, y, z)), Blocks.AIR.defaultBlockState(), 2)
            val config = BaseConfiguration.random(148, RandomSource.create(1)).copy(baseType = type, hangar = hangar)
            val data = baseData(config, BoundingBox(origin.x, origin.y, origin.z, origin.x + 8, origin.y + config.roomHeight + 1, origin.z + 8), direction,
                8, config.roomHeight + 1, 8)
            data.details.putInt("Room", roomType.ordinal)
            val room = BaseRoom(data)
            room.build(placement(helper, room))
            helper.assertBlockPresent(config.wall.block, 3, 2, 3)
        }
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
