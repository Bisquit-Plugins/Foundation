package host.bisquit.foundation.fixture.test

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.core.block.FacingBlock
import host.bisquit.foundation.core.test.GameTest
import host.bisquit.foundation.energy.wire.WireGrid
import host.bisquit.foundation.fixture.*
import host.bisquit.foundation.fluid.SpaceFluids
import host.bisquit.foundation.fluid.pipe.FluidPipeBlockEntity
import host.bisquit.foundation.fluid.tank.FluidTankBlockEntity
import host.bisquit.foundation.machine.compressor.ElectricCompressorBlockEntity
import host.bisquit.foundation.machine.furnace.ElectricFurnaceBlockEntity
import host.bisquit.foundation.machine.generator.CoalGeneratorBlockEntity
import host.bisquit.foundation.machine.simulate
import host.bisquit.foundation.machine.transact
import host.bisquit.foundation.mob.EvolvedCreeper
import host.bisquit.foundation.mob.test.loadTag
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.world.InteractionHand
import net.minecraft.world.entity.EntityTypes
import net.minecraft.world.entity.InsideBlockEffectApplier
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.Explosion
import net.minecraft.world.level.GameType
import net.minecraft.world.level.LightLayer
import net.minecraft.world.level.ServerExplosion
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.material.Fluids
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.Vec3
import net.minecraft.world.phys.shapes.CollisionContext
import net.neoforged.neoforge.transfer.fluid.FluidResource
import net.neoforged.neoforge.transfer.item.ItemResource

