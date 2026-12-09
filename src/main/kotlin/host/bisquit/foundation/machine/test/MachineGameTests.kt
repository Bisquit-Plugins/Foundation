package host.bisquit.foundation.machine.test

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.admin.test.AdminGameTests
import host.bisquit.foundation.content.core.blocks.CoreMachines
import host.bisquit.foundation.content.core.items.CoreItems
import host.bisquit.foundation.core.test.CoreGameTests
import host.bisquit.foundation.machine.compressor.CompressorBlockEntity
import host.bisquit.foundation.machine.compressor.ElectricCompressorBlockEntity
import host.bisquit.foundation.machine.furnace.ElectricFurnaceBlockEntity
import host.bisquit.foundation.machine.furnace.Furnaces
import host.bisquit.foundation.machine.storage.EnergyStorageBlockEntity
import host.bisquit.foundation.machine.storage.EnergyStorageMachines
import host.bisquit.foundation.oxygen.OxygenDistributor
import host.bisquit.foundation.machine.MachineBlockEntity
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.nbt.CompoundTag
import net.minecraft.world.level.block.EntityBlock
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.network.ConnectionProtocol
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.InteractionHand
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.ExperienceOrb
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.GameType
import net.minecraft.world.level.block.Block
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.common.util.FakePlayer
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate
import net.neoforged.neoforge.network.registration.ChannelAttributes
import net.neoforged.neoforge.network.registration.NetworkChannel
import net.neoforged.neoforge.network.registration.NetworkPayloadSetup
import net.neoforged.neoforge.network.registration.NetworkRegistry
import com.mojang.authlib.GameProfile
import java.util.UUID

