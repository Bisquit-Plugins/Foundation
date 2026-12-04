package host.bisquit.foundation.miner.test

import com.mojang.authlib.GameProfile
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.test.CoreGameTests
import host.bisquit.foundation.miner.AstroMiner
import host.bisquit.foundation.miner.MinerBase
import host.bisquit.foundation.miner.MinerBaseSingleBlock
import host.bisquit.foundation.miner.MinerFeature
import host.bisquit.foundation.miner.MinerOwnerData
import host.bisquit.foundation.miner.MinerOwners
import host.bisquit.foundation.miner.MinerRules
import host.bisquit.foundation.miner.MinerState
import host.bisquit.foundation.miner.MinerTickets
import host.bisquit.foundation.miner.OwnedMiner
import host.bisquit.foundation.miner.cube
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.NbtUtils
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.context.UseOnContext
import net.minecraft.world.level.ForcedChunksSavedData
import net.minecraft.world.level.GameType
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.common.util.FakePlayerFactory
import net.neoforged.neoforge.event.entity.player.PlayerEvent
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate
import java.util.UUID

@GameTestHolder(Foundation.ID)
@PrefixGameTestTemplate(false)
object MinerGameTests {
    private val MAIN = BlockPos(7, 3, 9)
    private fun block(id: String) = BuiltInRegistries.BLOCK.get(Foundation.id(id))

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun eightBlocksMergeAndDropWhenPartBreaks(helper: GameTestHelper) {
        cube(MAIN).forEach { helper.setBlock(it, block("miner_base")) }
        helper.startSequence().thenWaitUntil {
            helper.assertTrue(helper.level.getBlockEntity(helper.absolutePos(MAIN)) is MinerBase, "eight singles should form the base")
        }.thenExecute {
            val base = helper.getBlockEntity<MinerBase>(MAIN)
            helper.assertTrue(base.complete, "the master should own all seven parts")
            base.inventory[1] = ItemStack(Items.IRON_ORE, 3)
            helper.destroyBlock(MAIN.offset(1, 1, 1))
            helper.assertTrue(cube(MAIN).all { helper.getBlockState(it).isAir }, "breaking a part must remove the assembled base")
            helper.assertItemEntityCountIs(block("miner_base").asItem(), MAIN, 3.0, 8)
            helper.assertItemEntityPresent(Items.IRON_ORE, MAIN, 3.0)
        }.thenSucceed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun breakingMasterDropsEightAndPortsMatchDockFace(helper: GameTestHelper) {
        val base = helper.base()
        val main = base.blockPos
        val side = main.offset(1, 0, 1)
        helper.assertTrue(helper.level.getCapability(Capabilities.EnergyStorage.BLOCK, side, Direction.SOUTH) != null, "parts should accept power on the back")
        helper.assertTrue(helper.level.getCapability(Capabilities.EnergyStorage.BLOCK, main, Direction.NORTH) == null, "the front is not a power input")
        helper.assertTrue(helper.level.getCapability(Capabilities.ItemHandler.BLOCK, side, Direction.NORTH) == null,
            "the docking face should be closed to cargo pipes")
        val output = helper.level.getCapability(Capabilities.ItemHandler.BLOCK, side, Direction.UP)
        helper.assertTrue(output != null, "a part should expose the shared cargo output")
        helper.assertTrue(output?.insertItem(1, ItemStack(Items.STONE), false)?.count == 1, "automation must not insert cargo")
        helper.level.destroyBlock(main, true)
        helper.assertTrue(cube(MAIN).all { helper.getBlockState(it).isAir }, "breaking the master must remove its parts")
        helper.assertItemEntityCountIs(block("miner_base").asItem(), MAIN, 3.0, 8)
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun itemRequiresCompletePoweredUnlinkedBase(helper: GameTestHelper) {
        val base = helper.base(powered = false)
        val player = helper.player()
        val item = ItemStack(BuiltInRegistries.ITEM.get(Foundation.id("astro_miner")))
        val context = UseOnContext(helper.level, player, InteractionHand.MAIN_HAND, item,
            BlockHitResult(Vec3.atCenterOf(base.blockPos), Direction.UP, base.blockPos, false))
        helper.assertTrue(item.item.onItemUseFirst(item, context) == InteractionResult.FAIL, "an unpowered base must reject deployment")
        helper.assertTrue(base.linkedMinerId == null, "failure must not link a miner")
        base.energy.stored = base.energy.capacity
        helper.assertTrue(item.item.onItemUseFirst(item, context) == InteractionResult.SUCCESS, "a complete powered base must deploy the item")
        val miner = base.linkedMiner()
        helper.assertTrue(miner != null && miner.posBase == base.blockPos && miner.aiState == MinerState.ATBASE, "miner and base must link while docked")
        helper.assertTrue(item.isEmpty, "survival deployment must consume the miner item")
        item.count = 1
        helper.assertTrue(item.item.onItemUseFirst(item, context) == InteractionResult.FAIL, "the same base must reject a second miner")
        miner?.discard()
        helper.level.destroyBlock(base.blockPos.offset(1, 1, 1), false)
        helper.assertTrue(item.item.onItemUseFirst(item, context) != InteractionResult.SUCCESS, "an incomplete base must reject deployment")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun sixMinerLimitAndCreativeExemption(helper: GameTestHelper) {
        val base = helper.base()
        val player = helper.player()
        val owners = player.getData(MinerOwners.DATA)
        repeat(MinerOwners.LIMIT) { owners.miners[UUID.randomUUID()] = OwnedMiner(helper.level.dimension().location(), base.blockPos.asLong(), false) }
        val stack = ItemStack(BuiltInRegistries.ITEM.get(Foundation.id("astro_miner")))
        val context = UseOnContext(helper.level, player, InteractionHand.MAIN_HAND, stack,
            BlockHitResult(Vec3.atCenterOf(base.blockPos), Direction.UP, base.blockPos, false))
        helper.assertTrue(stack.item.onItemUseFirst(stack, context) == InteractionResult.FAIL && base.linkedMinerId == null,
            "a survival player with six miners must not deploy a seventh")
        player.setGameMode(GameType.CREATIVE)
        helper.assertTrue(stack.item.onItemUseFirst(stack, context) == InteractionResult.SUCCESS, "creative players must be exempt from the miner limit")
        helper.assertTrue(stack.count == 1 && owners.count == MinerOwners.LIMIT, "creative deployment must not consume the item or increase the survival count")
        base.linkedMiner()?.discard()
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun minerDestroyedWhileOwnerOfflineLeavesTheLimit(helper: GameTestHelper) {
        val base = helper.base()
        val player = helper.player()
        val miner = AstroMiner.docked(base, player)
        val owners = player.getData(MinerOwners.DATA)
        owners.miners[miner.uuid] = OwnedMiner(helper.level.dimension().location(), miner.chunkPosition().toLong(), false)
        miner.serverTick(null)
        miner.discard()
        MinerOwners.login(PlayerEvent.PlayerLoggedInEvent(player))
        helper.assertTrue(miner.uuid !in owners.miners, "a miner destroyed while its owner was offline must stop counting at their next login")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun offlineResumesRouteAndStuckMinerRetries(helper: GameTestHelper) {
        val base = helper.base()
        val player = helper.player()
        val miner = AstroMiner.docked(base, player)
        base.link(miner)
        miner.energyLevel = AstroMiner.MAX_ENERGY
        miner.aiState = MinerState.MINING
        miner.minePoints += helper.absolutePos(BlockPos(8, 4, 3))
        miner.waypointBase?.let(miner.wayPoints::addLast)
        miner.serverTick(null)
        helper.assertTrue(miner.aiState == MinerState.OFFLINE && miner.deltaMovement == Vec3.ZERO, "an offline owner must pause the miner")
        helper.assertTrue(MinerTickets.chunks(helper.level, miner.uuid).isEmpty() && miner.minePoints.isNotEmpty(),
            "offline miners must release tickets and retain their route")
        miner.serverTick(player)
        helper.assertTrue(miner.aiState == MinerState.MINING, "the owner's return must resume mining")
        miner.aiState = MinerState.STUCK
        miner.energyLevel = 0
        miner.tickCount = 600
        miner.serverTick(player)
        helper.assertTrue(miner.aiState == MinerState.RETURNING && miner.energyLevel > 0, "a stuck miner must retry with emergency return energy")
        miner.discard()
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 400)
    @JvmStatic
    fun minesStoneThreeBlocksAheadAndUsesEnergy(helper: GameTestHelper) {
        val (base, miner) = helper.miner()
        for (x in 6..9) for (y in 2..5) helper.setBlock(BlockPos(x, y, 6), Blocks.STONE)
        helper.pointNorth(miner)
        miner.posTarget = helper.absolutePos(BlockPos(8, 4, 5))
        val energy = miner.energyLevel
        helper.succeedWhen {
            helper.assertTrue(helper.getBlockState(BlockPos(8, 3, 6)).isAir, "the mining head must cut into the wall three blocks away")
            helper.assertTrue(miner.mineCount > 0 && miner.inventory.rules.indices.any { miner.inventory[it].`is`(Items.STONE) },
                "the miner must collect stone blocks")
            helper.assertTrue(miner.energyLevel < energy, "mining must consume power")
            helper.assertTrue(miner.z < base.blockPos.z, "the miner must fly into its tunnel")
            helper.assertTrue(miner.aiState == MinerState.MINING && miner.minePoints.size == 14,
                "reaching the target must begin the fourteen-point mining pattern")
            miner.discard()
        }
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 200)
    @JvmStatic
    fun immuneBlocksAndBlockEntitiesSurviveMining(helper: GameTestHelper) {
        val (_, miner) = helper.miner()
        val immune = BlockPos(8, 3, 6)
        helper.setBlock(immune, Blocks.MOSSY_COBBLESTONE)
        helper.setBlock(BlockPos(7, 3, 6), Blocks.CHEST)
        helper.assertTrue(helper.getBlockState(immune).`is`(MinerRules.IMMUNE), "the old blacklist must be populated through the immune tag")
        helper.pointNorth(miner)
        helper.succeedWhen {
            helper.assertTrue(miner.aiState == MinerState.RETURNING || miner.aiState == MinerState.DOCKING || miner.aiState == MinerState.ATBASE,
                "an obstructed miner must return")
            helper.assertBlockPresent(Blocks.MOSSY_COBBLESTONE, immune)
            helper.assertBlockPresent(Blocks.CHEST, BlockPos(7, 3, 6))
            helper.assertTrue(miner.mineCount == 0, "protected blocks must not produce cargo")
            miner.discard()
        }
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 2000)
    @JvmStatic
    fun spilledCargoReturnsAndUnloadsAllCargo(helper: GameTestHelper) {
        val (base, miner) = helper.miner()
        for (slot in miner.inventory.rules.indices) miner.inventory[slot] = ItemStack(Items.STONE, 64)
        miner.setPos(miner.x, miner.y, miner.z - 2)
        helper.pointNorth(miner)
        miner.inventoryDrops = 11
        var received = 0
        var returned = false
        helper.onEachTick {
            returned = returned || miner.aiState == MinerState.RETURNING || miner.aiState == MinerState.DOCKING
            for (slot in 1..72) received += base.inventory.automation.extractItem(slot, 64, false).count
        }
        helper.succeedWhen {
            helper.assertTrue(returned, "a full miner must enter the return path")
            helper.assertTrue(received == 227 * 64, "all cargo must unload through the base, got $received")
            helper.assertTrue(miner.aiState == MinerState.ATBASE, "the miner must finish docked")
            miner.discard()
        }
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 200)
    @JvmStatic
    fun fullDockResumesUnloadingOnceEmptied(helper: GameTestHelper) {
        val (base, miner) = helper.miner()
        for (slot in miner.inventory.rules.indices) miner.inventory[slot] = ItemStack(Items.STONE, 64)
        for (slot in 1..72) base.inventory[slot] = ItemStack(Items.COBBLESTONE, 64)
        helper.runAfterDelay(20) {
            helper.assertTrue(miner.inventory.rules.indices.all { miner.inventory[it].count == 64 }, "a full dock must not take cargo")
            base.inventory.automation.extractItem(1, 64, false)
        }
        helper.succeedWhen {
            helper.assertTrue(base.inventory[1].`is`(Items.STONE), "emptying a dock slot must resume unloading")
            miner.discard()
        }
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun fullHoldWaitsForElevenSpilledBlocksBeforeReturning(helper: GameTestHelper) {
        val (_, miner) = helper.miner()
        for (slot in miner.inventory.rules.indices) miner.inventory[slot] = ItemStack(Items.STONE, 64)
        helper.pointNorth(miner)
        miner.inventoryDrops = 10
        miner.serverTick(helper.player())
        helper.assertTrue(miner.aiState == MinerState.TRAVELLING, "a full hold alone must not recall the miner")
        miner.inventoryDrops = 11
        miner.serverTick(helper.player())
        helper.assertTrue(miner.aiState == MinerState.RETURNING, "the eleventh spilled block must recall the miner")
        miner.discard()
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun missingBaseWarnsButAllowsMiningToContinue(helper: GameTestHelper) {
        val (_, miner) = helper.miner()
        helper.pointNorth(miner)
        helper.destroyBlock(MAIN)
        miner.serverTick(helper.player())
        helper.assertTrue(miner.aiState == MinerState.TRAVELLING, "loss of the base must not interrupt a mining trip")
        helper.assertTrue(miner.givenFailMessage and (1 shl 3) != 0, "the owner must receive the missing-base warning")
        miner.discard()
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 100)
    @JvmStatic
    fun missingBaseStopsDockedMinerAndReleasesTickets(helper: GameTestHelper) {
        val (_, miner) = helper.miner()
        miner.aiState = MinerState.ATBASE
        MinerTickets.update(miner, true)
        helper.destroyBlock(MAIN)
        helper.succeedWhen {
            helper.assertTrue(miner.aiState == MinerState.STUCK, "the miner must stop if its base was removed")
            helper.assertTrue(miner.deltaMovement == Vec3.ZERO, "a stranded miner must not move")
            helper.assertTrue(MinerTickets.chunks(helper.level, miner.uuid).isEmpty(), "a stopped miner must release its tickets")
            miner.discard()
        }
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun minerBaseAndOwnershipSurviveSerialization(helper: GameTestHelper) {
        val (base, miner) = helper.miner()
        base.inventory[5] = ItemStack(Items.DIAMOND_ORE, 17)
        base.targetPoints += helper.absolutePos(BlockPos(5, 6, 5))
        miner.inventory[226] = ItemStack(Items.REDSTONE_ORE, 63)
        miner.minePoints += helper.absolutePos(BlockPos(8, 4, 5))
        miner.minePointCurrent = helper.absolutePos(BlockPos(8, 4, 7))
        miner.pathBlockedCount = 1
        miner.aiState = MinerState.MINING
        miner.serverIndex = 12
        miner.givenFailMessage = 64
        val baseTag = base.saveWithFullMetadata(helper.level.registryAccess())
        val loadedBase = MinerBase(base.blockPos, base.blockState)
        loadedBase.loadWithComponents(baseTag, helper.level.registryAccess())
        helper.assertTrue(loadedBase.linkedMinerId == miner.uuid && loadedBase.inventory[5].count == 17, "the base link and inventory must persist")
        helper.assertTrue(loadedBase.energy.stored == base.energy.stored && loadedBase.targetPoints == base.targetPoints,
            "base power and target queue must persist")
        val tag = CompoundTag()
        miner.save(tag)
        val loaded = AstroMiner(MinerFeature.MINER.get(), helper.level)
        loaded.load(tag)
        helper.assertTrue(loaded.inventory[226].count == 63 && loaded.energyLevel == miner.energyLevel, "the last cargo slot and power must persist")
        helper.assertTrue(loaded.ownerId == miner.ownerId && loaded.posBase == miner.posBase && loaded.aiState == MinerState.MINING,
            "ownership, base, and AI state must persist")
        helper.assertTrue(loaded.wayPoints == miner.wayPoints && loaded.minePoints == miner.minePoints && loaded.minePointCurrent == miner.minePointCurrent,
            "all waypoint queues must persist")
        helper.assertTrue(loaded.serverIndex == 12 && loaded.pathBlockedCount == 1 && loaded.givenFailMessage == 64 &&
            loaded.spawnedInCreative == miner.spawnedInCreative,
            "the remaining old saved fields must persist")
        val owners = MinerOwnerData()
        repeat(MinerOwners.LIMIT) { owners.miners[UUID.randomUUID()] = OwnedMiner(helper.level.dimension().location(), miner.chunkPosition().toLong(), false) }
        val restored = MinerOwnerData()
        restored.deserializeNBT(helper.level.registryAccess(), owners.serializeNBT(helper.level.registryAccess()))
        helper.assertTrue(restored.count == MinerOwners.LIMIT, "the six-miner player limit must survive serialization")
        miner.discard()
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 600)
    @JvmStatic
    fun activeTicketsPersistAndAreReleasedOnDocking(helper: GameTestHelper) {
        val (_, miner) = helper.miner()
        helper.pointNorth(miner)
        MinerTickets.update(miner, true)
        val tickets = MinerTickets.chunks(helper.level, miner.uuid)
        helper.assertTrue(tickets.size == 2 && miner.chunkPosition().toLong() in tickets, "an active miner must hold current and next chunks")
        val stored = helper.level.dataStorage.get(ForcedChunksSavedData.factory(), "chunks")
        val saved = requireNotNull(stored).save(CompoundTag(), helper.level.registryAccess())
        val restored = ForcedChunksSavedData.load(saved, helper.level.registryAccess())
        val roundTrip = restored.save(CompoundTag(), helper.level.registryAccess())
        val restoredTickets = buildSet {
            for (controller in roundTrip.getList("ModForced", 10)) {
                val entry = controller as? CompoundTag ?: continue
                if (entry.getString("Controller") != MinerTickets.controller.id().toString()) continue
                for (chunkEntry in entry.getList("ModForced", 10)) {
                    val chunk = chunkEntry as? CompoundTag ?: continue
                    if (chunk.getList("TickingEntities", 11).any { NbtUtils.loadUUID(it) == miner.uuid }) add(chunk.getLong("Chunk"))
                }
            }
        }
        helper.assertTrue(restoredTickets == tickets,
            "NeoForge must save the controller's tickets for world reload")
        miner.recall()
        helper.succeedWhen {
            helper.assertTrue(miner.aiState == MinerState.ATBASE, "the recalled miner must dock")
            helper.assertTrue(MinerTickets.chunks(helper.level, miner.uuid).isEmpty(), "docking must release all tickets")
            miner.discard()
        }
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun lavaAndPlantRulesMatchLegacy(helper: GameTestHelper) {
        val (_, miner) = helper.miner()
        val p = helper.absolutePos(BlockPos(8, 3, 6))
        miner.aiState = MinerState.MINING
        helper.assertTrue(MinerRules.obstruction(miner, p, Blocks.LAVA.defaultBlockState()), "lava sources must block outbound mining")
        miner.aiState = MinerState.RETURNING
        helper.assertFalse(MinerRules.obstruction(miner, p, Blocks.LAVA.defaultBlockState()), "returning miners may cross lava")
        helper.assertFalse(MinerRules.obstruction(miner, p, Blocks.WATER.defaultBlockState()), "water must remain passable")
        helper.assertTrue(MinerRules.obstruction(miner, p, Blocks.WHEAT.defaultBlockState()), "crops must be protected")
        helper.assertTrue(MinerRules.obstruction(miner, p, Blocks.CACTUS.defaultBlockState()), "planted cactus must be protected")
        helper.assertFalse(MinerRules.obstruction(miner, p, Blocks.DANDELION.defaultBlockState()), "wild flowers may be cleared")
        helper.assertTrue(MinerRules.drops(miner, p, Blocks.DANDELION.defaultBlockState()).isEmpty(), "flowers should be cleared without cargo")
        helper.assertTrue(MinerRules.drops(miner, p, Blocks.DIAMOND_ORE.defaultBlockState()).single().`is`(Items.DIAMOND_ORE),
            "ores must be collected as blocks")
        helper.assertTrue(MinerRules.drops(miner, p, Blocks.POWDER_SNOW.defaultBlockState()).isEmpty(), "powder snow must not yield a free bucket")
        val glass = block("tin_clear_vacuum_glass")
        val glassDrops = MinerRules.drops(miner, p, glass.defaultBlockState())
        helper.assertTrue(glassDrops.single().`is`(glass.asItem()), "vacuum glass loot must preserve its glass type and frame")
        miner.discard()
        helper.succeed()
    }

    private fun GameTestHelper.base(powered: Boolean = true): MinerBase {
        val single = block("miner_base") as MinerBaseSingleBlock
        cube(MAIN).forEach { setBlock(it, single) }
        single.defaultBlockState().tick(level, absolutePos(MAIN), level.random)
        return getBlockEntity<MinerBase>(MAIN).apply {
            repeat(15) { serverTick() }
            if (powered) energy.stored = energy.capacity
            targetsInitialized = true
            targetPoints.clear()
        }
    }

    private fun GameTestHelper.player() = FakePlayerFactory.get(level, GameProfile(UUID.randomUUID(), "[MinerTest]")).apply {
        val pos = absolutePos(BlockPos(12, 3, 12))
        setPos(pos.x + 0.5, pos.y.toDouble(), pos.z + 0.5)
    }

    private fun GameTestHelper.miner(): Pair<MinerBase, AstroMiner> {
        val base = base()
        val player = player()
        val miner = AstroMiner.docked(base, player)
        assertTrue(miner.clearDock(), "test dock must be clear")
        assertTrue(base.link(miner), "test miner must link")
        miner.energyLevel = AstroMiner.MAX_ENERGY
        onEachTick {
            if (!miner.isRemoved) {
                miner.tickCount++
                miner.serverTick(player)
            }
        }
        return base to miner
    }

    private fun GameTestHelper.pointNorth(miner: AstroMiner) {
        miner.aiState = MinerState.TRAVELLING
        miner.posTarget = absolutePos(BlockPos(8, 4, 3))
        miner.wayPoints.clear()
        miner.waypointBase?.let(miner.wayPoints::addLast)
    }
}