object FixtureGameTests {
    @GameTest
    @JvmStatic
    fun unframedGlassCornersKeepTheirNarrowCollision(helper: GameTestHelper) {
        val pos = BlockPos(5, 4, 5)
        val glass = block("vacuum_glass") as VacuumGlassBlock
        for (at in listOf(pos, pos.below(), pos.west(), pos.north())) helper.setBlock(at, glass)
        val shape = helper.getBlockState(pos).getCollisionShape(helper.level, helper.absolutePos(pos)).bounds()
        helper.assertTrue(shape.maxX - shape.minX < 0.011 && shape.maxZ - shape.minZ < 0.011,
            "A corner without both vertical plates must retain the legacy narrow diagonal collision")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun glassSharesFramesAndLeavesALonePaneFramed(helper: GameTestHelper) {
        val a = BlockPos(3, 2, 3)
        val b = a.east()
        val lone = BlockPos(8, 2, 3)
        val glass = block("vacuum_glass") as VacuumGlassBlock
        helper.setBlock(a, glass)
        helper.setBlock(b, glass)
        helper.setBlock(lone, glass)
        helper.assertTrue(glass.connections(helper.level, helper.absolutePos(a)) == setOf(Direction.EAST),
            "The first pane must connect only toward its neighbor")
        helper.assertTrue(glass.connections(helper.level, helper.absolutePos(b)) == setOf(Direction.WEST), "The second pane must connect back")
        helper.assertTrue(glass.connections(helper.level, helper.absolutePos(lone)).isEmpty(), "An isolated pane has no glass connections")
        helper.assertTrue(helper.getBlockState(a).getValue(VacuumGlassBlock.MODEL) == GlassModel.STANDARDS3, "Adjacent panes must omit the shared end frame")
        helper.assertTrue(helper.getBlockState(lone).getValue(VacuumGlassBlock.MODEL) == GlassModel.STANDARDS4,
            "An isolated pane must retain all four frame sides")
        helper.succeed()
    }

    @GameTest(timeoutTicks = 160)
    @JvmStatic
    fun enclosedAndWalkwayWiresCarryGeneratorPower(helper: GameTestHelper) {
        val sinks = listOf("sealable_aluminum_wire", "sealable_heavy_aluminum_wire", "heavy_aluminum_wire_walkway").mapIndexed { index, id ->
            val start = BlockPos(2, 2, 2 + index * 3)
            helper.setBlock(start, block("coal_generator").defaultBlockState().setValue(FacingBlock.FACING, Direction.NORTH))
            val generator = helper.getBlockEntity(start, CoalGeneratorBlockEntity::class.java)
            generator.heat = CoalGeneratorBlockEntity.MAX_HEAT
            generator.inventory[0] = ItemStack(Items.COAL, 4)
            helper.setBlock(start.east(), block(id))
            helper.setBlock(start.east(2), block("aluminum_wire"))
            helper.setBlock(start.east(3), block("electric_furnace").defaultBlockState().setValue(FacingBlock.FACING, Direction.SOUTH))
            val grid = WireGrid.of(helper.level)
            helper.assertTrue(grid.networkAt(helper.absolutePos(start.east())) === grid.networkAt(helper.absolutePos(start.east(2))),
                "$id must belong to the ordinary wire network")
            helper.getBlockEntity(start.east(3), ElectricFurnaceBlockEntity::class.java)
        }
        helper.succeedWhen { helper.assertTrue(sinks.all { it.energy.stored > 0 }, "Each fixture wire must power its consumer") }
    }

    @GameTest
    @JvmStatic
    fun walkwayPipeJoinsThePipeNetworkBetweenTanks(helper: GameTestHelper) {
        val start = BlockPos(3, 3, 3)
        helper.setBlock(start, block("fluid_tank"))
        helper.setBlock(start.east(), block("pull_fluid_pipe"))
        helper.setBlock(start.east(2), block("fluid_pipe_walkway"))
        helper.setBlock(start.east(3), block("fluid_tank"))
        val source = helper.getBlockEntity(start, FluidTankBlockEntity::class.java)
        val target = helper.getBlockEntity(start.east(3), FluidTankBlockEntity::class.java)
        transact { source.insert(FluidResource.of(Fluids.WATER), 1000, it) }
        val pipe = helper.getBlockEntity(start.east(2), FluidPipeBlockEntity::class.java)
        helper.assertTrue(pipe.network.pipes.size == 2, "Walkway and ordinary pipe must share a network")
        helper.succeedWhen { helper.assertTrue(target.contents.amount > 0 && source.contents.amount < 1000,
            "Water must pass from the source tank through the walkway to the destination") }
    }

    @GameTest
    @JvmStatic
    fun meteorFallsRetainsItsHeatAndBurnsOnContact(helper: GameTestHelper) {
        val bottom = BlockPos(4, 2, 4)
        helper.setBlock(bottom.below(), Blocks.STONE)
        val meteor = block("fallen_meteor") as FallenMeteorBlock
        val top = bottom.above(5)
        helper.setBlock(top, meteor)
        helper.getBlockEntity(top, MeteorBlockEntity::class.java).setHeat(4000)
        helper.succeedWhen {
            helper.assertTrue(helper.getBlockState(bottom).`is`(meteor) && helper.getBlockState(top).isAir, "An unsupported meteor must fall to the floor")
            val landed = helper.getBlockEntity(bottom, MeteorBlockEntity::class.java)
            helper.assertTrue(landed.heat > 0 && landed.heat <= 4000, "Falling must preserve the cooling meteor's heat")
            val cow = helper.spawn(EntityTypes.COW, bottom)
            helper.getBlockState(bottom).entityInside(helper.level, helper.absolutePos(bottom), cow, InsideBlockEffectApplier.NOOP, true)
            helper.assertTrue(cow.isOnFire, "Touching a hot meteor must burn a living entity")
        }
    }

    @GameTest
    @JvmStatic
    fun panelsCopyBlocksSaveTheirLookAndSwitchOffUnderRedstone(helper: GameTestHelper) {
        val pos = BlockPos(4, 3, 4)
        val block = block("square_lighting_panel") as LightingPanelBlock
        helper.setBlock(pos, block)
        val entity = helper.getBlockEntity(pos, LightingPanelEntity::class.java)
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        player.setData(FixtureFeature.panelBases, mapOf("square_lighting_panel" to Blocks.OAK_PLANKS.defaultBlockState()))
        block.setPlacedBy(helper.level, helper.absolutePos(pos), helper.getBlockState(pos), player, ItemStack(block))
        val absolute = helper.absolutePos(pos)
        helper.assertTrue(entity.base.`is`(Blocks.OAK_PLANKS), "Placement must use the player's remembered panel base")
        helper.getBlockState(pos).useItemOn(ItemStack(Items.STONE), helper.level, player, InteractionHand.MAIN_HAND, BlockHitResult(Vec3.atCenterOf(absolute),
            Direction.UP, absolute, false))
        helper.assertTrue(entity.base.`is`(Blocks.OAK_PLANKS), "Using a block on an existing panel must not repaint its base")
        val saved = entity.saveWithoutMetadata(helper.level.registryAccess())
        val restored = LightingPanelEntity(absolute, helper.getBlockState(pos))
        restored.loadTag(saved, helper.level.registryAccess())
        helper.assertTrue(restored.base == entity.base, "A copied base must survive saving")
        helper.assertTrue(helper.getBlockState(pos).getLightEmission(helper.level, absolute) == 11, "Square panels must emit the original light level")
        helper.setBlock(pos.east(), Blocks.REDSTONE_BLOCK)
        helper.assertTrue(helper.getBlockState(pos).getLightEmission(helper.level, absolute) == 0, "Redstone must turn panel lighting off")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun advancedCompressorRejectsAMismatchedOutputAndRespectsItemSides(helper: GameTestHelper) {
        val pos = BlockPos(4, 3, 4)
        helper.setBlock(pos, block("advanced_compressor"))
        val machine = helper.getBlockEntity(pos, AdvancedCompressor::class.java)
        machine.energy.stored = machine.energy.capacity
        machine.inventory[1] = ItemStack(Items.DIAMOND)
        machine.inventory[3] = ItemStack(Items.IRON_INGOT, 4)
        machine.inventory[7] = ItemStack(Items.IRON_INGOT, 4)
        machine.serverTick()
        helper.assertTrue(machine.progress == 0 && machine.inventory[3].count == 4, "A wrong item in either output must stop the entire compressor")
        val down = requireNotNull(machine.itemsFor(Direction.DOWN))
        val up = requireNotNull(machine.itemsFor(Direction.UP))
        helper.assertTrue(simulate { down.insert(0, ItemResource.of(Items.IRON_INGOT), 1, it) } == 0, "The bottom must not accept inputs")
        helper.assertTrue(transact { up.extract(1, up.getResource(1), 1, it) } == 0, "Input sides must not extract the crafting grid")
        helper.assertTrue(transact { down.extract(0, ItemResource.of(Items.DIAMOND), 1, it) } == 1, "The bottom must expose output extraction")
        machine.inventory[3] = ItemStack(Items.COPPER_INGOT, 4)
        machine.inventory[7] = ItemStack.EMPTY
        val copper = ItemResource.of(Items.COPPER_INGOT)
        helper.assertFalse(up.isValid(1, copper), "Repeated shapeless ingredients must spread into empty slots first")
        helper.assertTrue(up.isValid(2, copper), "The second copper ingredient must fit an empty cell")
        machine.inventory[3] = ItemStack.EMPTY
        val bronze = ItemResource.of(BuiltInRegistries.ITEM.getValue(Foundation.id("compressed_bronze")))
        helper.assertFalse(up.isValid(1, bronze), "Shaped ingredients must not enter the wrong cell")
        helper.assertTrue(up.isValid(3, bronze), "The bronze column of heavy plating must accept compressed bronze")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun advancedCompressorCompletesBeforeTheElectricTier(helper: GameTestHelper) {
        val a = BlockPos(4, 3, 4)
        val b = BlockPos(8, 3, 4)
        helper.setBlock(a, block("advanced_compressor"))
        helper.setBlock(b, block("electric_compressor"))
        val advanced = helper.getBlockEntity(a, AdvancedCompressor::class.java)
        val electric = helper.getBlockEntity(b, ElectricCompressorBlockEntity::class.java)
        for (machine in listOf(advanced, electric)) {
            val energy = requireNotNull(machine.energy)
            energy.stored = energy.capacity
            val inventory = requireNotNull(machine.inventory)
            inventory[3] = ItemStack(Items.IRON_INGOT, 4)
            inventory[7] = ItemStack(Items.IRON_INGOT, 4)
        }
        helper.succeedWhen {
            helper.assertTrue(!advanced.inventory[1].isEmpty, "The advanced compressor must craft compressed iron")
            helper.assertTrue(electric.inventory[1].isEmpty && advanced.processTime < electric.processTime,
                "The advanced machine must finish first with equal power and inputs")
        }
    }

    @GameTest
    @JvmStatic
    fun torchExtinguishesAndRelightsWithBreathability(helper: GameTestHelper) {
        val pos = BlockPos(4, 2, 4)
        helper.setBlock(pos.below(), Blocks.STONE)
        helper.setBlock(pos, Blocks.TORCH)
        val absolute = helper.absolutePos(pos)
        FixtureTorches.update(helper.level, absolute) { _, _ -> false }
        helper.assertTrue(helper.getBlockState(pos).`is`(block("unlit_torch")), "A torch without breathable air must go out")
        FixtureTorches.update(helper.level, absolute) { _, _ -> true }
        helper.assertTrue(helper.getBlockState(pos).`is`(Blocks.TORCH), "Breathable air must relight the torch")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun europaGeyserLiftsAMob(helper: GameTestHelper) {
        val pos = BlockPos(4, 3, 4)
        helper.setBlock(pos.below(), Blocks.WATER)
        val geyser = block("europa_geyser") as GeyserBlock
        helper.setBlock(pos, geyser)
        val cow = helper.spawn(EntityTypes.COW, pos.above())
        helper.assertTrue(geyser.active(helper.level, helper.absolutePos(pos)), "Water below and air above must enable the eruption")
        var height = 0.0
        helper.startSequence().thenExecute {
            cow.snapTo(Vec3.atBottomCenterOf(helper.absolutePos(pos.above())))
            cow.deltaMovement = Vec3.ZERO
            height = cow.y
            geyser.stepOn(helper.level, helper.absolutePos(pos), helper.getBlockState(pos), cow)
            helper.assertTrue(cow.deltaMovement.y >= 0.5, "The geyser must apply its original lift")
        }.thenWaitUntil { helper.assertTrue(cow.y > height, "The eruption must lift the cow off the geyser") }.thenSucceed()
    }

    @GameTest
    @JvmStatic
    fun eggIgnoresHitsAndHatchesOnlyInAnExplosion(helper: GameTestHelper) {
        val pos = BlockPos(5, 2, 5)
        helper.setBlock(pos.below(), Blocks.STONE)
        val egg = block("mars_creeper_egg") as CreeperEggBlock
        helper.setBlock(pos, egg)
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        val absolute = helper.absolutePos(pos)
        val state = helper.getBlockState(pos)
        state.attack(helper.level, absolute, player)
        state.useWithoutItem(helper.level, player, BlockHitResult(Vec3.atCenterOf(absolute), Direction.UP, absolute, false))
        helper.assertTrue(helper.getBlockState(pos) == state, "Hits and use must leave the egg in place")
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack(Items.IRON_PICKAXE))
        helper.assertTrue(!egg.canHarvestBlock(state, helper.level, absolute, player), "A normal pickaxe cannot harvest the egg")
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack(BuiltInRegistries.ITEM.getValue(Foundation.id("sticky_desh_pickaxe"))))
        helper.assertTrue(egg.canHarvestBlock(state, helper.level, absolute, player) && state.getDestroyProgress(player, helper.level, absolute) == 0.2f,
            "The sticky desh pickaxe must harvest at the old speed")
        val explosion = ServerExplosion(helper.level, null, null, null, Vec3(absolute.x + 0.5, absolute.y.toDouble(), absolute.z + 0.5), 1f, false,
            Explosion.BlockInteraction.DESTROY)
        egg.onBlockExploded(state, helper.level, absolute, explosion)
        val hatchlings = helper.level.getEntitiesOfClass(EvolvedCreeper::class.java, AABB(absolute).inflate(1.0).expandTowards(0.0, 4.0, 0.0))
        helper.assertTrue(helper.getBlockState(pos).isAir && hatchlings.any { it.isBaby }, "Explosion must replace the egg with a baby evolved creeper")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun gratingRetainsWaterAndLavaAndSupportsDroppedItems(helper: GameTestHelper) {
        val grating = block("grating") as GratingBlock
        val water = BlockPos(3, 4, 3)
        val lava = BlockPos(10, 4, 10)
        helper.setBlock(water, grating)
        helper.setBlock(lava, grating)
        for ((pos, fluid) in listOf(water to Fluids.WATER, lava to Fluids.LAVA)) {
            val absolute = helper.absolutePos(pos)
            helper.assertTrue(grating.placeLiquid(helper.level, absolute, helper.getBlockState(pos), fluid.getSource(false)), "Grating must accept $fluid")
            helper.assertTrue(helper.getBlockState(pos).`is`(grating) && helper.getBlockState(pos).fluidState.type.isSame(fluid),
                "The mesh and contained fluid must coexist")
        }
        val item = helper.spawnItem(Items.IRON_INGOT, Vec3.atCenterOf(water.above()))
        helper.assertTrue(!helper.getBlockState(water).getCollisionShape(helper.level, helper.absolutePos(water), CollisionContext.of(item)).isEmpty,
            "Dropped items must collide with the grating's top surface")
        helper.succeedWhen {
            helper.assertTrue(helper.level.getFluidState(helper.absolutePos(water.below())).type.isSame(Fluids.WATER), "Water must flow down through the mesh")
            helper.assertTrue(helper.level.getFluidState(helper.absolutePos(lava.below())).type.isSame(Fluids.LAVA), "Lava must flow down through the mesh")
        }
    }

    @GameTest(timeoutTicks = 300)
    @JvmStatic
    fun settledGratingStopsTickingUntilANeighborChanges(helper: GameTestHelper) {
        val pos = BlockPos(7, 3, 7)
        val absolute = helper.absolutePos(pos)
        val grating = block("grating") as GratingBlock
        helper.setBlock(pos, grating)
        grating.placeLiquid(helper.level, absolute, helper.getBlockState(pos), Fluids.WATER.getSource(false))
        fun ticking() = helper.level.blockTicks.hasScheduledTick(absolute, grating)
        helper.startSequence().thenWaitUntil { helper.assertFalse(ticking(), "A settled water grating must stop scheduling ticks") }
            .thenExecute {
                helper.setBlock(pos.above(), Blocks.STONE)
                helper.assertTrue(ticking(), "A neighbor change must wake the grating")
                helper.assertTrue(helper.getBlockState(pos).fluidState.isSource, "The grating must keep its water")
            }.thenSucceed()
    }

    @GameTest(timeoutTicks = 300)
    @JvmStatic
    fun oilFlowsIntoAndThroughGrating(helper: GameTestHelper) {
        val pos = BlockPos(7, 5, 7)
        val grating = block("grating") as GratingBlock
        val oil = SpaceFluids.OIL.source.get()
        helper.setBlock(pos, grating)
        helper.setBlock(pos.above(), oil.getSource(false).createLegacyBlock())
        helper.startSequence().thenWaitUntil {
            val held = helper.getBlockState(pos)
            helper.assertTrue(held.`is`(grating) && oil.isSame(held.fluidState.type), "Incoming oil must become a contained fluid without removing the mesh")
            helper.assertTrue(!held.fluidState.isSource, "Flowing oil must retain its flowing level inside the mesh")
            helper.assertTrue(oil.isSame(helper.level.getFluidState(helper.absolutePos(pos.below())).type), "Oil must flow on below the grating")
        }.thenExecute { helper.setBlock(pos.above(), Blocks.AIR) }.thenWaitUntil {
            val held = helper.getBlockState(pos)
            helper.assertTrue(held.`is`(grating) && held.fluidState.isEmpty, "Unfed oil must drain away while leaving the mesh")
        }.thenSucceed()
    }

    @GameTest
    @JvmStatic
    fun gratingSupportsWorldLiquidsAndHonorsTheConfig(helper: GameTestHelper) {
        val pos = BlockPos(7, 5, 7)
        val absolute = helper.absolutePos(pos)
        val grating = block("grating") as GratingBlock
        for (entry in SpaceFluids.all.filter { !it.gaseous && it.block != null }) {
            helper.setBlock(pos, grating)
            val fluid = entry.source.get().getSource(false)
            helper.assertTrue(grating.placeLiquid(helper.level, absolute, helper.getBlockState(pos), fluid), "Grating must accept ${entry.id}")
            helper.assertTrue(helper.getBlockState(pos).fluidState == fluid, "Grating must preserve ${entry.id}'s source")
            val bucket = grating.pickupBlock(null, helper.level, absolute, helper.getBlockState(pos))
            helper.assertTrue(bucket.item == entry.source.get().bucket, "Pickup must return ${entry.id}'s own bucket")
        }
        for (entry in SpaceFluids.all.filter { it.gaseous }) {
            helper.assertFalse(grating.canPlaceLiquid(null, helper.level, absolute, helper.getBlockState(pos), entry.source.get()),
                "Gratings must reject ${entry.id}")
        }
        val previous = AdminConfig.allowLiquidGratings.get()
        try {
            AdminConfig.allowLiquidGratings.set(false)
            for (liquid in GratingLiquid.entries.filter { it != GratingLiquid.EMPTY }) {
                helper.assertFalse(grating.placeLiquid(helper.level, absolute, helper.getBlockState(pos), liquid.fluid.getSource(false)),
                    "Disabled liquid gratings must reject $liquid")
            }
            helper.setBlock(pos.above(), SpaceFluids.OIL.source.get().getSource(false).createLegacyBlock())
            helper.getBlockState(pos).tick(helper.level, absolute, helper.level.random)
            helper.assertTrue(helper.getBlockState(pos).fluidState.isEmpty, "Disabled liquid gratings must not pull in neighboring oil")
        } finally {
            AdminConfig.allowLiquidGratings.set(previous)
        }
        helper.succeed()
    }

    private fun block(id: String) = BuiltInRegistries.BLOCK.getValue(Foundation.id(id))

    @GameTest
    @JvmStatic
    fun denseIceMeltsIntoWaterInTheOverworld(helper: GameTestHelper) {
        val pos = BlockPos(5, 3, 5)
        helper.setBlock(pos.below(), Blocks.STONE)
        helper.setBlock(pos, block("dense_ice"))
        helper.setBlock(pos.east(), Blocks.GLOWSTONE)
        helper.succeedWhen {
            val state = helper.getBlockState(pos)
            state.randomTick(helper.level, helper.absolutePos(pos), helper.level.random)
            helper.assertTrue(helper.getBlockState(pos).`is`(Blocks.WATER),
                "Lit dense ice in the Overworld must melt into water, rather than evaporating as it does in space")
        }
    }

    @GameTest
    @JvmStatic
    fun denseIceKeepsInTheLightOfAsteroidBrightAir(helper: GameTestHelper) {
        val pos = BlockPos(5, 3, 5)
        helper.setBlock(pos, block("dense_ice"))
        helper.setBlock(pos.east(), block("dense_ice"))
        helper.setBlock(pos.west(), block("bright_air"))
        helper.succeedWhen {
            helper.assertTrue(helper.level.getBrightness(LightLayer.BLOCK, helper.absolutePos(pos.east())) >= 13, "The far ice must be lit enough to melt")
            listOf(pos, pos.east()).forEach {
                helper.getBlockState(it).randomTick(helper.level, helper.absolutePos(it), helper.level.random)
                helper.assertBlockPresent(block("dense_ice"), it)
            }
        }
    }

    @GameTest
    @JvmStatic
    fun dishPartsBreakWithTheirBaseAndWebStringsNeedSupport(helper: GameTestHelper) {
        val pos = BlockPos(7, 2, 7)
        helper.setBlock(pos, block("communications_dish"))
        val parts = dishParts(helper.absolutePos(pos))
        helper.assertTrue(parts.all { helper.level.getBlockState(it.pos).`is`(block("multiblock_part")) }, "Every original dish part must be placed")
        helper.level.destroyBlock(parts.last().pos, false)
        helper.assertTrue(helper.getBlockState(pos).isAir && parts.all { helper.level.getBlockState(it.pos).isAir },
            "Breaking a dish part must remove its base and all remaining parts")
        val web = BlockPos(4, 5, 4)
        helper.setBlock(web.above(), Blocks.STONE)
        helper.setBlock(web, block("venus_web_string"))
        helper.setBlock(web.below(), block("venus_glowing_web_string"))
        helper.destroyBlock(web.above())
        helper.assertTrue(helper.getBlockState(web).isAir && helper.getBlockState(web.below()).isAir,
            "Hanging web strings must detach when their support disappears")
        helper.succeed()
    }
}
