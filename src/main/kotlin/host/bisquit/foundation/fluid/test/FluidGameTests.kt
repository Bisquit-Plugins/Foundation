package host.bisquit.foundation.fluid.test

import com.google.gson.JsonParser
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.fluid.CanisterItem
import host.bisquit.foundation.fluid.GasFluid
import host.bisquit.foundation.fluid.SpaceFluids
import host.bisquit.foundation.player.GearSlot
import host.bisquit.foundation.player.PlayerFeature
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.nbt.CompoundTag
import net.minecraft.world.InteractionHand
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.EntityType
import net.minecraft.world.item.BucketItem
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.GameType
import net.minecraft.world.level.block.BaseFireBlock
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate
import java.nio.file.Files
import java.nio.file.Path

@GameTestHolder(Foundation.ID)
@PrefixGameTestTemplate(false)
object FluidGameTests {
    @GameTest(template = "empty", timeoutTicks = 200)
    @JvmStatic
    fun finiteGasSpreadsUnderCeilingWithoutCreatingGas(helper: GameTestHelper) {
        val gas = SpaceFluids.NATURAL_GAS.source.get()
        val source = BlockPos(7, 4, 7)
        for (x in 0..15) for (z in 0..15) helper.setBlock(x, 5, z, Blocks.STONE)
        helper.setBlock(source, gas.getSource(false).createLegacyBlock())
        helper.succeedWhen {
            val cells = BlockPos.betweenClosed(BlockPos(0, 4, 0), BlockPos(15, 4, 15))
                .map { helper.level.getFluidState(helper.absolutePos(it)) }.filter { gas.isSame(it.type) }
            helper.assertTrue(cells.size > 1, "Gas must spread sideways beneath the ceiling")
            helper.assertTrue(cells.sumOf { it.amount } == 8, "Finite gas must conserve its eight quanta")
            helper.assertTrue(cells.none { it.isSource }, "Spreading finite gas must not leave permanent sources")
            helper.assertTrue(helper.level.getFluidState(helper.absolutePos(source.below())).isEmpty, "Gas must never flow down")
        }
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    @JvmStatic
    fun gasOverheadDoesNotPinJumpersToTheFloor(helper: GameTestHelper) {
        val gas = SpaceFluids.NATURAL_GAS.source.get().getSource(false).createLegacyBlock()
        for (x in 6..8) for (y in 0..4) for (z in 6..8) if (x != 7 || z != 7 || y == 0 || y == 4) helper.setBlock(x, y, z, Blocks.STONE)
        helper.setBlock(7, 2, 7, gas)
        helper.setBlock(7, 3, 7, gas)
        val player = helper.makeMockPlayer(GameType.CREATIVE)
        val floor = helper.absoluteVec(Vec3(7.5, 1.0, 7.5))
        player.setPos(floor)
        helper.onEachTick {
            player.setJumping(true)
            player.tick()
        }
        helper.succeedWhen { helper.assertTrue(player.y > floor.y + 0.5, "A grounded player with gas above their feet must still jump") }
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    @JvmStatic
    fun finiteGasRisesInTheOpen(helper: GameTestHelper) {
        val gas = SpaceFluids.NATURAL_GAS.source.get()
        val source = BlockPos(7, 3, 7)
        helper.setBlock(source, gas.getSource(false).createLegacyBlock())
        helper.succeedWhen {
            helper.assertTrue(helper.level.getFluidState(helper.absolutePos(source)).isEmpty, "Finite gas must vacate its original cell")
            helper.assertTrue((4..15).any { gas.isSame(helper.level.getFluidState(helper.absolutePos(BlockPos(7, it, 7))).type) },
                "Gas must rise above the source")
            helper.assertTrue(helper.level.getFluidState(helper.absolutePos(source.below())).isEmpty, "Gas must not descend")
        }
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun zeroQuantaGasesStayPut(helper: GameTestHelper) {
        for ((index, entry) in listOf(SpaceFluids.HELIUM_3, SpaceFluids.ETHANE).withIndex()) {
            val source = BlockPos(4 + index * 6, 4, 7)
            val absolute = helper.absolutePos(source)
            val gas = entry.source.get()
            helper.setBlock(source, gas.getSource(false).createLegacyBlock())
            repeat(8) { gas.tick(helper.level, absolute, helper.level.getFluidState(absolute)) }
            helper.assertTrue(helper.level.getFluidState(absolute).isSource, "Zero-quanta gas must retain its source")
            Direction.entries.forEach {
                helper.assertTrue(helper.level.getFluidState(absolute.relative(it)).isEmpty, "${entry.id} must not spread in any direction")
            }
        }
        helper.succeed()
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun classicGasFlowDecaysWhenUnfed(helper: GameTestHelper) {
        val entry = SpaceFluids.NATURAL_GAS
        val gas = entry.source.get() as GasFluid
        val source = BlockPos(7, 4, 7)
        val cells = BlockPos.betweenClosed(BlockPos(0, 4, 0), BlockPos(15, 4, 15)).map { helper.absolutePos(it) }
        for (x in 0..15) for (z in 0..15) helper.setBlock(x, 5, z, Blocks.STONE)
        helper.setBlock(source, entry.source.get().getSource(false).createLegacyBlock())
        repeat(8) { cells.forEach { pos -> val state = helper.level.getFluidState(pos); if (gas.isSame(state.type)) gas.tickClassic(helper.level, pos,
            state) } }
        helper.assertTrue(cells.count { gas.isSame(helper.level.getFluidState(it).type) } > 1, "Classic gas must spread beneath a ceiling")
        helper.assertTrue(!helper.level.getFluidState(helper.absolutePos(source.west(7))).isEmpty, "Eight quanta must reach seven cells sideways")
        helper.setBlock(source, Blocks.AIR)
        repeat(16) { cells.forEach { pos -> val state = helper.level.getFluidState(pos); if (gas.isSame(state.type)) gas.tickClassic(helper.level, pos,
            state) } }
        helper.assertTrue(cells.none { gas.isSame(helper.level.getFluidState(it).type) }, "Every unfed classic gas cell must decay")
        helper.succeed()
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun everyManifestFluidIsRegistered(helper: GameTestHelper) {
        val root = generateSequence(Path.of("").toAbsolutePath()) { it.parent }
            .first { Files.isRegularFile(it.resolve("tools/manifest/fluids.json")) }
        val manifest = JsonParser.parseString(Files.readString(root.resolve("tools/manifest/fluids.json"))).asJsonObject.getAsJsonArray("fluids")
        helper.assertTrue(manifest.size() == SpaceFluids.all.size, "Fluid catalog and manifest must agree")
        manifest.forEach { element ->
            val entry = element.asJsonObject
            val id = entry.get("id").asString
            helper.assertTrue(BuiltInRegistries.FLUID.containsKey(Foundation.id(id)), "Missing source $id")
            helper.assertTrue(BuiltInRegistries.FLUID.containsKey(Foundation.id("flowing_$id")), "Missing flowing $id")
            val source = BuiltInRegistries.FLUID.get(Foundation.id(id))
            val catalog = SpaceFluids.all.first { it.id == id }
            helper.assertTrue(catalog.type.get().gaseous == entry.get("gaseous").asBoolean, "Wrong gaseous flag for $id")
            helper.assertTrue((catalog.block != null) == entry.get("block").asBoolean, "Wrong block availability for $id")
            helper.assertTrue(source.fluidType === catalog.type.get(), "Wrong fluid type for $id")
        }
        helper.succeed()
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun fuelBucketPlacesAndPicksUpSource(helper: GameTestHelper) {
        val pos = helper.absolutePos(BlockPos.ZERO)
        helper.level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState())
        val bucket = BuiltInRegistries.ITEM.get(Foundation.id("fuel_bucket"))
        helper.assertTrue(bucket is BucketItem, "Fuel bucket must be a BucketItem")
        require(bucket is BucketItem)
        helper.assertTrue(bucket.emptyContents(null, helper.level, pos, null, ItemStack(bucket)), "Bucket should place fuel")
        val state = helper.level.getBlockState(pos)
        helper.assertTrue(state.fluidState.isSource && state.fluidState.type === SpaceFluids.FUEL.source.get(), "Bucket must place a fuel source")
        val block = requireNotNull(SpaceFluids.FUEL.block).get()
        val pickedUp = block.pickupBlock(null, helper.level, pos, state)
        helper.assertTrue(pickedUp.item === bucket && helper.level.getFluidState(pos).isEmpty, "Pickup must return fuel bucket and remove source")
        helper.succeed()
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun canistersFillDrainAndBecomeEmptyOilCanisters(helper: GameTestHelper) {
        SpaceFluids.all.filter { it.canisterId != null }.forEach { entry ->
            val handler = requireNotNull(CanisterItem.emptyCanister().getCapability(Capabilities.FluidHandler.ITEM))
            val fluid = FluidStack(entry.source.get(), 1400)
            helper.assertTrue(handler.fill(fluid, FluidAction.SIMULATE) == 1000, "${entry.id}: simulated fill amount")
            helper.assertTrue(handler.getFluidInTank(0).isEmpty, "Simulation must not fill canister")
            helper.assertTrue(handler.fill(fluid, FluidAction.EXECUTE) == 1000, "Canister capacity must be 1000 mB")
            helper.assertTrue(handler.container.item === BuiltInRegistries.ITEM.get(Foundation.id(requireNotNull(entry.canisterId))),
                "Empty canister must change to ${entry.canisterId}")
            helper.assertTrue(handler.fill(fluid, FluidAction.EXECUTE) == 0, "Full canister must reject overflow")
            helper.assertTrue(handler.drain(375, FluidAction.SIMULATE).amount == 375 && handler.getFluidInTank(0).amount == 1000,
                "Drain simulation must preserve contents")
            helper.assertTrue(handler.drain(375, FluidAction.EXECUTE).amount == 375 && handler.getFluidInTank(0).amount == 625,
                "Partial drain must retain 625 mB")
            val saved = handler.container.save(helper.level.registryAccess())
            require(saved is CompoundTag)
            val restored = ItemStack.parseOptional(helper.level.registryAccess(), saved)
            val resumed = requireNotNull(restored.getCapability(Capabilities.FluidHandler.ITEM))
            helper.assertTrue(resumed.getFluidInTank(0).amount == 625, "Partial fluid contents must survive serialization")
            val other = if (entry === SpaceFluids.FUEL) SpaceFluids.OIL else SpaceFluids.FUEL
            helper.assertTrue(resumed.fill(FluidStack(other.source.get(), 100), FluidAction.EXECUTE) == 0, "Canister must reject mixed fluids")
            val drained = resumed.drain(2000, FluidAction.EXECUTE)
            helper.assertTrue(drained.amount == 625 && drained.fluid === entry.source.get(), "Final drain must return remaining fluid")
            helper.assertTrue(resumed.container.item === BuiltInRegistries.ITEM.get(Foundation.id("oil_canister")),
                "Emptied canister must become an oil_canister")
            val empty = requireNotNull(resumed.container.getCapability(Capabilities.FluidHandler.ITEM))
            helper.assertTrue(empty.getFluidInTank(0).isEmpty && CanisterItem.fillFraction(resumed.container) == 0f, "Empty canister must contain no fluid")
            helper.assertTrue(empty.fill(FluidStack(SpaceFluids.FUEL.source.get(), 1), FluidAction.EXECUTE) == 1, "Empty canister must accept another fluid")
        }
        helper.succeed()
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun legacyOilAndFuelFillCurrentCanisters(helper: GameTestHelper) {
        listOf(SpaceFluids.OIL_GC to SpaceFluids.OIL, SpaceFluids.FUEL_GC to SpaceFluids.FUEL).forEach { (legacy, current) ->
            val handler = requireNotNull(CanisterItem.emptyCanister().getCapability(Capabilities.FluidHandler.ITEM))
            helper.assertTrue(handler.fill(FluidStack(legacy.source.get(), 1000), FluidAction.EXECUTE) == 1000, "Legacy fluid must fill canister")
            helper.assertTrue(handler.drain(1000, FluidAction.EXECUTE).fluid === current.source.get(), "Legacy fluid must normalize to current fluid")
        }
        helper.succeed()
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun bucketsExposeFluidHandlers(helper: GameTestHelper) {
        SpaceFluids.all.filter { it.bucketId != null && it !== SpaceFluids.BACTERIAL_SLUDGE }.forEach { entry ->
            val stack = ItemStack(BuiltInRegistries.ITEM.get(Foundation.id(requireNotNull(entry.bucketId))))
            val handler = requireNotNull(stack.getCapability(Capabilities.FluidHandler.ITEM))
            helper.assertTrue(handler.drain(999, FluidAction.EXECUTE).isEmpty, "Buckets must drain one full bucket at a time")
            val drained = handler.drain(1000, FluidAction.EXECUTE)
            helper.assertTrue(drained.amount == 1000 && drained.fluid === entry.source.get(), "Bucket must expose ${entry.id}")
            helper.assertTrue(handler.container.item === Items.BUCKET, "Drained bucket must return an empty bucket")
        }
        helper.succeed()
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun acidAndCryogenicFluidDamageEntities(helper: GameTestHelper) {
        val pos = helper.absolutePos(BlockPos.ZERO)
        val victim = helper.spawn(EntityType.COW, BlockPos.ZERO)
        victim.tickCount = 1
        val acid = requireNotNull(SpaceFluids.SULPHURIC_ACID.block).get().defaultBlockState()
        val before = victim.health
        acid.entityInside(helper.level, pos, victim)
        helper.assertTrue(victim.health == before - 3f, "Acid must deal 3 damage")
        victim.invulnerableTime = 0
        victim.tickCount = 2
        acid.entityInside(helper.level, pos, victim)
        helper.assertTrue(victim.health == before - 3f, "Acid must damage only once per second")
        val cryogenic = requireNotNull(SpaceFluids.LIQUID_ETHANE_METHANE.block).get().defaultBlockState()
        cryogenic.entityInside(helper.level, pos, victim)
        helper.assertTrue(victim.health == before - 3.5f, "Liquid ethane-methane must deal half a point of damage")
        helper.succeed()
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun naturalGasPoisonsSurvivalPlayers(helper: GameTestHelper) {
        val gas = requireNotNull(SpaceFluids.NATURAL_GAS.block).get().defaultBlockState()
        val pos = helper.absolutePos(BlockPos.ZERO)
        val survival = helper.makeMockPlayer(GameType.SURVIVAL)
        gas.entityInside(helper.level, pos, survival)
        helper.assertTrue(survival.hasEffect(MobEffects.BLINDNESS) && survival.hasEffect(MobEffects.POISON), "Natural gas must blind and poison")
        val creative = helper.makeMockPlayer(GameType.CREATIVE)
        gas.entityInside(helper.level, pos, creative)
        helper.assertTrue(!creative.hasEffect(MobEffects.BLINDNESS) && !creative.hasEffect(MobEffects.POISON), "Creative players must be immune to natural gas")
        helper.succeed()
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun naturalGasAcceptsCompleteGearWithEmptyTanks(helper: GameTestHelper) {
        val gas = requireNotNull(SpaceFluids.NATURAL_GAS.block).get().defaultBlockState()
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        val gear = player.getData(PlayerFeature.gear)
        gear[GearSlot.MASK] = ItemStack(BuiltInRegistries.ITEM.get(Foundation.id("oxygen_mask")))
        gear[GearSlot.GEAR] = ItemStack(BuiltInRegistries.ITEM.get(Foundation.id("oxygen_gear")))
        val tank = ItemStack(BuiltInRegistries.ITEM.get(Foundation.id("light_oxygen_tank")))
        tank.damageValue = tank.maxDamage
        gear[GearSlot.LEFT_TANK] = tank
        gas.entityInside(helper.level, helper.absolutePos(BlockPos.ZERO), player)
        helper.assertTrue(player.hasEffect(MobEffects.BLINDNESS) && !player.hasEffect(MobEffects.POISON),
            "Complete oxygen gear protects against gas poison even with an empty tank")
        helper.succeed()
    }

    @GameTest(template = "empty", skyAccess = true)
    @JvmStatic
    fun liquidNitrogenFreezesWaterAndLava(helper: GameTestHelper) {
        val pos = helper.absolutePos(BlockPos.ZERO)
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        player.setPos(pos.x + 0.5, pos.y + 2.0, pos.z + 0.5)
        player.xRot = 90f
        player.yRot = 0f
        var stack = ItemStack(BuiltInRegistries.ITEM.get(Foundation.id("liquid_nitrogen_canister")))
        listOf(Blocks.WATER to Blocks.ICE, Blocks.LAVA to Blocks.OBSIDIAN).forEach { (fluid, frozen) ->
            helper.level.setBlockAndUpdate(pos, fluid.defaultBlockState())
            player.setItemInHand(InteractionHand.MAIN_HAND, stack)
            stack = stack.use(helper.level, player, InteractionHand.MAIN_HAND).`object`
            helper.assertTrue(helper.level.getBlockState(pos).`is`(frozen), "Nitrogen must freeze $fluid")
        }
        val handler = requireNotNull(stack.getCapability(Capabilities.FluidHandler.ITEM))
        helper.assertTrue(handler.getFluidInTank(0).amount == 750, "Each freeze must consume 125 mB")
        helper.succeed()
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun fuelBlastBreaksBlocksThroughTheFuelAroundIt(helper: GameTestHelper) {
        for (x in 5..9) for (y in 7..9) for (z in 6..8) helper.setBlock(x, y, z, Blocks.OBSIDIAN)
        val fuel = requireNotNull(SpaceFluids.FUEL.block).get().defaultBlockState()
        for (x in 6..8) helper.setBlock(x, 8, 7, fuel)
        helper.setBlock(9, 8, 7, Blocks.STONE)
        val ignited = helper.absolutePos(BlockPos(7, 8, 7))
        helper.level.getBlockState(ignited).onCaughtFire(helper.level, ignited, null, null)
        helper.assertBlockNotPresent(Blocks.STONE, BlockPos(9, 8, 7))
        helper.succeed()
    }

    @GameTest(template = "empty", timeoutTicks = 900)
    @JvmStatic
    fun oilFireSpreadsOverThePoolAndBurnsItAway(helper: GameTestHelper) {
        val oil = requireNotNull(SpaceFluids.OIL.block).get()
        for (x in 5..9) for (z in 5..9) {
            helper.setBlock(x, 1, z, Blocks.STONE)
            helper.setBlock(x, 2, z, if (x in 6..8 && z in 6..8) oil.defaultBlockState() else Blocks.STONE.defaultBlockState())
        }
        val pool = BlockPos.betweenClosed(BlockPos(6, 2, 6), BlockPos(8, 2, 8)).map { it.immutable() }
        helper.setBlock(6, 3, 6, Blocks.FIRE)
        helper.startSequence().thenWaitUntil {
            pool.forEach {
                helper.assertBlockPresent(oil, it)
                helper.assertTrue(helper.getBlockState(it.above()).block is BaseFireBlock, "Fire must spread over the whole pool before it burns away")
            }
        }.thenWaitUntil {
            pool.forEach { helper.assertBlockNotPresent(oil, it) }
        }.thenSucceed()
    }

    @GameTest(template = "empty", timeoutTicks = 1200)
    @JvmStatic
    fun burningOilStreamBurnsUpItsCoveredSourceButNotTheOilBelow(helper: GameTestHelper) {
        val oil = requireNotNull(SpaceFluids.OIL.block).get()
        for (x in 3..13) for (z in 6..8) {
            helper.setBlock(x, 1, z, Blocks.STONE)
            if (z != 7) helper.setBlock(x, 2, z, Blocks.STONE)
        }
        val source = BlockPos(4, 2, 7)
        val below = source.below()
        helper.setBlock(3, 2, 7, Blocks.STONE)
        helper.setBlock(source.above(), Blocks.STONE)
        helper.setBlock(below.below(), Blocks.STONE)
        helper.setBlock(below, oil)
        helper.setBlock(source, oil)
        val stream = BlockPos(7, 2, 7)
        helper.startSequence().thenWaitUntil {
            helper.assertBlockPresent(oil, stream)
        }.thenExecute {
            helper.setBlock(stream.above(), Blocks.FIRE)
        }.thenWaitUntil {
            helper.assertBlockNotPresent(oil, source)
            helper.assertBlockNotPresent(oil, stream)
            helper.assertBlockPresent(oil, below)
        }.thenSucceed()
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    @JvmStatic
    fun oilStreamFlowsOnThroughFireAndItsOwnFlames(helper: GameTestHelper) {
        val oil = requireNotNull(SpaceFluids.OIL.block).get()
        for (x in 3..13) for (z in 6..8) {
            helper.setBlock(x, 1, z, Blocks.STONE)
            if (z != 7) helper.setBlock(x, 2, z, Blocks.STONE)
        }
        helper.setBlock(3, 2, 7, Blocks.STONE)
        helper.setBlock(4, 3, 7, Blocks.STONE)
        helper.setBlock(6, 2, 7, Blocks.FIRE)
        helper.setBlock(4, 2, 7, oil)
        helper.succeedWhen { helper.assertBlockPresent(oil, BlockPos(10, 2, 7)) }
    }
}
