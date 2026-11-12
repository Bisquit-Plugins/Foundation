package host.bisquit.foundation.tool.test

import com.mojang.authlib.GameProfile
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.test.CoreGameTests
import host.bisquit.foundation.energy.EnergyFeature
import host.bisquit.foundation.energy.gj
import host.bisquit.foundation.space.CelestialBodies
import host.bisquit.foundation.space.celestialBodies
import host.bisquit.foundation.tool.ChecklistState
import host.bisquit.foundation.tool.Footprint
import host.bisquit.foundation.tool.Footprints
import host.bisquit.foundation.tool.VolcanicPickaxeItem
import host.bisquit.foundation.tool.checklistState
import host.bisquit.foundation.tool.dungeonDirection
import host.bisquit.foundation.tool.finderRegion
import host.bisquit.foundation.tool.saveChecklist
import host.bisquit.foundation.tool.soundVolume
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.nbt.CompoundTag
import net.minecraft.world.InteractionHand
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.context.UseOnContext
import net.minecraft.world.item.enchantment.Enchantments
import net.minecraft.world.level.ChunkPos
import net.minecraft.world.level.GameType
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.common.util.FakePlayerFactory
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate
import java.util.UUID
import kotlin.math.abs

@GameTestHolder(Foundation.ID)
@PrefixGameTestTemplate(false)
object ToolGameTests {
    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun finderCacheFollowsStructureSpacing(helper: GameTestHelper) {
        val spacing = 44
        helper.assertTrue(finderRegion(BlockPos(0, 0, 0), spacing) == finderRegion(BlockPos(703, 200, 703), spacing),
            "Crossing chunks inside a placement region must retain the same search candidates")
        helper.assertTrue(finderRegion(BlockPos(703, 0, 0), spacing) != finderRegion(BlockPos(704, 0, 0), spacing),
            "Crossing the structure spacing must invalidate the target")
        helper.assertTrue(finderRegion(BlockPos(-704, 0, -704), spacing) == finderRegion(BlockPos(-1, 0, -1), spacing),
            "Negative coordinates must use the placement's floor division")
        helper.assertTrue(finderRegion(BlockPos(-705, 0, 0), spacing) != finderRegion(BlockPos(-704, 0, 0), spacing),
            "Negative placement boundaries must invalidate the target")
        helper.succeed()
    }

