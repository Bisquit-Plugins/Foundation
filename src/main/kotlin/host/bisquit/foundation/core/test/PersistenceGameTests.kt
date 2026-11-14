package host.bisquit.foundation.core.test

import com.mojang.authlib.GameProfile
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.admin.GearSaves
import host.bisquit.foundation.admin.MinerCounts
import host.bisquit.foundation.admin.test.AdminGameTests
import host.bisquit.foundation.beam.*
import host.bisquit.foundation.boss.Boss
import host.bisquit.foundation.boss.BossFeature
import host.bisquit.foundation.boss.BlazeBoss
import host.bisquit.foundation.boss.SkeletonBoss
import host.bisquit.foundation.boss.TntProjectile
import host.bisquit.foundation.creature.*
import host.bisquit.foundation.crafting.CraftingFeature
import host.bisquit.foundation.crafting.UnlockedSchematics
import host.bisquit.foundation.display.DisplayBlockEntity
import host.bisquit.foundation.dungeon.DungeonChestBlockEntity
import host.bisquit.foundation.dungeon.DungeonSpawnerBlockEntity
import host.bisquit.foundation.energy.EnergyFeature
import host.bisquit.foundation.fixture.FixtureFeature
import host.bisquit.foundation.fixture.LightingPanelEntity
import host.bisquit.foundation.fixture.MeteorBlockEntity
import host.bisquit.foundation.fluid.CanisterItem
import host.bisquit.foundation.fluid.SpaceFluids
import host.bisquit.foundation.fluid.pipe.FluidPipeBlockEntity
import host.bisquit.foundation.fluid.pipe.FluidPipeBlock
import host.bisquit.foundation.fluid.pipe.PipeColor
import host.bisquit.foundation.fluid.tank.FluidTankBlockEntity
import host.bisquit.foundation.gadget.*
import host.bisquit.foundation.gsmachine.GsModification
import host.bisquit.foundation.gsmachine.LiquidSeparatorBlockEntity
import host.bisquit.foundation.logistics.AutoLaunch
import host.bisquit.foundation.logistics.ControllerDirectory
import host.bisquit.foundation.logistics.LaunchController
import host.bisquit.foundation.machine.MachineBlockEntity
import host.bisquit.foundation.machine.MachineField
import host.bisquit.foundation.miner.*
import host.bisquit.foundation.oxygen.AirLockController
import host.bisquit.foundation.oxygen.AirLockFrameBlock
import host.bisquit.foundation.refining.Terraformer
import host.bisquit.foundation.mob.EvolvedCreeper
import host.bisquit.foundation.mob.Juicer
import host.bisquit.foundation.player.*
import host.bisquit.foundation.power.PowerPartBlockEntity
import host.bisquit.foundation.race.RaceData
import host.bisquit.foundation.rocket.*
import host.bisquit.foundation.suit.SuitFeature
import host.bisquit.foundation.survival.SurvivalFeature
import host.bisquit.foundation.survival.SurvivalState
import host.bisquit.foundation.tool.ChecklistState
import host.bisquit.foundation.tool.ToolFeature
import host.bisquit.foundation.utility.*
import host.bisquit.foundation.vehicle.GroundVehicle
import host.bisquit.foundation.weather.StormState
import host.bisquit.foundation.weather.WeatherKind
import host.bisquit.foundation.weather.WeatherState
import host.bisquit.foundation.world.settlement.CrashedProbeBlockEntity
import host.bisquit.foundation.world.spawning.Meteor
import host.bisquit.foundation.world.station.StationBook
import host.bisquit.foundation.world.station.StationOrbit
import host.bisquit.foundation.world.travel.*
import host.bisquit.foundation.world.zerog.StationSpin
import host.bisquit.foundation.world.zerog.StationSpins
import host.bisquit.foundation.world.zerog.SpinStructure
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestGenerator
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.gametest.framework.TestFunction
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.ListTag
import net.minecraft.nbt.NbtUtils
import net.minecraft.network.chat.Component
import net.minecraft.world.Container
import net.minecraft.world.InteractionHand
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.Mob
import net.minecraft.world.entity.projectile.Projectile
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.saveddata.SavedData
import net.minecraft.world.level.levelgen.structure.BoundingBox
import net.minecraft.world.level.material.Fluids
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.SimpleFluidContent
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate
import host.bisquit.foundation.space.SpaceFeature
import net.neoforged.neoforge.registries.NeoForgeRegistries
import java.lang.reflect.Modifier
import java.util.UUID

