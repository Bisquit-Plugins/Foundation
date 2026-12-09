package host.bisquit.foundation.player.test

import com.mojang.authlib.GameProfile
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.admin.test.AdminGameTests
import host.bisquit.foundation.content.core.blocks.CoreMachines
import host.bisquit.foundation.gsmachine.GsModification
import host.bisquit.foundation.player.GearInventory
import host.bisquit.foundation.player.GearInventorySlot
import host.bisquit.foundation.player.GearMenu
import host.bisquit.foundation.player.GearPayload
import host.bisquit.foundation.player.GearSlot
import host.bisquit.foundation.player.GlassPalette
import host.bisquit.foundation.player.PlayerFeature
import host.bisquit.foundation.player.PlayerGear
import host.bisquit.foundation.utility.PainterBlockEntity
import io.netty.buffer.Unpooled
import net.minecraft.core.BlockPos
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import host.bisquit.foundation.core.test.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.server.level.ClientInformation
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.component.CustomData
import net.minecraft.util.ProblemReporter
import net.minecraft.world.level.GameType
import net.minecraft.world.level.gamerules.GameRules
import net.minecraft.world.level.storage.TagValueInput
import net.minecraft.world.level.storage.TagValueOutput
import net.minecraft.world.entity.player.Player
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.attachment.AttachmentHolder
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent
import net.neoforged.neoforge.event.entity.player.PlayerEvent
import net.neoforged.neoforge.network.connection.ConnectionType
import java.util.UUID

