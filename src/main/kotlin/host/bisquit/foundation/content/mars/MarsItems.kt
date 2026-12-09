package host.bisquit.foundation.content.mars

import host.bisquit.foundation.content.description
import host.bisquit.foundation.core.registry.ContentModule
import host.bisquit.foundation.core.registry.SpaceRarity
import host.bisquit.foundation.core.registry.Tab
import host.bisquit.foundation.fluid.SpaceFluids
import host.bisquit.foundation.rocket.RocketItem
import host.bisquit.foundation.rocket.RocketTier
import host.bisquit.foundation.tool.DeshPickaxeItem
import host.bisquit.foundation.content.armorMaterial
import host.bisquit.foundation.content.burnTime
import host.bisquit.foundation.content.repairsArmor
import host.bisquit.foundation.content.toolMaterial
import net.minecraft.core.BlockPos
import net.minecraft.tags.BlockTags
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.item.BucketItem
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.equipment.ArmorType
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.state.BlockState

private val deshTools = toolMaterial(BlockTags.INCORRECT_FOR_DIAMOND_TOOL, 1024, 5f, 2.5f, 10)
private val deshArmor = armorMaterial("desh", 42, listOf(4, 9, 7, 4), 12, toughness = 3f, repair = repairsArmor("desh"))

object MarsItems : ContentModule("mars_items") {
    private fun spaceItem() = Item.Properties().rarity(SpaceRarity.SPACE)

    val RAW_DESH = item("raw_desh", spaceItem())
    val DESH_STICK = item("desh_stick", spaceItem())
    val DESH_INGOT = item("desh_ingot", spaceItem()).tag(repairsArmor("desh"))
    val HEAVY_DUTY_PLATE_TIER_2 = item("heavy_duty_plate_tier_2", spaceItem().description("tier2"))
    val COMPRESSED_DESH = item("compressed_desh", spaceItem())
    val FLUID_MANIPULATOR = item("fluid_manipulator", spaceItem())
    val CARBON_FRAGMENTS = item("carbon_fragments", spaceItem().burnTime(200))
    val DUNGEON_KEY = item("tier_2_dungeon_key", spaceItem().stacksTo(1))
    val SLUDGE_BUCKET = item("bacterial_sludge_bucket") {
        BucketItem(SpaceFluids.BACTERIAL_SLUDGE.source.get(), spaceItem().stacksTo(1).craftRemainder(Items.BUCKET))
    }

    val DESH_PICKAXE = item("desh_pickaxe", Tab.GEAR) { DeshPickaxeItem(spaceItem().pickaxe(deshTools, 1f, -2.8f)) }
    val STICKY_DESH_PICKAXE = item("sticky_desh_pickaxe", Tab.GEAR) { DeshPickaxeItem(spaceItem().pickaxe(deshTools, 1f, -2.8f), sticky = true) }
    val DESH_AXE = item("desh_axe", Tab.GEAR) { Item(spaceItem().axe(deshTools, 3.5f, -3f)) }
    val DESH_HOE = item("desh_hoe", Tab.GEAR) { Item(spaceItem().hoe(deshTools, -2.5f, 0f)) }
    val DESH_SHOVEL = item("desh_shovel", Tab.GEAR) { Item(spaceItem().shovel(deshTools, 1.5f, -3f)) }

    val DESH_SWORD = item("desh_sword", Tab.GEAR) {
        object : Item(spaceItem().sword(deshTools, 3f, -2.4f)) {
            override fun mineBlock(stack: ItemStack, level: Level, state: BlockState, pos: BlockPos, entity: LivingEntity): Boolean {
                if (!level.isClientSide && state.getDestroySpeed(level, pos) > 0.2001f) stack.hurtAndBreak(2, entity, EquipmentSlot.MAINHAND)
                return true
            }
        }
    }

    val DESH_HELMET = item("desh_helmet", Tab.GEAR) { Item(spaceItem().humanoidArmor(deshArmor, ArmorType.HELMET)) }
    val DESH_CHESTPLATE = item("desh_chestplate", Tab.GEAR) { Item(spaceItem().humanoidArmor(deshArmor, ArmorType.CHESTPLATE)) }
    val DESH_LEGGINGS = item("desh_leggings", Tab.GEAR) { Item(spaceItem().humanoidArmor(deshArmor, ArmorType.LEGGINGS)) }
    val DESH_BOOTS = item("desh_boots", Tab.GEAR) { Item(spaceItem().humanoidArmor(deshArmor, ArmorType.BOOTS)) }

    val TIER_2_ROCKET = item("tier_2_rocket", Tab.GEAR) { RocketItem(RocketTier.TIER_2, properties = spaceItem()) }
    val TIER_2_CARGO_ROCKET = item("tier_2_cargo_rocket", Tab.GEAR) { RocketItem(RocketTier.TIER_2, cargoOnly = true, properties = spaceItem()) }
    val TIER_2_ROCKET_FUELED = item("tier_2_rocket_prefueled", Tab.GEAR) { RocketItem(RocketTier.TIER_2, prefueled = true, properties = spaceItem()) }
    val TIER_3_ROCKET_SCHEMATIC = item("tier_3_rocket_schematic", spaceItem().description("tier_3_rocket_schematic").stacksTo(1), Tab.WIP)
    val ASTRO_MINER_SCHEMATIC = item("astro_miner_schematic", spaceItem().description("astro_miner_schematic").stacksTo(1))
}