/** Registry-generated tests keep new registrations in the audit, including types sharing an implementation. */
@GameTestHolder(Foundation.ID)
@PrefixGameTestTemplate(false)
object PersistenceGameTests {
    @GameTestGenerator
    @JvmStatic
    fun registeredTypes(): Collection<TestFunction> = buildList {
        BuiltInRegistries.BLOCK_ENTITY_TYPE.entrySet().filter { it.key.location().namespace == Foundation.ID }.forEach { (key, type) ->
            add(TestFunction("persistence", "persistence.block.${key.location().path}", "foundation:empty", 100, 0, true) { helper ->
                val default = type.validBlocks.sortedBy { BuiltInRegistries.BLOCK.getKey(it).toString() }.first().defaultBlockState()
                val state = if (key.location().path == "beam_receiver") default.setValue(BeamNodeBlock.ATTACHED, Direction.WEST) else default
                val firstPos = helper.absolutePos(BlockPos(4, 2, 4))
                val secondPos = helper.absolutePos(BlockPos(11, 2, 11))
                helper.level.setBlock(firstPos, state, 2)
                val first = requireNotNull(type.create(firstPos, state))
                helper.level.setBlockEntity(first)
                seedBlock(helper, first)
                val registries = helper.level.registryAccess()
                val saved = first.saveWithoutMetadata(registries)
                helper.level.setBlock(secondPos, state, 2)
                val second = requireNotNull(type.create(secondPos, state))
                helper.level.setBlockEntity(second)
                second.loadWithComponents(saved.copy(), registries)
                helper.assertTrue(saved == second.saveWithoutMetadata(registries),
                    "${key.location()} lost state: $saved -> ${second.saveWithoutMetadata(registries)}")
                if (first is MachineBlockEntity && second is MachineBlockEntity) {
                    helper.assertTrue(saved.getLong("Ticks") > 0, "A machine's fuel and work phase must be serialized")
                    helper.assertTrue(first.energy?.poweredByTier == second.energy?.poweredByTier, "Stored power must retain its supplied tier")
                }
                inventory("block", key.location().path, first.javaClass)
                helper.succeed()
            })
        }
        BuiltInRegistries.ENTITY_TYPE.entrySet().filter { it.key.location().namespace == Foundation.ID }.forEach { (key, type) ->
            add(TestFunction("persistence", "persistence.entity.${key.location().path}", "foundation:empty", 100, 0, true) { helper ->
                val first = requireNotNull(type.create(helper.level))
                first.moveTo(helper.absoluteVec(Vec3(7.5, 3.0, 7.5)))
                seedEntity(helper, first)
                val saved = savedEntity(first)
                val second = requireNotNull(type.create(helper.level))
                second.load(saved.copy())
                helper.assertTrue(saved == savedEntity(second), "${key.location()} lost state: $saved -> ${savedEntity(second)}")
                if (first is Slimeling && second is Slimeling) helper.assertTrue(first.feedingCredit == second.feedingCredit, "Paid feeding credit must survive")
                if (first is ArrivalVehicle) helper.assertTrue(first.tickCount == second.tickCount, "Arrival descent must resume at its saved flight age")
                if (first is EntryPod && second is EntryPod) helper.assertTrue(first.groundY == second.groundY, "The pod's braking altitude must survive")
                if (first is RocketEntity && second is RocketEntity) {
                    helper.assertTrue(first.cargoLaunchDelay == second.cargoLaunchDelay && first.cargoLaunchStatus == second.cargoLaunchStatus,
                        "The accepted cargo launch request must survive")
                }
                if (first is Flag) helper.assertTrue(saved.getFloat("Damage") == 10f, "Accumulated flag damage must be saved")
                inventory("entity", key.location().path, first.javaClass)
                helper.succeed()
            })
        }
    }

    private fun inventory(kind: String, id: String, type: Class<*>) {
        val hierarchy = generateSequence<Class<*>>(type) { it.superclass }.takeWhile { it.name.startsWith("host.bisquit.foundation.") }.toList()
        val fields = hierarchy.asSequence().flatMap { it.declaredFields.asSequence() }.filter { !Modifier.isStatic(it.modifiers) && !it.isSynthetic }
            .map { it.name.removeSuffix("\$delegate") }.toList()
        Foundation.LOGGER.info("PERSISTENCE INVENTORY {} {} {} fields={} hierarchy={}", kind, id, type.simpleName, fields, hierarchy.map { it.simpleName })
    }