object GearGameTests {
    @GameTest
    @JvmStatic
    fun glassPaletteStaysWithPlayerOutsidePainterRangeAndAcrossReloads(helper: GameTestHelper) {
        val pos = BlockPos(7, 2, 7)
        helper.setBlock(pos, CoreMachines.CHROMATIC_APPLICATOR.get())
        val painter = helper.getBlockEntity(pos, PainterBlockEntity::class.java)
        painter.onLoad()
        painter.glass = 0x123456
        painter.clearGlass = 0xABCDEF
        painter.strongGlass = 0x987654
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        player.snapTo(helper.absoluteVec(Vec3(7.5, 2.0, 7.5)))
        GlassPalette.update(player)
        val expected = GlassPalette(painter.glass, painter.clearGlass, painter.strongGlass)
        helper.assertTrue(player.getData(PlayerFeature.glassPalette) == expected, "The nearest painter must replace the player's palette")
        player.snapTo(helper.absoluteVec(Vec3(7.5, 130.0, 7.5)))
        GlassPalette.update(player)
        helper.assertTrue(player.getData(PlayerFeature.glassPalette) == expected, "Leaving painter range must preserve the last palette")
        val restored = reloaded(helper, player)
        helper.assertTrue(restored.getData(PlayerFeature.glassPalette) == expected, "The player's glass palette must survive a save and reload")
        val buffer = RegistryFriendlyByteBuf(Unpooled.buffer(), helper.level.registryAccess(), ConnectionType.OTHER)
        try {
            GlassPalette.STREAM_CODEC.encode(buffer, restored.getData(PlayerFeature.glassPalette))
            helper.assertTrue(GlassPalette.STREAM_CODEC.decode(buffer) == expected, "Attachment synchronization must preserve all three glass colors")
        } finally {
            buffer.release()
        }
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun gearSnapshotsDoNotExposeTelemetryLinks(helper: GameTestHelper) {
        val player = AdminGameTests.mockPlayer(helper)
        val gear = player.getData(PlayerFeature.gear)
        val privateData = CompoundTag().apply { putLong("TelemetryPosition", 123456L); putString("TelemetryDimension", "foundation:moon") }
        gear[GearSlot.FREQUENCY_MODULE] = stack("frequency_module").apply {
            set(DataComponents.CUSTOM_DATA, CustomData.of(privateData))
        }
        val buffer = RegistryFriendlyByteBuf(Unpooled.buffer(), helper.level.registryAccess(), ConnectionType.OTHER)
        try {
            GearPayload.CODEC.encode(buffer, GearPayload.of(player))
            val received = GearPayload.CODEC.decode(buffer).stacks[GearSlot.FREQUENCY_MODULE.ordinal]
            helper.assertTrue(received.`is`(gear[GearSlot.FREQUENCY_MODULE].item) &&
                !received.has(DataComponents.CUSTOM_DATA), "Tracking players need the visible gear, not its private telemetry coordinates")
            helper.assertTrue(gear[GearSlot.FREQUENCY_MODULE].get(DataComponents.CUSTOM_DATA)?.copyTag() == privateData,
                "Encoding must preserve the server's item and its link")
        } finally { buffer.release() }
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun maskSlotRules(helper: GameTestHelper) {
        val gear = GearInventory()
        val mask = stack("oxygen_mask")
        val maskSlot = GearInventorySlot(gear, GearSlot.MASK)
        val tankSlot = GearInventorySlot(gear, GearSlot.LEFT_TANK)
        helper.assertTrue(maskSlot.mayPlace(mask), "Mask must fit the mask slot")
        helper.assertTrue(!tankSlot.mayPlace(mask), "Mask must not fit a tank slot")
        helper.assertTrue(!gear.canPlaceItem(GearSlot.RIGHT_TANK.ordinal, mask), "Both tank slots must reject masks")
        maskSlot.safeInsert(mask.copyWithCount(2))
        helper.assertTrue(gear[GearSlot.MASK].count == 1, "Gear slots must hold only one item")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun attachmentSaveAndLoad(helper: GameTestHelper) {
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        val gear = player.getData(PlayerFeature.gear)
        gear[GearSlot.MASK] = stack("oxygen_mask")
        val tank = stack("heavy_oxygen_tank").apply { damageValue = 137 }
        gear[GearSlot.RIGHT_TANK] = tank
        val saved = save(helper, player)
        helper.assertTrue(saved.getCompoundOrEmpty(AttachmentHolder.ATTACHMENTS_NBT_KEY).contains("foundation:player_gear"),
            "The player save must contain the registered attachment")
        val restored = helper.makeMockPlayer(GameType.SURVIVAL)
        restored.load(TagValueInput.create(ProblemReporter.DISCARDING, helper.level.registryAccess(), saved))
        val loaded = restored.getData(PlayerFeature.gear)
        helper.assertTrue(ItemStack.matches(loaded[GearSlot.MASK], gear[GearSlot.MASK]), "Mask lost during attachment round trip")
        helper.assertTrue(ItemStack.matches(loaded[GearSlot.RIGHT_TANK], tank), "Tank components or slot lost during attachment round trip")
        helper.assertTrue(loaded[GearSlot.LEFT_TANK].isEmpty, "Empty slots must stay empty")
        loaded[GearSlot.RIGHT_TANK].damageValue = 200
        helper.assertTrue(tank.damageValue == 137, "Loaded stacks must not share their source inventory")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun deathAndEndReturn(helper: GameTestHelper) {
        val rules = helper.level.gameRules
        val previous = rules.get(GameRules.KEEP_INVENTORY)
        try {
            for (keep in listOf(false, true)) {
                rules.set(GameRules.KEEP_INVENTORY, keep, helper.level.server)
                val player = ServerPlayer(helper.level.server, helper.level,
                    GameProfile(UUID.randomUUID(), "gear-death-test"), ClientInformation.createDefault())
                val gear = player.getData(PlayerFeature.gear)
                gear[GearSlot.MASK] = stack("oxygen_mask")
                gear[GearSlot.LEFT_TANK] = stack("light_oxygen_tank")
                val drops = mutableListOf<ItemEntity>()
                NeoForge.EVENT_BUS.post(LivingDropsEvent(player, player.damageSources().generic(), drops, false))
                helper.assertTrue(drops.size == if (keep) 0 else 2, "Unexpected gear drops with keepInventory=$keep")
                helper.assertTrue(drops.all { helper.level.getEntity(it.uuid) == null }, "Death drops must stay in the event collection until it is accepted")
                helper.assertTrue(player.captureDrops() == null, "Death handling must restore drop capture")
                helper.assertTrue(gear.isEmpty == !keep, "Death must clear gear only when keepInventory is false")
                val respawned = helper.makeMockPlayer(GameType.SURVIVAL)
                NeoForge.EVENT_BUS.post(PlayerEvent.Clone(respawned, player, true))
                helper.assertTrue(respawned.getData(PlayerFeature.gear).isEmpty == !keep, "Respawn gear disagrees with keepInventory=$keep")
                if (keep) {
                    respawned.getData(PlayerFeature.gear).clearContent()
                    helper.assertTrue(!gear.isEmpty, "Respawn must copy the gear inventory")
                } else {
                    helper.assertTrue(drops.any { it.item.`is`(BuiltInRegistries.ITEM.getValue(Foundation.id("oxygen_mask"))) }, "Dropped mask is missing")
                }
            }
            rules.set(GameRules.KEEP_INVENTORY, false, helper.level.server)
            val original = helper.makeMockPlayer(GameType.SURVIVAL)
            original.getData(PlayerFeature.gear)[GearSlot.MASK] = stack("oxygen_mask")
            val returned = helper.makeMockPlayer(GameType.SURVIVAL)
            NeoForge.EVENT_BUS.post(PlayerEvent.Clone(returned, original, false))
            helper.assertTrue(!returned.getData(PlayerFeature.gear)[GearSlot.MASK].isEmpty, "End return must preserve gear without keepInventory")
            returned.getData(PlayerFeature.gear).clearContent()
            helper.assertTrue(!original.getData(PlayerFeature.gear).isEmpty, "End return must deep copy the attachment")
        } finally {
            rules.set(GameRules.KEEP_INVENTORY, previous, helper.level.server)
        }
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun shiftClickGear(helper: GameTestHelper) {
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        val gear = player.getData(PlayerFeature.gear)
        val menu = GearMenu(1, player.inventory, gear)
        player.inventory.setItem(9, stack("oxygen_mask").copyWithCount(3))
        menu.quickMoveStack(player, 0)
        helper.assertTrue(gear[GearSlot.MASK].count == 1 && player.inventory.getItem(9).count == 2,
            "Shift click must equip exactly one mask")
        helper.assertTrue(menu.quickMoveStack(player, 0).isEmpty && player.inventory.getItem(9).count == 2,
            "Shift-clicking gear with its slot occupied must leave the source stack in place")
        player.inventory.setItem(10, stack("light_oxygen_tank"))
        player.inventory.setItem(11, stack("heavy_oxygen_tank"))
        menu.quickMoveStack(player, 1)
        menu.quickMoveStack(player, 2)
        helper.assertTrue(!gear[GearSlot.LEFT_TANK].isEmpty && !gear[GearSlot.RIGHT_TANK].isEmpty, "Shift click must fill both tank slots")
        menu.quickMoveStack(player, 40 + GearSlot.MASK.ordinal)
        helper.assertTrue(gear[GearSlot.MASK].isEmpty && player.inventory.countItem(stack("oxygen_mask").item) == 3,
            "Shift click must return equipped items without duplication")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun installedTankModuleRechargesOnlyEquippedTanks(helper: GameTestHelper) {
        val player = ServerPlayer(helper.level.server, helper.level,
            GameProfile(UUID.randomUUID(), "tank-module-test"), ClientInformation.createDefault())
        player.setPos(Vec3.atCenterOf(helper.absolutePos(BlockPos(5, 2, 5))))
        val tank = stack("oxygen_tank_5").apply {
            damageValue = 100
            set(GsModification.MODULES.get(), listOf("epp"))
        }
        val ordinary = stack("oxygen_tank_6").apply { damageValue = 100 }
        val carried = tank.copy()
        val gear = PlayerGear.inventory(player)
        gear[GearSlot.LEFT_TANK] = tank
        gear[GearSlot.RIGHT_TANK] = ordinary
        player.inventory.add(carried)
        player.tickCount = 10
        PlayerGear.rechargeModules(player)
        helper.assertTrue(tank.damageValue == 100 - AdminConfig.oxygenRecharge.get(), "Installed EPP must replenish an equipped tank every ten ticks")
        helper.assertTrue(ordinary.damageValue == 100 && player.inventory.nonEquipmentItems.first { it.`is`(tank.item) }.damageValue == 100,
            "Ordinary and unequipped tanks must not recharge")
        helper.succeed()
    }

    private fun stack(id: String) = ItemStack(BuiltInRegistries.ITEM.getValue(Foundation.id(id)))

    private fun save(helper: GameTestHelper, player: Player) =
        TagValueOutput.createWithContext(ProblemReporter.DISCARDING, helper.level.registryAccess()).also(player::saveWithoutId).buildResult()

    /** A new mock player loaded from [player]'s save. */
    private fun reloaded(helper: GameTestHelper, player: Player) = helper.makeMockPlayer(GameType.SURVIVAL).apply {
        load(TagValueInput.create(ProblemReporter.DISCARDING, helper.level.registryAccess(), save(helper, player)))
    }
}