    private fun stack(id: String) = ItemStack(BuiltInRegistries.ITEM.get(Foundation.id(id)))
    private fun player(helper: GameTestHelper) = FakePlayerFactory.get(helper.level, GameProfile(UUID.randomUUID(), "tool-test")).apply {
        setGameMode(GameType.SURVIVAL)
        moveTo(Vec3.atCenterOf(helper.absolutePos(BlockPos(8, 3, 8))))
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun volcanicPickaxeBreaksOnlyItsPlane(helper: GameTestHelper) {
        val player = player(helper)
        listOf(Direction.NORTH, Direction.EAST, Direction.UP).forEachIndexed { index, facing ->
            val center = helper.absolutePos(BlockPos(8, 6, 3 + index * 5))
            val pattern = VolcanicPickaxeItem.pattern(center, facing) + center
            pattern.forEach { helper.level.setBlockAndUpdate(it, Blocks.STONE.defaultBlockState()) }
            val untouched = center.relative(facing)
            helper.level.setBlockAndUpdate(untouched, Blocks.STONE.defaultBlockState())
            player.setItemSlot(EquipmentSlot.MAINHAND, stack("volcanic_pickaxe"))
            player.yRot = facing.toYRot()
            player.xRot = if (facing == Direction.UP) -60f else 0f
            helper.assertTrue(player.gameMode.destroyBlock(center), "Center block must break")
            helper.assertTrue(pattern.all { helper.level.isEmptyBlock(it) }, "Volcanic pickaxe must mine all nine blocks facing $facing")
            helper.assertTrue(helper.level.getBlockState(untouched).`is`(Blocks.STONE), "Volcanic mining must stay in its plane")
            helper.assertTrue(player.mainHandItem.damageValue == 9, "Each harvested block must cost durability once")
        }
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun deshEggHarvestAndSilkTouchCoating(helper: GameTestHelper) {
        val player = player(helper)
        val egg = BuiltInRegistries.BLOCK.get(Foundation.id("red_slimeling_egg"))
        val pos = helper.absolutePos(BlockPos(6, 2, 6))
        player.setItemSlot(EquipmentSlot.MAINHAND, stack("sticky_desh_pickaxe"))
        helper.level.setBlockAndUpdate(pos, egg.defaultBlockState())
        player.gameMode.destroyBlock(pos)
        helper.assertTrue(helper.level.getEntitiesOfClass(ItemEntity::class.java, AABB(pos).inflate(1.0)).any { it.item.`is`(egg.asItem()) },
            "Sticky desh pickaxe must collect the slimeling egg")
        val plain = stack("desh_pickaxe")
        plain.enchant(helper.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH), 1)
        plain.damageValue = 10
        player.setItemSlot(EquipmentSlot.MAINHAND, plain)
        helper.level.setBlockAndUpdate(pos, egg.defaultBlockState())
        player.gameMode.destroyBlock(pos)
        helper.assertTrue(player.mainHandItem.`is`(stack("sticky_desh_pickaxe").item), "Silk Touch must coat plain desh with slime")
        helper.assertTrue(player.mainHandItem.damageValue == 11, "Coating must preserve tool wear")
        val creeperEgg = BuiltInRegistries.BLOCK.get(Foundation.id("mars_creeper_egg")).defaultBlockState()
        player.setItemSlot(EquipmentSlot.MAINHAND, stack("desh_pickaxe"))
        helper.assertTrue(!creeperEgg.canHarvestBlock(helper.level, pos, player), "Plain desh must not collect a creeper egg")
        player.setItemSlot(EquipmentSlot.MAINHAND, stack("sticky_desh_pickaxe"))
        helper.assertTrue(creeperEgg.canHarvestBlock(helper.level, pos, player), "Sticky desh must collect a creeper egg")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun atomicBatteryAlwaysReportsEnergyAndLimitsOutput(helper: GameTestHelper) {
        val battery = stack("atomic_battery")
        val storage = requireNotNull(battery.getCapability(Capabilities.EnergyStorage.ITEM))
        helper.assertTrue(storage.energyStored == Int.MAX_VALUE && storage.maxEnergyStored == Int.MAX_VALUE,
            "An unticked atomic battery must report an inexhaustible supply")
        helper.assertTrue(storage.extractEnergy(Int.MAX_VALUE, true) == gj(7), "Simulated atomic output must be capped at 7 gJ")
        repeat(5) { helper.assertTrue(storage.extractEnergy(Int.MAX_VALUE, false) == gj(7), "Every request must receive atomic power without recharging") }
        helper.assertTrue(storage.energyStored == Int.MAX_VALUE && !battery.has(EnergyFeature.ENERGY), "Discharge must not create a finite stored charge")
        helper.assertTrue(storage.receiveEnergy(100, false) == 0, "Atomic batteries must reject charging")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun wrenchRotatesFurnaceAndWears(helper: GameTestHelper) {
        val player = player(helper)
        val wrench = stack("standard_wrench")
        player.setItemSlot(EquipmentSlot.MAINHAND, wrench)
        val pos = helper.absolutePos(BlockPos(5, 2, 5))
        helper.level.setBlockAndUpdate(pos, Blocks.FURNACE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH))
        val context = UseOnContext(player, InteractionHand.MAIN_HAND, BlockHitResult(pos.center, Direction.UP, pos, false))
        wrench.item.onItemUseFirst(wrench, context)
        helper.assertTrue(helper.level.getBlockState(pos).getValue(BlockStateProperties.HORIZONTAL_FACING) == Direction.EAST,
            "Wrench must rotate a furnace clockwise")
        helper.assertTrue(wrench.damageValue == 1, "Rotation must use one durability")
        player.isShiftKeyDown = true
        wrench.item.onItemUseFirst(wrench, context)
        helper.assertTrue(wrench.damageValue == 1 && helper.level.getBlockState(pos).getValue(BlockStateProperties.HORIZONTAL_FACING) == Direction.EAST,
            "Sneaking must bypass rotation")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun checklistBelongsToItsBookAndSurvivesPlayerSave(helper: GameTestHelper) {
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        val expected = ChecklistState(setOf("moon", "moon.equip_oxygen_suit", "venus.thermal_padding_t2"))
        val book = stack("prelaunch_checklist")
        saveChecklist(book, expected)
        player.inventory.setItem(0, book)
        player.inventory.setItem(1, stack("prelaunch_checklist"))
        val saved = player.saveWithoutId(CompoundTag())
        val restored = helper.makeMockPlayer(GameType.SURVIVAL)
        restored.load(saved)
        helper.assertTrue(checklistState(restored.inventory.getItem(0)) == expected, "The book's checks must survive saving and loading")
        helper.assertTrue(checklistState(restored.inventory.getItem(1)).checked.isEmpty(), "A second checklist must have independent checks")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun dungeonDirectionTracksPositionAndYaw(helper: GameTestHelper) {
        val position = Vec3(8.5, 4.0, 8.5)
        helper.assertTrue(abs(dungeonDirection(position, BlockPos(8, 4, 13), 0f)) < 0.0001, "A southern dungeon must be ahead when facing south")
        helper.assertTrue(abs(dungeonDirection(position, BlockPos(13, 4, 8), -90f)) < 0.0001, "An eastern dungeon must be ahead when facing east")
        helper.assertTrue(abs(dungeonDirection(position, BlockPos(13, 4, 8), 0f) + Math.PI / 2) < 0.0001, "Turning the player must change the heading")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun atmosphereAndFrequencyModuleControlSoundVolume(helper: GameTestHelper) {
        val moon = helper.level.registryAccess().celestialBodies.getOrThrow(CelestialBodies.MOON)
        val volume = requireNotNull(moon.environment).atmosphere.soundVolume
        helper.assertTrue(soundVolume(0.8f, volume, false) == 0.8f * volume, "Normal sounds must use the body's transmission multiplier")
        helper.assertTrue(soundVolume(0.8f, volume, true) == 0.8f, "The wearer's frequency module must restore normal sound")
        helper.assertTrue(soundVolume(0.8f, volume, false, positional = false) == 0.8f, "UI and music must stay audible")
        helper.assertTrue(soundVolume(0.8f, volume, false, bothInAir = true) == 0.8f, "Sounds and listeners in breathable air must stay audible")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun moonSurfaceRecordsFootprintsAndExpires(helper: GameTestHelper) {
        val player = player(helper)
        val turf = BuiltInRegistries.BLOCK.get(Foundation.id("moon_turf"))
        for (x in 3..12) for (z in 3..12) helper.setBlock(BlockPos(x, 1, z), turf)
        val start = helper.absolutePos(BlockPos(7, 2, 7))
        val direction = if (start.x and 15 < 8) 1 else -1
        player.moveTo(start.x + 0.5, start.y.toDouble(), start.z + 0.5)
        Footprints.walk(player)
        repeat(10) {
            player.moveTo(player.x + direction * 0.1, player.y, player.z)
            Footprints.walk(player)
        }
        val chunk = ChunkPos(start)
        val before = Footprints.inChunk(helper.level, chunk).size
        repeat(10) {
            player.moveTo(player.x + direction * 0.2, player.y, player.z)
            Footprints.walk(player)
        }
        helper.assertTrue(Footprints.inChunk(helper.level, chunk).size > before, "Walking on moon turf must record a footprint")
        val created = Footprints.inChunk(helper.level, chunk).maxOf { it.created }
        Footprints.expire(helper.level, created + Footprint.MAX_AGE)
        helper.assertTrue(Footprints.inChunk(helper.level, chunk).isEmpty(), "Footprints must expire after 3200 ticks")
        helper.succeed()
    }
}