    private fun seedBlock(helper: GameTestHelper, entity: BlockEntity) {
        if (entity is MachineBlockEntity) {
            entity.energy?.let { it.stored = it.capacity / 3; it.receiveTiered(100, false, 2) }
            entity.inventory?.let { inventory ->
                inventory.rules.indices.forEach { slot ->
                    val candidate = BuiltInRegistries.ITEM.firstOrNull { it !== Items.AIR && inventory.isItemValid(slot, ItemStack(it)) }
                    if (candidate != null) inventory[slot] = ItemStack(candidate, minOf(slot + 1, inventory.getSlotLimit(slot), candidate.defaultMaxStackSize))
                }
            }
            entity.fluidPorts.forEach { port ->
                val fluid = BuiltInRegistries.FLUID.firstOrNull { it.isSource(it.defaultFluidState()) && port.tank.isFluidValid(FluidStack(it, 1)) }
                if (fluid != null) port.tank.fill(FluidStack(fluid, minOf(731, port.tank.capacity)), FluidAction.EXECUTE)
            }
            entity.serverTick()
            entity.fields.forEach { field ->
                when (field) {
                    is MachineField.IntField -> field.value = if (field.value < 0) 0 else field.value + 1
                    is MachineField.FloatField -> field.value += 0.375f
                    is MachineField.BooleanField -> field.value = !field.value
                }
                field.changed()
            }
        }
        if (entity is Container && entity.containerSize > 0) {
            entity.setItem(entity.containerSize - 1, ItemStack(Items.DIAMOND, 7))
        }
        when (entity) {
            is FluidPipeBlockEntity -> entity.handler.fill(FluidStack(Fluids.WATER, 137), FluidAction.EXECUTE)
            is FluidTankBlockEntity -> entity.fill(FluidStack(Fluids.WATER, 9731), FluidAction.EXECUTE)
            is BeamNode -> {
                helper.level.setBlock(entity.blockPos.relative(entity.attachment), block("energy_storage_module").defaultBlockState(), 2)
                val target = entity.blockPos.east(2)
                helper.level.setBlock(target, block("beam_reflector").defaultBlockState(), 2)
                helper.assertTrue(entity.aimAt(target), "Beam setup must create a real link")
            }
            is Telepad -> {
                entity.owner = UUID.randomUUID()
                entity.claimAddress(entity.blockPos.hashCode() and Int.MAX_VALUE)
                entity.selectDestination(123456)
            }
            is LaserTurret -> {
                entity.owner = UUID.randomUUID()
                entity.ownerName = "persistence"
                entity.players.addAll(listOf("first", "second"))
                entity.entities.addAll(listOf(Foundation.id("juicer"), Foundation.id("meteor")))
            }
            is LaunchController -> { entity.ownerName = "persistence"; entity.setFrequency(entity.blockPos.hashCode() and Int.MAX_VALUE) }
            is AirLockController -> {
                entity.owner = "persistence"
                entity.playerToOpenFor = "guest"
                entity.horizontalMode = true
                entity.playerDistanceActivation = false
                entity.redstoneActivation = false
                entity.invertSelection = false
                val frame = BuiltInRegistries.BLOCK.first { it is AirLockFrameBlock }
                for (x in 0..2) for (z in 0..2) {
                    if (x == 0 && z == 0 || x == 1 && z == 1) continue
                    helper.level.setBlock(entity.blockPos.offset(x, 0, z), frame.defaultBlockState(), 2)
                }
                repeat(5) { entity.serverTick() }
            }
            is MinerBase -> {
                entity.link(requireNotNull(MinerFeature.MINER.get().create(helper.level)))
                entity.findTargetPoints()
                entity.nextTarget()
            }
            is PowerPartBlockEntity -> entity.main = entity.blockPos.below()
            is DungeonSpawnerBlockEntity -> { entity.setRoom(AABB(entity.blockPos).inflate(2.0)); entity.linkChest(entity.blockPos.east()) }
            is DungeonChestBlockEntity -> entity.prepareLoot(1234567)
            is ParachestBlockEntity -> seedHold(entity.hold)
            is LightingPanelEntity -> { entity.color = 0x125678; entity.copyBase(Blocks.OAK_LOG.defaultBlockState()) }
            is MeteorBlockEntity -> entity.setHeat(321)
            is SlimelingEggEntity -> { entity.owner = UUID.randomUUID(); entity.ownerName = "persistence"; entity.timeToHatch = 123 }
            is TelemetryBlockEntity -> entity.link(UUID.randomUUID())
            is ArcLampBlockEntity -> entity.rotateBeam()
            is EmergencyPostBlockEntity -> entity.click(AdminGameTests.mockPlayer(helper), Direction.NORTH, InteractionHand.MAIN_HAND)
            is DisplayBlockEntity -> entity.changeChannel()
            is MagneticCraftingBlockEntity -> {
                entity.grid.setItem(4, ItemStack(Items.OAK_LOG, 2))
                helper.assertTrue(entity.consume(), "Crafting setup must remember a recipe")
                entity.automation.extractItem(9, 1, false)
            }
            is CrashedProbeBlockEntity -> entity.dropCore = true
            is LiquidSeparatorBlockEntity -> {
                entity.firstTank.fill(FluidStack(Fluids.WATER, 731), FluidAction.EXECUTE)
                entity.secondTank.fill(FluidStack(Fluids.LAVA, 1371), FluidAction.EXECUTE)
            }
        }
    }

