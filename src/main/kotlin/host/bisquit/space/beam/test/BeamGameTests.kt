package host.bisquit.space.beam.test

import host.bisquit.space.BisquitSpace
import host.bisquit.space.beam.BeamNode
import host.bisquit.space.beam.BeamNodeBlock
import host.bisquit.space.beam.LaserTurret
import host.bisquit.space.beam.ReceiverMode
import host.bisquit.space.beam.Telepad
import host.bisquit.space.beam.TelepadAddresses
import host.bisquit.space.core.test.CoreGameTests
import host.bisquit.space.machine.storage.EnergyStorageBlockEntity
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.GameType
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.Vec3
import net.minecraft.nbt.CompoundTag
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate

@GameTestHolder(BisquitSpace.ID)
@PrefixGameTestTemplate(false)
object BeamGameTests {
    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun receiverCapabilityFollowsNeighborReplacement(helper: GameTestHelper) {
        val pos = BlockPos(7, 2, 7)
        helper.setBlock(pos.west(), block("energy_storage_module"))
        helper.setBlock(pos, block("beam_receiver").defaultBlockState().setValue(BeamNodeBlock.ATTACHED, Direction.WEST))
        val receiver = helper.getBlockEntity<BeamNode>(pos)
        val old = requireNotNull(receiver.attachedEnergy())
        helper.setBlock(pos.west(), Blocks.STONE)
        helper.assertTrue(receiver.attachedEnergy() == null, "Removing the neighbor must invalidate the capability")
        helper.setBlock(pos.west(), block("energy_storage_module"))
        val replacement = requireNotNull(receiver.attachedEnergy())
        helper.assertTrue(replacement !== old, "The endpoint must attach to the replacement storage")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun nonOwnersCannotDisableTurrets(helper: GameTestHelper) {
        val pos = BlockPos(7, 1, 7)
        helper.setBlock(pos, block("laser_turret"))
        val turret = helper.getBlockEntity<LaserTurret>(pos)
        turret.owner = java.util.UUID.randomUUID()
        val player = host.bisquit.space.admin.test.AdminGameTests.mockPlayer(helper)
        val menu = host.bisquit.space.beam.BeamMachines.TURRET_MENU.open(1, player.inventory, turret)
        player.containerMenu = menu
        helper.assertFalse(menu.clickMenuButton(player, 0), "An intruder must not disable an owned turret")
        helper.assertFalse(turret.disabled, "The turret must remain enabled")
        turret.owner = player.uuid
        helper.assertTrue(menu.clickMenuButton(player, 0) && turret.disabled, "The owner must still be able to disable it")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun turretPacketsRejectUnknownEntitiesAndStaleMenus(helper: GameTestHelper) {
        val pos = BlockPos(7, 1, 7)
        helper.setBlock(pos, block("laser_turret"))
        val turret = helper.getBlockEntity<LaserTurret>(pos)
        val player = host.bisquit.space.admin.test.AdminGameTests.mockPlayer(helper)
        turret.owner = player.uuid
        val menu = host.bisquit.space.beam.BeamMachines.TURRET_MENU.open(1, player.inventory, turret)
        player.containerMenu = menu
        host.bisquit.space.machine.test.MachineGameTests.deliverPacket(player,
            host.bisquit.space.beam.BeamActionPayload(turret.blockPos, host.bisquit.space.beam.BeamAction.ENTITY, "bisquitspace:nonexistent_attacker_entity"))
        helper.assertTrue(turret.entities.isEmpty(), "Unknown entity ids must not enter saved target lists")
        repeat(256) { turret.players.add("Target$it") }
        host.bisquit.space.machine.test.MachineGameTests.deliverPacket(player,
            host.bisquit.space.beam.BeamActionPayload(turret.blockPos, host.bisquit.space.beam.BeamAction.PLAYER, "OneMoreTarget"))
        helper.assertTrue(turret.players.size == 256 && "OneMoreTarget" !in turret.players, "Packets must not grow target lists beyond their bound")
        helper.setBlock(pos, Blocks.AIR)
        val before = turret.targetMeteors
        host.bisquit.space.machine.test.MachineGameTests.deliverPacket(player,
            host.bisquit.space.beam.BeamActionPayload(turret.blockPos, host.bisquit.space.beam.BeamAction.METEORS, ""))
        helper.assertTrue(turret.targetMeteors == before, "A stale menu must not mutate its removed turret")
        helper.succeed()
    }

    private fun block(id: String) = BuiltInRegistries.BLOCK.get(BisquitSpace.id(id))

    private fun beamCircuit(helper: GameTestHelper): EnergyStorageBlockEntity {
        helper.setBlock(BlockPos(2, 2, 3), block("energy_storage_module"))
        helper.setBlock(BlockPos(12, 2, 3), block("energy_storage_module"))
        helper.setBlock(BlockPos(3, 2, 3), block("beam_receiver").defaultBlockState().setValue(BeamNodeBlock.ATTACHED, Direction.WEST))
        helper.setBlock(BlockPos(7, 2, 3), block("beam_reflector"))
        helper.setBlock(BlockPos(11, 2, 3), block("beam_receiver").defaultBlockState().setValue(BeamNodeBlock.ATTACHED, Direction.EAST))
        val source = helper.getBlockEntity<EnergyStorageBlockEntity>(BlockPos(2, 2, 3))
        source.energy.stored = source.energy.capacity
        val sending = helper.getBlockEntity<BeamNode>(BlockPos(3, 2, 3))
        val reflector = helper.getBlockEntity<BeamNode>(BlockPos(7, 2, 3))
        val receiving = helper.getBlockEntity<BeamNode>(BlockPos(11, 2, 3))
        helper.assertTrue(sending.aimAt(reflector.blockPos) && reflector.aimAt(receiving.blockPos), "the three beam nodes must form a chain")
        helper.assertTrue(sending.mode == ReceiverMode.EXTRACT.ordinal && receiving.mode == ReceiverMode.RECEIVE.ordinal, "receiver modes must follow machine sides")
        return helper.getBlockEntity(BlockPos(12, 2, 3))
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 200)
    @JvmStatic
    fun beamTransfersThroughReflectorAndOpaqueBlocks(helper: GameTestHelper) {
        val destination = beamCircuit(helper)
        var blockedEnergy = 0
        helper.startSequence().thenWaitUntil {
            helper.assertTrue(destination.energy.stored > 0, "the receiving storage must get power through the reflector")
        }.thenExecute {
            helper.setBlock(BlockPos(5, 2, 3), Blocks.STONE)
            blockedEnergy = destination.energy.stored
        }.thenExecuteAfter(20) {
            helper.assertTrue(destination.energy.stored > blockedEnergy, "Legacy wireless beams must pass through opaque blocks")
            helper.setBlock(BlockPos(5, 2, 3), Blocks.AIR)
        }.thenWaitUntil {
            helper.assertTrue(destination.energy.stored > blockedEnergy, "removing the obstruction must resume transfer")
        }.thenSucceed()
    }

    @GameTest(template = CoreGameTests.EMPTY, skyAccess = true)
    @JvmStatic
    fun beamDiscoveryConnectsAcrossVerticalChunkSections(helper: GameTestHelper) {
        helper.setBlock(BlockPos(5, 2, 5), block("beam_reflector"))
        helper.setBlock(BlockPos(5, 18, 5), block("beam_reflector"))
        val lower = helper.getBlockEntity<BeamNode>(BlockPos(5, 2, 5))
        val upper = helper.getBlockEntity<BeamNode>(BlockPos(5, 18, 5))
        helper.assertTrue(lower.aimAt(upper.blockPos) && upper.aimAt(lower.blockPos), "Signed legacy discovery must connect vertically separated nodes in the scanned chunks")
        helper.assertFalse(BeamNode.inRange(BlockPos.ZERO, BlockPos(64, 0, 0)), "Nodes outside the scanned chunks must remain out of range")
        helper.succeed()
    }

    private fun freeAddress(helper: GameTestHelper, first: Int): Int {
        val book = TelepadAddresses.of(helper.level)
        var address = first
        while (book[address] != null) address++
        return address
    }

    private fun pad(helper: GameTestHelper, pos: BlockPos, firstAddress: Int): Telepad {
        helper.setBlock(pos, block("short_range_telepad"))
        val address = freeAddress(helper, firstAddress)
        return helper.getBlockEntity<Telepad>(pos).also {
            it.energy.stored = it.energy.capacity
            helper.assertTrue(it.claimAddress(address), "the pad must claim its address")
        }
    }

    private fun player(helper: GameTestHelper, pos: BlockPos): Player {
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        player.setNoGravity(true)
        player.setPos(Vec3.atBottomCenterOf(helper.absolutePos(pos)).add(0.0, 0.45, 0.0))
        helper.level.addFreshEntity(player)
        return player
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 260)
    @JvmStatic
    fun unaddressedTelepadMovesAPlayerAndChargesBothPads(helper: GameTestHelper) {
        val source = pad(helper, BlockPos(4, 2, 4), 31001)
        val destination = pad(helper, BlockPos(11, 2, 11), 31002)
        source.selectDestination(destination.address)
        source.claimAddress(-1)
        val player = player(helper, BlockPos(4, 2, 4))
        var previousSource = source.energy.stored
        var previousDestination = destination.energy.stored
        helper.onEachTick {
            if (player.position().distanceToSqr(Vec3.atBottomCenterOf(destination.blockPos)) < 1.0) {
                helper.assertTrue(previousSource - source.energy.stored >= Telepad.COST, "sending must consume the teleport cost")
                helper.assertTrue(previousDestination - destination.energy.stored >= Telepad.COST, "receiving must consume the teleport cost")
                player.discard()
                helper.succeed()
            }
            previousSource = source.energy.stored
            previousDestination = destination.energy.stored
        }
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 240)
    @JvmStatic
    fun missingTargetCannotTeleport(helper: GameTestHelper) {
        val source = pad(helper, BlockPos(4, 2, 4), 31003)
        source.selectDestination(freeAddress(helper, 31999))
        val player = player(helper, BlockPos(4, 2, 4))
        helper.runAfterDelay(180) {
            helper.assertTrue(player.position().distanceToSqr(Vec3.atBottomCenterOf(source.blockPos)) < 1.0, "a missing destination must leave the player on the pad")
            helper.assertTrue(source.teleportTime == 0, "a missing destination must not charge a teleport")
            player.discard()
            helper.succeed()
        }
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun telepadAddressesAreUniqueAndSaved(helper: GameTestHelper) {
        val first = pad(helper, BlockPos(4, 2, 4), 31004)
        val address = first.address
        helper.setBlock(BlockPos(11, 2, 11), block("short_range_telepad"))
        val second = helper.getBlockEntity<Telepad>(BlockPos(11, 2, 11))
        helper.assertTrue(!second.claimAddress(first.address), "two pads must not claim the same address")
        helper.assertTrue(TelepadAddresses.of(helper.level)[first.address]?.pos == first.blockPos, "duplicate claims must preserve the first owner")
        val book = TelepadAddresses.of(helper.level)
        val restored = TelepadAddresses.FACTORY.deserializer().apply(book.save(CompoundTag(), helper.level.registryAccess()), helper.level.registryAccess())
        helper.assertTrue(restored[address] == book[address], "addresses and enabled state must survive saved-data serialization")
        helper.level.destroyBlock(first.blockPos, false)
        helper.assertTrue(second.claimAddress(address), "breaking a pad must free its address")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun telepadAddressCannotBeClaimedByAnotherDimension(helper: GameTestHelper) {
        val book = TelepadAddresses()
        val pos = BlockPos(4, 2, 4)
        val first = net.minecraft.world.level.Level.OVERWORLD.location()
        val second = net.minecraft.world.level.Level.NETHER.location()
        helper.assertTrue(book.claim(42, pos, true, first), "The first dimension must claim the address")
        helper.assertFalse(book.claim(42, pos, true, second), "The same coordinates in another dimension must not reuse an address")
        book.remove(42, pos, second)
        helper.assertTrue(book[42]?.dimension == first, "Removing another dimension's pad must preserve the original address")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 160)
    @JvmStatic
    fun poweredTurretDamagesZombieAndIgnoresAllowedPlayer(helper: GameTestHelper) {
        helper.setBlock(BlockPos(4, 2, 4), block("laser_turret"))
        val turret = helper.getBlockEntity<LaserTurret>(BlockPos(4, 2, 4))
        turret.energy.stored = turret.energy.capacity
        val player = player(helper, BlockPos(5, 3, 5))
        turret.players += player.gameProfile.name
        val health = player.health
        val zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, BlockPos(9, 3, 4))
        zombie.setNoGravity(true)
        zombie.setInvulnerable(false)
        helper.setBlock(BlockPos(9, 6, 4), Blocks.STONE)
        val zombieHealth = zombie.health
        helper.assertTrue(!turret.shouldTarget(player), "an allowed player must never be selected")
        helper.succeedWhen {
            helper.assertTrue(zombie.health < zombieHealth, "the charged turret must damage its zombie target")
            helper.assertTrue(player.health == health, "an allowed player must remain unharmed")
            helper.assertTrue(turret.energy.stored <= turret.energy.capacity - LaserTurret.SHOT_COST, "a shot must consume power")
            player.discard()
        }
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 160)
    @JvmStatic
    fun turretTreatsOwnedPetsSeparatelyFromEntityLists(helper: GameTestHelper) {
        helper.setBlock(BlockPos(4, 2, 4), block("laser_turret"))
        val turret = helper.getBlockEntity<LaserTurret>(BlockPos(4, 2, 4))
        val owner = java.util.UUID.randomUUID()
        turret.owner = owner
        val wolf = helper.spawn(EntityType.WOLF, BlockPos(8, 2, 4))
        wolf.setTame(true, false)
        wolf.ownerUUID = owner
        helper.assertFalse(turret.shouldTarget(wolf), "The owner's pet must always be protected")
        wolf.ownerUUID = java.util.UUID.randomUUID()
        turret.entities += BuiltInRegistries.ENTITY_TYPE.getKey(EntityType.WOLF)
        helper.assertTrue(turret.shouldTarget(wolf), "A stranger's pet must bypass the entity allow list")
        turret.blacklistMode = true
        helper.assertFalse(turret.shouldTarget(wolf), "A stranger's pet must bypass the entity target list")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 160)
    @JvmStatic
    fun unpoweredTurretCannotFire(helper: GameTestHelper) {
        helper.setBlock(BlockPos(4, 2, 4), block("laser_turret"))
        val turret = helper.getBlockEntity<LaserTurret>(BlockPos(4, 2, 4))
        val zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, BlockPos(9, 3, 4))
        zombie.setNoGravity(true)
        helper.setBlock(BlockPos(9, 6, 4), Blocks.STONE)
        val health = zombie.health
        helper.runAfterDelay(100) {
            helper.assertTrue(zombie.health == health && turret.chargeLevel == 0, "an empty turret must neither charge nor damage its target")
            helper.succeed()
        }
    }
}