@GameTestHolder(Foundation.ID)
@PrefixGameTestTemplate(false)
object MachineGameTests {
    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun worldUpdatesExcludeInventoryAndEnergy(helper: GameTestHelper) {
        helper.setBlock(ORIGIN, CoreMachines.ELECTRIC_FURNACE.get())
        val furnace = helper.getBlockEntity<ElectricFurnaceBlockEntity>(ORIGIN)
        helper.assertTrue(furnace.getUpdateTag(helper.level.registryAccess()).isEmpty, "The furnace renders entirely from its block state")
        helper.assertTrue(furnace.updatePacketIfChanged() == null, "An unchanged machine must not resend its state")
        furnace.inventory[1] = ItemStack(Items.RAW_IRON, 2)
        helper.assertTrue(furnace.updatePacketIfChanged() == null, "Recipe input belongs to the menu")
        furnace.inventory[1].shrink(1)
        helper.assertTrue(furnace.updatePacketIfChanged() == null, "In-place inventory edits belong to the menu")
        furnace.energy.stored = 100
        helper.assertTrue(furnace.updatePacketIfChanged() == null, "Energy belongs to the menu")
        helper.assertTrue(furnace.updatePacketIfChanged() == null, "The new state must only be sent once")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun bubbleUpdatesContainOnlyChangedRenderState(helper: GameTestHelper) {
        helper.setBlock(ORIGIN, CoreMachines.OXYGEN_DISTRIBUTOR.get())
        val machine = helper.getBlockEntity<OxygenDistributor>(ORIGIN)
        machine.inventory[0] = ItemStack(Items.DIAMOND, 3)
        for (radius in listOf(1f, 2f)) {
            machine.radius = radius
            val tag = machine.getUpdatePacket()?.tag
            helper.assertTrue(tag?.getFloat("radius") == radius && tag.getBoolean("bubbleVisible"), "The bubble must include radius and visibility")
            helper.assertTrue(tag?.allKeys == setOf("radius", "bubbleVisible"), "Slots, oxygen and energy must stay on the server")
            machine.inventory[0].shrink(1)
            machine.energy.stored += 100
            helper.assertTrue(machine.getUpdatePacket() == null, "Only a changed visual payload must be sent")
        }
        machine.handleUpdateTag(CompoundTag().apply { putFloat("radius", 3f) }, helper.level.registryAccess())
        helper.assertTrue(machine.inventory[0].count == 1, "A visual update must preserve slots synchronized by an open menu")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY) @JvmStatic
    fun powerRenderTags(helper: GameTestHelper) = verifyRenderTags(helper, "PowerBlockEntity", emptySet(),
        setOf("currentAngle", "targetAngle", "bladeAngle", "windBoost", "fan", "raining", "showArea"))

    @GameTest(template = CoreGameTests.EMPTY) @JvmStatic
    fun terraformerRenderTags(helper: GameTestHelper) = verifyRenderTags(helper, "Terraformer", setOf("radius", "bubbleVisible"))

    @GameTest(template = CoreGameTests.EMPTY) @JvmStatic
    fun collectorRenderTags(helper: GameTestHelper) = verifyRenderTags(helper, "OxygenCollector", setOf("areaVisible"))

    @GameTest(template = CoreGameTests.EMPTY) @JvmStatic
    fun areaRenderTags(helper: GameTestHelper) = verifyRenderTags(helper, "AreaBlockEntity", setOf("bubbleSize", "visible"), setOf("active", "radius"))

    @GameTest(template = CoreGameTests.EMPTY) @JvmStatic
    fun telepadRenderTags(helper: GameTestHelper) = verifyRenderTags(helper, "Telepad", setOf("addressValid", "targetStatus", "teleportTime", "HasTeleportEnergy"))

    @GameTest(template = CoreGameTests.EMPTY) @JvmStatic
    fun turretRenderTags(helper: GameTestHelper) = verifyRenderTags(helper, "LaserTurret", setOf("targetId", "chargeLevel", "shotTicks", "shotX", "shotY", "shotZ"))

    @GameTest(template = CoreGameTests.EMPTY) @JvmStatic
    fun beamRenderTags(helper: GameTestHelper) = verifyRenderTags(helper, "BeamNode", setOf("active", "mode"), setOf("Target"))

    @GameTest(template = CoreGameTests.EMPTY) @JvmStatic
    fun hydroponicRenderTags(helper: GameTestHelper) {
        verifyRenderTags(helper, "HydroponicBaseBlockEntity", emptySet(), finish = false)
        verifyRenderTags(helper, "HydroponicFarmBlockEntity", setOf("crop", "progress"))
    }

    @GameTest(template = CoreGameTests.EMPTY) @JvmStatic
    fun gasRenderTags(helper: GameTestHelper) {
        verifyRenderTags(helper, "GasCollectorBlockEntity", setOf("active", "visible", "RenderRadius"), finish = false)
        verifyRenderTags(helper, "GasBurnerBlockEntity", setOf("active"))
    }

    @GameTest(template = CoreGameTests.EMPTY) @JvmStatic
    fun painterRenderTags(helper: GameTestHelper) = verifyRenderTags(helper, "PainterBlockEntity", setOf("glass", "clearGlass", "strongGlass"))

    @GameTest(template = CoreGameTests.EMPTY) @JvmStatic
    fun utilityRenderTags(helper: GameTestHelper) {
        verifyRenderTags(helper, "ArcLampBlockEntity", setOf("Rotation"), finish = false)
        verifyRenderTags(helper, "EmergencyPostBlockEntity", setOf("Open"), finish = false)
        verifyRenderTags(helper, "PlatformBlockEntity", setOf("Moving", "MovingY", "Lit", "Error"), finish = false)
        verifyRenderTags(helper, "MagneticCraftingBlockEntity", emptySet(), finish = false)
        verifyRenderTags(helper, "TelemetryBlockEntity", emptySet(), finish = false)
        verifyRenderTags(helper, "CryogenicBlockEntity", emptySet())
    }

    @GameTest(template = CoreGameTests.EMPTY) @JvmStatic
    fun minerAndAirlockRenderTags(helper: GameTestHelper) {
        verifyRenderTags(helper, "MinerBase", emptySet(), finish = false)
        verifyRenderTags(helper, "AirLockController", emptySet())
    }

    @GameTest(template = CoreGameTests.EMPTY) @JvmStatic
    fun displayAndStorageRenderTags(helper: GameTestHelper) {
        verifyRenderTags(helper, "DisplayBlockEntity", setOf("Channel", "Connections"), finish = false)
        verifyRenderTags(helper, "FluidTankBlockEntity", setOf("Fluid"))
    }

    @GameTest(template = CoreGameTests.EMPTY) @JvmStatic
    fun fixtureAndPartRenderTags(helper: GameTestHelper) {
        verifyRenderTags(helper, "LightingPanelEntity", setOf("Base", "Color"), finish = false)
        verifyRenderTags(helper, "MeteorBlockEntity", setOf("Heat"), finish = false)
        verifyRenderTags(helper, "PowerPartBlockEntity", emptySet(), setOf("Main", "MainBlock"))
    }

    private fun verifyRenderTags(helper: GameTestHelper, family: String, required: Set<String>, optional: Set<String> = emptySet(),
        allowEmpty: Boolean = false, finish: Boolean = true) {
        var found = 0
        for (block in BuiltInRegistries.BLOCK) {
            if (BuiltInRegistries.BLOCK.getKey(block).namespace != Foundation.ID) continue
            val entity = (block as? EntityBlock)?.newBlockEntity(helper.absolutePos(ORIGIN), block.defaultBlockState()) ?: continue
            if (entity.javaClass.simpleName != family) continue
            found++
            entity.setLevel(helper.level)
            val inventory = (entity as? MachineBlockEntity)?.inventory
            if (inventory != null && inventory.slots > 0) inventory[0] = ItemStack(Items.DIAMOND, 7)
            val tag = entity.getUpdateTag(helper.level.registryAccess())
            helper.assertTrue((allowEmpty && tag.isEmpty || tag.allKeys.containsAll(required)) && tag.allKeys.all { it in required || it in optional },
                "$family must synchronize only its rendered state: ${tag.allKeys}")
            helper.assertTrue(!tag.contains("Items"), "$family must keep its inventory out of chunk updates")
        }
        helper.assertTrue(found > 0, "$family must be registered")
        if (finish) helper.succeed()
    }

    internal fun deliverPacket(player: ServerPlayer, payload: CustomPacketPayload) {
        val id = payload.type().id()
        ChannelAttributes.setPayloadSetup(player.connection.connection,
            NetworkPayloadSetup(mapOf(ConnectionProtocol.PLAY to
                mapOf(id to NetworkChannel(id, "1")))))
        NetworkRegistry.handleModdedPayload(player.connection,
            ServerboundCustomPayloadPacket(payload))
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun forgedMachineButtonsAndIndexesDoNothing(helper: GameTestHelper) {
        helper.setBlock(ORIGIN, CoreMachines.ELECTRIC_FURNACE.get())
        val furnace = helper.getBlockEntity<ElectricFurnaceBlockEntity>(ORIGIN)
        val player = AdminGameTests.mockPlayer(helper)
        val menu = Furnaces.ELECTRIC_FURNACE_MENU.open(1, player.inventory, furnace)
        furnace.inventory[1] = ItemStack(Items.RAW_IRON, 3)
        helper.assertFalse(menu.clickMenuButton(player, 0), "An unopened menu must reject buttons")
        player.containerMenu = menu
        player.moveTo(helper.absoluteVec(Vec3(14.5, 2.0, 14.5)))
        helper.assertFalse(menu.clickMenuButton(player, 0), "A distant menu must reject buttons")
        helper.assertTrue(menu.quickMoveStack(player, -1).isEmpty && menu.quickMoveStack(player, Int.MAX_VALUE).isEmpty,
            "Invalid slot indexes must return empty")
        helper.assertTrue(!furnace.disabled && furnace.inventory[1].count == 3, "Forged input must preserve the machine and items")
        player.moveTo(helper.absoluteVec(Vec3(1.5, 2.0, 1.5)))
        helper.assertTrue(menu.clickMenuButton(player, 0) && furnace.disabled, "A valid button must still work")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun storageShiftClickDrainsChargedBatteries(helper: GameTestHelper) {
        helper.setBlock(ORIGIN, CoreMachines.ENERGY_STORAGE_MODULE.get())
        val storage = helper.getBlockEntity<EnergyStorageBlockEntity>(ORIGIN)
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        val battery = ItemStack(CoreItems.BATTERY.get())
        requireNotNull(battery.getCapability(Capabilities.EnergyStorage.ITEM)).receiveEnergy(100, false)
        player.inventory.setItem(9, battery)
        val menu = EnergyStorageMachines.MENU.open(0, player.inventory, storage)
        menu.quickMoveStack(player, 2)
        helper.assertTrue(storage.inventory[0].isEmpty && !storage.inventory[1].isEmpty, "Charged batteries must shift-click into the discharge slot")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun electricCompressorRejectsMismatchedOutput(helper: GameTestHelper) {
        helper.setBlock(ORIGIN, CoreMachines.ELECTRIC_COMPRESSOR.get())
        val compressor = helper.getBlockEntity<ElectricCompressorBlockEntity>(ORIGIN)
        compressor.energy.stored = compressor.energy.capacity
        compressor.inventory[3] = ItemStack(Items.IRON_INGOT, 2)
        compressor.inventory[7] = ItemStack(Items.IRON_INGOT, 2)
        compressor.inventory[1] = ItemStack(Items.DIRT)
        compressor.progress = compressor.processTime - 1
        compressor.serverTick()
        helper.assertTrue(compressor.progress == 0 && compressor.inventory[2].isEmpty && compressor.inventory[3].count == 2,
            "A mismatched stack in either output must block the electric compressor")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun sneakWrenchMovesPowerSideAndSavesIt(helper: GameTestHelper) {
        helper.setBlock(ORIGIN, CoreMachines.ELECTRIC_FURNACE.get())
        val furnace = helper.getBlockEntity<ElectricFurnaceBlockEntity>(ORIGIN)
        val oldSide = requireNotNull(furnace.powerInputFace).of(furnace.facing)
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        player.isShiftKeyDown = true
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack(CoreItems.STANDARD_WRENCH.get()))
        helper.useBlock(ORIGIN, player)
        val newSide = requireNotNull(furnace.powerInputFace).of(furnace.facing)
        helper.assertTrue(newSide != oldSide && furnace.energyFor(oldSide) == null && furnace.energyFor(newSide)?.canReceive() == true,
            "Sneak wrench must move the input capability")
        val saved = furnace.saveWithoutMetadata(helper.level.registryAccess())
        val restored = ElectricFurnaceBlockEntity(furnace.blockPos, furnace.blockState, arc = false)
        restored.loadWithComponents(saved, helper.level.registryAccess())
        helper.assertTrue(restored.powerInputFace == furnace.powerInputFace && restored.energyFor(newSide)?.canReceive() == true,
            "Power input must survive save and load")
        helper.setBlock(BlockPos(4, 1, 0), CoreMachines.ENERGY_STORAGE_MODULE.get())
        val storage = helper.getBlockEntity<EnergyStorageBlockEntity>(BlockPos(4, 1, 0))
        val original = storage.powerInputFace to storage.powerOutputFace
        val configurations = mutableSetOf(original)
        repeat(5) { storage.cyclePowerSides(); configurations += storage.powerInputFace to storage.powerOutputFace }
        helper.assertTrue(configurations.size == 6 && configurations.none { it.first == it.second },
            "Storage cycles all six distinct horizontal input/output pairs")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun takingFurnaceOutputAwardsSmeltingExperience(helper: GameTestHelper) {
        val player = FakePlayer(helper.level, GameProfile(UUID.randomUUID(), "furnace-test"))
        player.moveTo(helper.absoluteVec(Vec3(8.0, 2.0, 8.0)))
        for ((index, block) in listOf(CoreMachines.ELECTRIC_FURNACE.get(), CoreMachines.ELECTRIC_ARC_FURNACE.get()).withIndex()) {
            player.moveTo(helper.absoluteVec(Vec3(4.0 + index * 7, 2.0, 8.0)))
            val furnace = helper.poweredFurnace(BlockPos(index * 2, 1, 0), block)
            furnace.inventory[1] = ItemStack(Items.RAW_GOLD)
            furnace.progress = furnace.processTime - 1
            furnace.serverTick()
            helper.assertTrue(furnace.inventory[2].`is`(Items.GOLD_INGOT), "Furnace must smelt before awarding experience")
            val saved = furnace.saveWithoutMetadata(helper.level.registryAccess())
            furnace.loadWithComponents(saved, helper.level.registryAccess())
            val menu = (if (furnace.arc) Furnaces.ARC_FURNACE_MENU else Furnaces.ELECTRIC_FURNACE_MENU).open(0, player.inventory, furnace)
            if (furnace.arc) menu.quickMoveStack(player, 2)
            else menu.getSlot(2).let { it.onTake(player, it.remove(64)) }
            val orbs = helper.level.getEntitiesOfClass(ExperienceOrb::class.java, player.boundingBox.inflate(2.0))
            helper.assertTrue(orbs.sumOf { it.value } == 1, "Taking output must award one experience per smelting recipe")
        }
        helper.succeed()
    }

    private val ORIGIN = BlockPos(0, 1, 0)

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 200)
    @JvmStatic
    fun electricFurnacesSmeltOnPower(helper: GameTestHelper) {
        val furnace = helper.poweredFurnace(ORIGIN, CoreMachines.ELECTRIC_FURNACE.get())
        val arc = helper.poweredFurnace(BlockPos(2, 1, 0), CoreMachines.ELECTRIC_ARC_FURNACE.get())
        helper.succeedWhen {
            helper.assertTrue(furnace.inventory[2].`is`(Items.IRON_INGOT), "the electric furnace should smelt raw iron")
            helper.assertTrue(arc.inventory[2].`is`(Items.IRON_INGOT) && arc.inventory[2].count == 2, "the arc furnace should double raw iron")
            val used = furnace.energy.capacity - furnace.energy.stored
            helper.assertTrue(used >= 100 * furnace.energyUsage, "smelting should use power, used $used")
        }
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 300)
    @JvmStatic
    fun compressorCompressesIron(helper: GameTestHelper) {
        helper.setBlock(ORIGIN, CoreMachines.COMPRESSOR.get())
        val compressor = helper.getBlockEntity<CompressorBlockEntity>(ORIGIN)
        compressor.inventory[0] = ItemStack(Items.COAL)
        compressor.inventory[2] = ItemStack(Items.IRON_INGOT)
        compressor.inventory[6] = ItemStack(Items.IRON_INGOT)
        helper.succeedWhen {
            helper.assertTrue(compressor.inventory[1].`is`(CoreItems.COMPRESSED_IRON.get()), "two iron ingots should compress into compressed iron")
            helper.assertTrue(compressor.inventory[2].isEmpty && compressor.inventory[6].isEmpty, "the ingots should be used up")
        }
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun compressorAutomationBalancesIngredientsAndUsesBottomForOutput(helper: GameTestHelper) {
        helper.setBlock(ORIGIN, CoreMachines.COMPRESSOR.get())
        val compressor = helper.getBlockEntity<CompressorBlockEntity>(ORIGIN)
        compressor.inventory[2] = ItemStack(Items.IRON_INGOT, 5)
        compressor.inventory[6] = ItemStack(Items.IRON_INGOT)
        val input = requireNotNull(compressor.itemsFor(Direction.UP))
        val target = (0 until input.slots).first { input.getStackInSlot(it).`is`(Items.IRON_INGOT) }
        input.insertItem(target, ItemStack(Items.IRON_INGOT), false)
        helper.assertTrue(compressor.inventory[2].count == 5 && compressor.inventory[6].count == 2,
            "Automation must top up the least-filled matching ingredient")
        val output = requireNotNull(compressor.itemsFor(Direction.DOWN))
        helper.assertTrue(output.slots == 1 && output.insertItem(0, ItemStack(Items.COAL), false).count == 1,
            "The bottom must expose only the output")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun outsideChangesMarkTheChunkAndRecipesFollowTheInput(helper: GameTestHelper) {
        helper.setBlock(ORIGIN, CoreMachines.ELECTRIC_FURNACE.get())
        val furnace = helper.getBlockEntity<ElectricFurnaceBlockEntity>(ORIGIN)
        val chunk = helper.level.getChunkAt(furnace.blockPos)
        chunk.isUnsaved = false
        furnace.energy.receiveEnergy(100, false)
        helper.assertTrue(chunk.isUnsaved, "Energy received outside the machine's tick must mark its chunk")
        val input = requireNotNull(furnace.itemsFor(Direction.UP))
        helper.assertTrue(input.isItemValid(1, ItemStack(Items.RAW_IRON)) && !input.isItemValid(1, ItemStack(Items.DIRT)) &&
            input.isItemValid(1, ItemStack(Items.RAW_GOLD)), "Automation must follow each offered item's smelting recipe")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun brokenMachineDropsContents(helper: GameTestHelper) {
        val furnace = helper.poweredFurnace(ORIGIN, CoreMachines.ELECTRIC_FURNACE.get())
        furnace.inventory[0] = ItemStack(CoreItems.BATTERY.get())
        helper.destroyBlock(ORIGIN)
        helper.assertItemEntityPresent(Items.RAW_IRON, ORIGIN, 2.0)
        helper.assertItemEntityPresent(CoreItems.BATTERY.get(), ORIGIN, 2.0)
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun shiftClickFollowsSlotRules(helper: GameTestHelper) {
        helper.setBlock(ORIGIN, CoreMachines.ELECTRIC_FURNACE.get())
        val furnace = helper.getBlockEntity<ElectricFurnaceBlockEntity>(ORIGIN)
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        player.inventory.setItem(9, ItemStack(CoreItems.BATTERY.get()))
        player.inventory.setItem(10, ItemStack(Items.RAW_IRON, 3))
        player.inventory.setItem(11, ItemStack(Items.STICK))
        val menu = Furnaces.ELECTRIC_FURNACE_MENU.open(0, player.inventory, furnace)
        // Machine slots are 0 to 2, the player's main inventory starts at 3.
        for (slot in 3..5) menu.quickMoveStack(player, slot)
        helper.assertTrue(furnace.inventory[0].`is`(CoreItems.BATTERY.get()), "a battery should go to the battery slot")
        helper.assertTrue(furnace.inventory[1].`is`(Items.RAW_IRON) && furnace.inventory[1].count == 3, "smeltables should go to the input")
        helper.assertTrue(furnace.inventory[2].isEmpty, "nothing should be moved into the output")
        helper.assertTrue(player.inventory.getItem(0).`is`(Items.STICK), "items the machine rejects should move to the hotbar")
        menu.quickMoveStack(player, 1)
        helper.assertTrue(furnace.inventory[1].isEmpty && player.inventory.countItem(Items.RAW_IRON) == 3, "machine items should move back to the player")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun shiftClickOntoAMachineStackMarksItChanged(helper: GameTestHelper) {
        helper.setBlock(ORIGIN, CoreMachines.ELECTRIC_FURNACE.get())
        val furnace = helper.getBlockEntity<ElectricFurnaceBlockEntity>(ORIGIN)
        furnace.inventory[1] = ItemStack(Items.RAW_IRON)
        val chunk = helper.level.getChunkAt(furnace.blockPos)
        chunk.isUnsaved = false
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        player.inventory.setItem(9, ItemStack(Items.RAW_IRON, 3))
        Furnaces.ELECTRIC_FURNACE_MENU.open(0, player.inventory, furnace).quickMoveStack(player, 3)
        helper.assertTrue(furnace.inventory[1].count == 4 && chunk.isUnsaved, "Merging into a machine stack must mark the machine to be saved")
        helper.succeed()
    }

    private fun GameTestHelper.poweredFurnace(pos: BlockPos, block: Block): ElectricFurnaceBlockEntity {
        setBlock(pos, block)
        return getBlockEntity<ElectricFurnaceBlockEntity>(pos).apply {
            energy.stored = energy.capacity
            inventory[1] = ItemStack(Items.RAW_IRON)
        }
    }
}