    private fun seedHold(hold: CargoHold) {
        hold.load(RocketCargo(List(20) { index -> when (index) {
            2 -> ItemStack(Items.DIAMOND, 7)
            17 -> ItemStack(Items.IRON_INGOT, 13)
            else -> ItemStack.EMPTY
        } }, 1731))
    }

    /** Entity data with its attributes in a fixed order; the attribute map saves them in identity-hash order. */
    private fun savedEntity(entity: Entity) = entity.saveWithoutId(CompoundTag()).apply {
        if (contains("attributes")) put("attributes", ListTag().apply { addAll(getList("attributes", 10).sortedBy { (it as CompoundTag).getString("id") }) })
    }

    private fun seedEntity(helper: GameTestHelper, entity: Entity) {
        entity.customName = Component.literal("persistence")
        entity.persistentData.putInt("PersistenceSentinel", 731)
        if (entity is LivingEntity) entity.health = entity.maxHealth / 2
        if (entity is Mob) entity.setPersistenceRequired()
        if (entity is Projectile) entity.owner = AdminGameTests.mockPlayer(helper)
        if (entity is SkeletonBoss) {
            AdminGameTests.mockPlayer(helper).startRiding(entity, true)
            entity.aiStep()
        }
        if (entity is BlazeBoss) entity.aiStep()
        when (entity) {
            is RocketEntity -> {
                val item = BuiltInRegistries.ITEM.filterIsInstance<RocketItem>().first { it.tier.unmanned && it.cargoSlots > 0 }
                entity.load(ItemStack(item))
                entity.fuelTank.fill(FluidStack(SpaceFluids.FUEL.source, 1371), FluidAction.EXECUTE)
                entity.cargo.setItem(2, ItemStack(Items.DIAMOND, 7))
                entity.cargo.setItem(entity.cargo.containerSize - 1, ItemStack(Items.GOLD_INGOT, 13))
                entity.configureAutomation(RocketDestination(71, Level.OVERWORLD, helper.absolutePos(BlockPos(11, 2, 11))),
                    AutoLaunch.TIME_30_SECONDS, helper.absolutePos(BlockPos(4, 2, 4)), true)
                entity.requestCargoLaunch()
            }
            is AstroMiner -> {
                entity.ownerId = UUID.randomUUID()
                entity.posBase = helper.absolutePos(BlockPos(3, 2, 3))
                entity.posTarget = entity.posBase.east(5)
                entity.waypointBase = entity.posBase.above()
                entity.energyLevel = 731
                entity.aiState = MinerState.MINING
                entity.resumeState = MinerState.RETURNING
                entity.wayPoints.addAll(listOf(entity.posBase, entity.posBase.east(2)))
                entity.minePoints.addAll(listOf(entity.posBase.east(3), entity.posBase.east(4)))
                entity.minePointCurrent = entity.posBase.east(2)
                entity.inventory[0] = ItemStack(Items.DIAMOND, 3)
                entity.inventory[226] = ItemStack(Items.IRON_INGOT, 17)
                entity.pathBlockedCount = 2
                entity.mineCount = 23
                entity.targetYaw = 45f
                entity.timeInCurrentState = 111
            }
            is GroundVehicle -> {
                entity.variant = 3
                entity.fuelTank.fill(FluidStack(SpaceFluids.FUEL.source, 731), FluidAction.EXECUTE)
                if (entity.cargo.containerSize > 0) entity.cargo.setItem(entity.cargo.containerSize - 1, ItemStack(Items.DIAMOND, 17))
            }
            is ArrivalVehicle -> { seedHold(entity.hold); entity.tickCount = 131 }
            is Parachest -> { seedHold(entity.hold); entity.color = net.minecraft.world.item.DyeColor.PURPLE }
            is Slimeling -> {
                val owner = AdminGameTests.mockPlayer(helper)
                entity.ownerUUID = owner.uuid
                entity.ownerName = "persistence"
                entity.setTame(true, true)
                entity.growth = 13131
                entity.strength = 0.7f
                entity.color = 0x123456
                entity.kills = 23
                entity.cargo.setItem(0, stack("slimeling_cargo"))
                entity.cargo.setItem(7, ItemStack(Items.DIAMOND, 3))
                entity.cargo.setItem(27, ItemStack(Items.IRON_INGOT, 17))
                owner.setItemInHand(InteractionHand.MAIN_HAND, ItemStack(entity.favoriteFood))
                entity.mobInteract(owner, InteractionHand.MAIN_HAND)
            }
            is AstroWolf -> {
                entity.ownerUUID = UUID.randomUUID()
                entity.setTame(true, true)
                entity.gear.setItem(0, stack("oxygen_mask"))
                entity.gear.setItem(1, stack("wolf_thermal_suit"))
                entity.gear.setItem(2, stack("heavy_oxygen_tank").apply { damageValue = 71 })
            }
            is Boss -> entity.linkSpawner(helper.absolutePos(BlockPos(4, 2, 4)))
            is Juicer -> entity.hanging = true
            is EvolvedCreeper -> entity.isBaby = true
            is Flag -> {
                entity.ownerName = "persistence"
                entity.facingAngle = 123
                entity.hurt(entity.damageSources().generic(), 1f)
                entity.indestructible = true
            }
            is HangingSchematic -> entity.place(helper.absolutePos(BlockPos(7, 3, 7)), Direction.WEST, stack("buggy_schematic"))
            is MeteorChunk -> { entity.hot = true; entity.thrown = true; entity.pickup = 1 }
            is Grapple -> { entity.string = ItemStack(Items.STRING, 3); entity.pickup = 1 }
            is SmallAsteroid -> { entity.spinPitch = 1.25f; entity.spinYaw = 2.5f; entity.tickCount = 731 }
            is Meteor -> { entity.meteorSize = 7; entity.blastDivisor = 2; entity.leavesBlock = false }
            is TntProjectile -> entity.launch(Vec3(1.0, 2.0, 3.0))
        }
        if (entity is LandingBalloons) { entity.setOnGround(true); repeat(2) { entity.tick() } }
        if (entity is EntryPod && entity.venus) entity.tick()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun machinesDirtyExternalChangesAndKeepOptionsOnLoad(helper: GameTestHelper) {
        val pos = BlockPos(7, 2, 7)
        helper.setBlock(pos, block("terraformer"))
        val machine = helper.getBlockEntity<Terraformer>(pos)
        val chunk = helper.level.getChunkAt(machine.blockPos)
        chunk.isUnsaved = false
        machine.treesDisabled = true
        helper.assertTrue(chunk.isUnsaved, "Options must be dirty before the next machine tick")
        chunk.isUnsaved = false
        machine.energy.receiveEnergy(731, false)
        helper.assertTrue(chunk.isUnsaved, "An external energy transfer must be dirty before the next machine tick")
        machine.grassDisabled = true
        val tag = machine.saveWithoutMetadata(helper.level.registryAccess())
        val restored = Terraformer(helper.absolutePos(pos.east(3)), machine.blockState)
        restored.loadWithComponents(tag, helper.level.registryAccess())
        restored.setLevel(helper.level)
        restored.onLoad()
        helper.assertTrue(restored.treesDisabled && restored.grassDisabled, "onLoad must retain saved user options")
        helper.setBlock(pos.west(3), block("parachest"))
        val chest = helper.getBlockEntity<ParachestBlockEntity>(pos.west(3))
        val chestChunk = helper.level.getChunkAt(chest.blockPos)
        chestChunk.isUnsaved = false
        chest.hold.fuel.fill(FluidStack(SpaceFluids.FUEL.source, 731), FluidAction.EXECUTE)
        helper.assertTrue(chestChunk.isUnsaved, "Changing parachest fuel without changing items must mark the chunk dirty")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun pipeRebuildsReleaseUnloadedMembersWithoutLosingFluid(helper: GameTestHelper) {
        val firstPos = BlockPos(6, 2, 7)
        val secondPos = firstPos.east()
        val state = block("fluid_pipe").defaultBlockState()
        helper.setBlock(firstPos, state.setValue(FluidPipeBlock.COLOR, PipeColor.RED))
        helper.setBlock(secondPos, state.setValue(FluidPipeBlock.COLOR, PipeColor.BLUE))
        val first = helper.getBlockEntity<FluidPipeBlockEntity>(firstPos)
        val second = helper.getBlockEntity<FluidPipeBlockEntity>(secondPos)
        first.handler.fill(FluidStack(Fluids.WATER, 137), FluidAction.EXECUTE)
        second.handler.fill(FluidStack(Fluids.WATER, 173), FluidAction.EXECUTE)
        helper.setBlock(secondPos, state.setValue(FluidPipeBlock.COLOR, PipeColor.RED))
        first.topologyChanged()
        second.topologyChanged()
        repeat(3) { first.network; second.network }
        helper.assertTrue(first.buffer.amount + second.buffer.amount == 310, "Joining pipe sections must conserve their buffers")
        val saved = second.saveWithoutMetadata(helper.level.registryAccess())
        second.onChunkUnloaded()
        second.setRemoved()
        helper.assertTrue(first.cachedNetwork == null && second.cachedNetwork == null, "Unloading must release every network membership reference")
        val reloaded = FluidPipeBlockEntity(second.blockPos, second.blockState)
        reloaded.loadWithComponents(saved, helper.level.registryAccess())
        helper.level.setBlockEntity(reloaded)
        reloaded.onLoad()
        helper.assertTrue(first.network === reloaded.network && first.network.contents.amount == 310,
            "Reloading must reconnect sections and preserve their combined fluid: first=${first.buffer}, second=${reloaded.buffer}, " +
                "colors=${first.color}/${reloaded.color}, pipes=${first.network.pipes.size}/${reloaded.network.pipes.size}, saved=$saved")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun addressedCargoWaitsForAnUnloadedDestination(helper: GameTestHelper) {
        val item = BuiltInRegistries.ITEM.filterIsInstance<RocketItem>().first { it.tier.unmanned && it.cargoSlots > 0 }
        val rocket = requireNotNull(RocketItem.create(helper.level, ItemStack(item)))
        rocket.moveTo(helper.absoluteVec(Vec3(7.5, 3.0, 7.5)))
        rocket.fuelTank.fill(FluidStack(SpaceFluids.FUEL.source, 731), FluidAction.EXECUTE)
        rocket.cargo.setItem(7, ItemStack(Items.DIAMOND, 13))
        val address = BlockPos(2000000, 80, 2000000)
        val frequency = helper.absolutePos(BlockPos(7, 2, 7)).hashCode() and Int.MAX_VALUE
        ControllerDirectory.of(helper.level).claim(frequency, address.east(2), address)
        rocket.configureAutomation(RocketDestination(frequency, helper.level.dimension(), address), null, null, true)
        rocket.testExitHeight = rocket.blockY - 1
        rocket.launchNow()
        repeat(3) { rocket.tick() }
        helper.assertTrue(!rocket.isRemoved && rocket.phase == RocketEntity.Phase.EXITED,
            "A saved destination whose chunk is unloaded must not destroy the cargo rocket")
        helper.assertTrue(rocket.cargo.getItem(7).count == 13 && rocket.fuel > 0, "Waiting must preserve cargo and fuel")
        helper.assertFalse(helper.level.hasChunkAt(address), "Retrying arrival must not synchronously load the target")
        ControllerDirectory.of(helper.level).remove(address.east(2))
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun dungeonRewardsWaitAndSurviveAnotherSave(helper: GameTestHelper) {
        val pos = BlockPos(4, 2, 4)
        helper.setBlock(pos, block("boss_spawner"))
        val spawner = helper.getBlockEntity<DungeonSpawnerBlockEntity>(pos)
        spawner.setRoom(AABB(helper.absoluteVec(Vec3(6.0, 4.0, 6.0)), helper.absoluteVec(Vec3(8.0, 6.0, 8.0))))
        val unloaded = BlockPos(2000000, 80, 2000000)
        spawner.linkChest(unloaded)
        val boss = requireNotNull(BossFeature.SKELETON.get().create(helper.level))
        val registries = helper.level.registryAccess()
        val active = spawner.saveWithoutMetadata(registries).apply { putUUID("Boss", boss.uuid) }
        spawner.loadWithComponents(active, registries)
        spawner.bossDefeated(boss, ItemStack(Items.DIAMOND, 7))
        val saved = spawner.saveWithoutMetadata(registries)
        helper.assertTrue(saved.contains("PendingTreasure") && !helper.level.hasChunkAt(unloaded),
            "Victory must save pending treasure without loading its chest chunk")
        val restored = DungeonSpawnerBlockEntity(helper.absolutePos(pos.east(7)), spawner.blockState)
        restored.loadWithComponents(saved, registries)
        restored.setLevel(helper.level)
        helper.assertTrue(saved == restored.saveWithoutMetadata(registries), "Pending treasure must survive another save")
        val chestPos = BlockPos(9, 2, 4)
        helper.setBlock(chestPos, block("tier_1_treasure_chest"))
        restored.linkChest(helper.absolutePos(chestPos))
        restored.serverTick()
        val chest = helper.getBlockEntity<DungeonChestBlockEntity>(chestPos)
        helper.assertTrue((0 until chest.containerSize).any { chest.getItem(it).`is`(Items.DIAMOND) && chest.getItem(it).count == 7 },
            "The restored pending reward must reach the loaded chest")
        helper.assertFalse(restored.saveWithoutMetadata(registries).contains("PendingTreasure"), "Delivered treasure must not be delivered twice")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun queenDistinguishesUnloadedMinionsFromDefeatedMinions(helper: GameTestHelper) {
        val pos = BlockPos(7, 2, 7)
        helper.setBlock(pos, block("venus_boss_spawner"))
        val spawner = helper.getBlockEntity<DungeonSpawnerBlockEntity>(pos)
        spawner.setRoom(AABB(helper.absoluteVec(Vec3(5.0, 2.0, 5.0)), helper.absoluteVec(Vec3(10.0, 8.0, 10.0))))
        val queen = requireNotNull(BossFeature.QUEEN.get().create(helper.level))
        queen.moveTo(helper.absoluteVec(Vec3(7.5, 3.0, 7.5)))
        queen.linkSpawner(spawner.blockPos)
        queen.hurt(queen.damageSources().generic(), 51f)
        val child = UUID.randomUUID()
        val saved = queen.saveWithoutId(CompoundTag()).apply {
            put("Children", ListTag().apply { add(NbtUtils.createUUID(child)) })
            put("ChildPositions", CompoundTag().apply { putLong(child.toString(), BlockPos(2000000, 80, 2000000).asLong()) })
        }
        queen.load(saved)
        queen.tick()
        helper.assertTrue(queen.shouldEvade, "An unloaded minion must keep the queen's fight phase")
        val reloaded = queen.saveWithoutId(CompoundTag()).apply {
            getCompound("ChildPositions").putLong(child.toString(), helper.absolutePos(BlockPos(9, 3, 9)).asLong())
        }
        queen.load(reloaded)
        queen.tick()
        helper.assertFalse(queen.shouldEvade, "Missing minions in fully loaded entity chunks must not leave the queen stuck after restart")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun savedDataFactoriesKeepEveryRecord(helper: GameTestHelper) {
        val owner = GameProfile(UUID.randomUUID(), "persistence")
        val guest = GameProfile(UUID.randomUUID(), "guest")
        val book = StationBook().apply {
            val station = open(StationOrbit.OVERWORLD, owner)
            open(StationOrbit.MARS, owner)
            rename(owner.id, station.id, "persistent station")
            invite(owner.id, guest)
            setOpenToAll(owner.id, true)
        }
        roundTrip(helper, book, StationBook.FACTORY)
        val structure = SpinStructure(BlockPos(7, 73, 17), 7.5, 17.5, 731.0, BoundingBox(1, 70, 10, 15, 80, 30),
            listOf(BlockPos(3, 73, 17), BlockPos(13, 73, 17)), listOf(BlockPos(7, 73, 11)))
        val spins = StationSpins().apply { this[2] = StationSpin(structure, omega = 0.03, target = 0.05, accel = 0.001, firing = true) }
        roundTrip(helper, spins, StationSpins.FACTORY)
        val weather = WeatherState().apply { WeatherKind.entries.forEach { this[it] = StormState(true, 731, 1371, 0.3f, 0.5f, 71) } }
        roundTrip(helper, weather, WeatherState.FACTORY)
        val pads = TelepadAddresses().apply {
            claim(731, BlockPos(3, 4, 5), true)
            claim(1371, BlockPos(-31, 37, 117), false, Foundation.id("mars"))
        }
        roundTrip(helper, pads, TelepadAddresses.FACTORY)
        val controllers = ControllerDirectory().apply {
            claim(731, BlockPos(3, 4, 5), BlockPos(7, 4, 5))
            claim(1371, BlockPos(30, 4, 50), null)
        }
        roundTrip(helper, controllers, ControllerDirectory.FACTORY)
        val races = RaceData().apply {
            val team = personal(owner.id, owner.name)
            invite(owner.id, team.id, guest.id)
            accept(guest.id, guest.name, team.id)
            shareSchematic(owner.id, Foundation.id("rocket_tier_2"))
            invite(owner.id, team.id, UUID.randomUUID())
            tick(setOf(owner.id))
            arrive(owner.id, Foundation.id("mars"))
            markWelcomeSeen(owner.id)
        }
        roundTrip(helper, races, RaceData.FACTORY)
        val gear = GearSaves().apply {
            inventories[owner.name] = CompoundTag().apply { putInt("sentinel", 731) }
            held.add(owner.name)
            setDirty()
        }
        roundTrip(helper, gear, GearSaves.factory)
        helper.succeed()
    }

    private fun <T : SavedData> roundTrip(helper: GameTestHelper, data: T, factory: SavedData.Factory<T>) {
        val registries = helper.level.registryAccess()
        helper.assertTrue(data.isDirty, "${data.javaClass.simpleName} mutations must mark data dirty")
        val saved = data.save(CompoundTag(), registries)
        val restored = factory.deserializer().apply(saved.copy(), registries)
        helper.assertTrue(saved == restored.save(CompoundTag(), registries), "${data.javaClass.simpleName} lost records")
        if (data is GearSaves && restored is GearSaves) helper.assertTrue(data.held == restored.held, "Held gear must stay held after restart")
        inventory("saved_data", data.javaClass.simpleName, data.javaClass)
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun attachmentsSurviveSaveAndClone(helper: GameTestHelper) {
        val player = AdminGameTests.mockPlayer(helper)
        player.getData(PlayerFeature.gear)[GearSlot.MASK] = stack("oxygen_mask")
        player.setData(PlayerFeature.glassPalette, GlassPalette(0x123456, 0x654321, 0x124578))
        player.setData(SurvivalFeature.state, SurvivalState(thermalLevel = -17, radiation = 31, oxygenValid = false, nextSuffocation = 37, suffocationHits = 7))
        player.setData(CraftingFeature.schematics, UnlockedSchematics(setOf(Foundation.id("rocket_tier_2"), Foundation.id("astro_miner"))))
        player.getData(MinerOwners.DATA).miners[UUID.randomUUID()] = OwnedMiner(Foundation.id("mars"), 131L, false)
        MinerCounts.set(player, 7)
        player.setData(UtilityFeature.cryoCooldown, 1371)
        player.setData(UtilityFeature.panelColor, 0x123456)
        player.setData(FixtureFeature.panelBases, mapOf("square_lighting_panel" to Blocks.OAK_LOG.defaultBlockState()))
        player.setData(ToolFeature.checklist, ChecklistState(setOf("fuel", "oxygen")))
        player.setData(Travel.parachute, true)
        player.setData(Travel.spawnPoints, mapOf(Level.OVERWORLD to BlockPos(7, 73, 137)))
        player.setData(Travel.bedSpawns, setOf(Level.OVERWORLD))
        player.setData(Travel.bedWarning, true)
        player.setData(Travel.justLanded, true)
        val saved = requireNotNull(player.serializeAttachments(player.registryAccess()))
        val restored = AdminGameTests.mockPlayer(helper)
        restored.load(player.saveWithoutId(CompoundTag()))
        helper.assertTrue(saved == restored.serializeAttachments(restored.registryAccess()), "Player attachments must survive a save")
        helper.assertTrue(restored.getData(SurvivalFeature.state).suffocationHits == 7, "Suffocation damage must survive reconnects")
        helper.assertFalse(restored.getData(Travel.justLanded), "The one-tick arrival flag must not survive reconnects")
        val clone = AdminGameTests.mockPlayer(helper)
        clone.copyAttachmentsFrom(player, false)
        helper.assertTrue(saved == clone.serializeAttachments(clone.registryAccess()), "Serializable attachments must survive dimension clones")
        val dead = AdminGameTests.mockPlayer(helper)
        dead.copyAttachmentsFrom(player, true)
        val expectedOnDeath = saved.copy().apply {
            remove("foundation:player_gear")
            remove("foundation:survival")
            remove("foundation:parachute")
        }
        helper.assertTrue(expectedOnDeath == dead.serializeAttachments(dead.registryAccess()), "Every attachment must follow its death-copy policy")
        helper.assertTrue(dead.getData(PlayerFeature.glassPalette) == player.getData(PlayerFeature.glassPalette), "Palette survives death")
        helper.assertTrue(dead.getData(CraftingFeature.schematics) == player.getData(CraftingFeature.schematics), "Schematics survive death")
        helper.assertTrue(dead.getData(MinerOwners.DATA).miners == player.getData(MinerOwners.DATA).miners, "Owned miners survive death")
        helper.assertTrue(dead.getData(SurvivalFeature.state) == SurvivalState(), "Environmental damage resets on death")
        helper.assertTrue(dead.getData(PlayerFeature.gear).isEmpty, "Gear follows the separate keepInventory/drop handlers")
        val registered = NeoForgeRegistries.ATTACHMENT_TYPES.keySet().filter { it.namespace == Foundation.ID && it != SpaceFeature.dayTime.id }
        helper.assertTrue(registered.size == saved.size() + 1, "Every attachment must be exercised, including the transient arrival flag: $registered")
        registered.forEach { Foundation.LOGGER.info("PERSISTENCE INVENTORY attachment {}", it.path) }
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun itemComponentsSurviveStackSerialization(helper: GameTestHelper) {
        val original = ItemStack(Items.DIAMOND).apply {
            set(EnergyFeature.ENERGY, 1371)
            set(RocketFeature.fuel, 731)
            set(RocketFeature.engine, RocketEngine.ION_ENGINE)
            set(SurvivalFeature.shieldTime, 137)
            set(SuitFeature.ENABLED, true)
            set(GsModification.MODULES, listOf("speed", "epp"))
            set(CanisterItem.CONTENTS, SimpleFluidContent.copyOf(FluidStack(SpaceFluids.FUEL.source, 731)))
        }
        val restored = ItemStack.parse(helper.level.registryAccess(), original.save(helper.level.registryAccess())).orElseThrow()
        helper.assertTrue(ItemStack.matches(original, restored), "Every item component must survive stack serialization")
        val registered = BuiltInRegistries.DATA_COMPONENT_TYPE.keySet().filter { it.namespace == Foundation.ID }
        helper.assertTrue(registered.size == 7, "New item components need non-default persistence coverage: $registered")
        registered.forEach { Foundation.LOGGER.info("PERSISTENCE INVENTORY component {}", it.path) }
        helper.succeed()
    }

    private fun block(id: String) = BuiltInRegistries.BLOCK.get(Foundation.id(id))
    private fun stack(id: String) = ItemStack(BuiltInRegistries.ITEM.get(Foundation.id(id)))
}
