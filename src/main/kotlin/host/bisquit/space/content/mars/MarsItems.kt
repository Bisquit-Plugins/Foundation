package host.bisquit.space.content.mars

import host.bisquit.space.content.description
import net.minecraft.world.item.Items
import net.minecraft.world.item.BucketItem
import host.bisquit.space.fluid.SpaceFluids
import host.bisquit.space.BisquitSpace
import host.bisquit.space.core.registry.ContentModule
import host.bisquit.space.core.registry.Tab
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceLocation
import net.minecraft.sounds.SoundEvents
import net.minecraft.tags.BlockTags
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.item.ArmorItem
import net.minecraft.world.item.ArmorMaterial
import net.minecraft.world.item.AxeItem
import net.minecraft.world.item.HoeItem
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.PickaxeItem
import host.bisquit.space.core.registry.SpaceRarity
import net.minecraft.world.item.ShovelItem
import net.minecraft.world.item.SwordItem
import net.minecraft.world.item.Tier
import net.minecraft.world.item.crafting.Ingredient
import net.minecraft.world.item.crafting.RecipeType
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.state.BlockState

object MarsItems : ContentModule("mars_items") {
    private fun spaceItem() = Item.Properties().rarity(SpaceRarity.SPACE)

    val RAW_DESH = item("raw_desh", spaceItem())
    val DESH_STICK = item("desh_stick", spaceItem())
    val DESH_INGOT = item("desh_ingot", spaceItem())
    val HEAVY_DUTY_PLATE_TIER_2 = item("heavy_duty_plate_tier_2", spaceItem().description("tier2"))
    val SLIMELING_CARGO = item("slimeling_cargo", spaceItem())
    val COMPRESSED_DESH = item("compressed_desh", spaceItem())
    val FLUID_MANIPULATOR = item("fluid_manipulator", spaceItem())
    val CARBON_FRAGMENTS = item("carbon_fragments") {
        object : Item(spaceItem()) {
            override fun getBurnTime(stack: ItemStack, recipeType: RecipeType<*>?) = 200
        }
    }
    val DUNGEON_KEY = item("tier_2_dungeon_key", spaceItem().stacksTo(1))
    val SLUDGE_BUCKET = item("bacterial_sludge_bucket") {
        BucketItem(SpaceFluids.BACTERIAL_SLUDGE.source.get(), spaceItem().stacksTo(1).craftRemainder(Items.BUCKET))
    }

    val DESH_PICKAXE = item("desh_pickaxe", Tab.GEAR) {
        host.bisquit.space.tool.DeshPickaxeItem(DeshTier, spaceItem().attributes(PickaxeItem.createAttributes(DeshTier, 1f, -2.8f)))
    }
    val STICKY_DESH_PICKAXE = item("sticky_desh_pickaxe", Tab.GEAR) {
        host.bisquit.space.tool.DeshPickaxeItem(DeshTier, spaceItem().attributes(PickaxeItem.createAttributes(DeshTier, 1f, -2.8f)), sticky = true)
    }
    val DESH_AXE = item("desh_axe", Tab.GEAR) {
        AxeItem(DeshTier, spaceItem().attributes(AxeItem.createAttributes(DeshTier, 3.5f, -3f)))
    }
    val DESH_HOE = item("desh_hoe", Tab.GEAR) {
        HoeItem(DeshTier, spaceItem().attributes(HoeItem.createAttributes(DeshTier, -2.5f, 0f)))
    }
    val DESH_SHOVEL = item("desh_shovel", Tab.GEAR) {
        ShovelItem(DeshTier, spaceItem().attributes(ShovelItem.createAttributes(DeshTier, 1.5f, -3f)))
    }
    val DESH_SWORD = item("desh_sword", Tab.GEAR) {
        object : SwordItem(DeshTier, spaceItem().attributes(SwordItem.createAttributes(DeshTier, 3, -2.4f))) {
            override fun mineBlock(stack: ItemStack, level: Level, state: BlockState, pos: BlockPos, entity: LivingEntity): Boolean {
                if (!level.isClientSide && state.getDestroySpeed(level, pos) > 0.2001f) stack.hurtAndBreak(2, entity, EquipmentSlot.MAINHAND)
                return true
            }
        }
    }

    private val armorMaterials = registry(Registries.ARMOR_MATERIAL)
    val DESH_MATERIAL = armorMaterials.register("desh") { ->
        ArmorMaterial(
            mapOf(ArmorItem.Type.BOOTS to 4, ArmorItem.Type.LEGGINGS to 7, ArmorItem.Type.CHESTPLATE to 9, ArmorItem.Type.HELMET to 4),
            12, SoundEvents.ARMOR_EQUIP_IRON, { Ingredient.of(DESH_INGOT.get()) },
            listOf(ArmorMaterial.Layer(BisquitSpace.id("desh"))), 3f, 0f,
        )
    }

    private fun armor(id: String, type: ArmorItem.Type, durability: Int) = item(id, Tab.GEAR) {
        object : ArmorItem(DESH_MATERIAL, type, spaceItem().durability(durability)) {
            override fun getArmorTexture(stack: ItemStack, entity: Entity, slot: EquipmentSlot, layer: ArmorMaterial.Layer, innerModel: Boolean): ResourceLocation =
                BisquitSpace.id("textures/model/armor/desh_${when (slot) {
                    EquipmentSlot.HEAD -> 1
                    EquipmentSlot.LEGS -> 3
                    else -> 2
                }}.png")
        }
    }

    val DESH_HELMET = armor("desh_helmet", ArmorItem.Type.HELMET, 11 * 42)
    val DESH_CHESTPLATE = armor("desh_chestplate", ArmorItem.Type.CHESTPLATE, 16 * 42)
    val DESH_LEGGINGS = armor("desh_leggings", ArmorItem.Type.LEGGINGS, 15 * 42)
    val DESH_BOOTS = armor("desh_boots", ArmorItem.Type.BOOTS, 13 * 42)

    val TIER_2_ROCKET = item("tier_2_rocket", Tab.GEAR) { host.bisquit.space.rocket.RocketItem(host.bisquit.space.rocket.RocketTier.TIER_2, properties = spaceItem()) }
    val TIER_2_ROCKET_18 = item("tier_2_rocket_18_slots", Tab.GEAR) { host.bisquit.space.rocket.RocketItem(host.bisquit.space.rocket.RocketTier.TIER_2, 18, properties = spaceItem()) }
    val TIER_2_ROCKET_36 = item("tier_2_rocket_36_slots", Tab.GEAR) { host.bisquit.space.rocket.RocketItem(host.bisquit.space.rocket.RocketTier.TIER_2, 36, properties = spaceItem()) }
    val TIER_2_ROCKET_54 = item("tier_2_rocket_54_slots", Tab.GEAR) { host.bisquit.space.rocket.RocketItem(host.bisquit.space.rocket.RocketTier.TIER_2, 54, properties = spaceItem()) }
    val TIER_2_ROCKET_FUELED = item("tier_2_rocket_prefueled", Tab.GEAR) { host.bisquit.space.rocket.RocketItem(host.bisquit.space.rocket.RocketTier.TIER_2, prefueled = true, properties = spaceItem()) }
    val CARGO_ROCKET_18 = item("cargo_rocket_18_slots", Tab.GEAR) { host.bisquit.space.rocket.RocketItem(host.bisquit.space.rocket.RocketTier.CARGO, 18, properties = spaceItem()) }
    val CARGO_ROCKET_36 = item("cargo_rocket_36_slots", Tab.GEAR) { host.bisquit.space.rocket.RocketItem(host.bisquit.space.rocket.RocketTier.CARGO, 36, properties = spaceItem()) }
    val CARGO_ROCKET_54 = item("cargo_rocket_54_slots", Tab.GEAR) { host.bisquit.space.rocket.RocketItem(host.bisquit.space.rocket.RocketTier.CARGO, 54, properties = spaceItem()) }
    val CARGO_ROCKET_FUELED = item("cargo_rocket_prefueled", Tab.GEAR) { host.bisquit.space.rocket.RocketItem(host.bisquit.space.rocket.RocketTier.CARGO, prefueled = true, properties = spaceItem()) }
    val TIER_3_ROCKET_SCHEMATIC = item("tier_3_rocket_schematic", spaceItem().description("tier_3_rocket_schematic").stacksTo(1))
    val CARGO_ROCKET_SCHEMATIC = item("cargo_rocket_schematic", spaceItem().description("cargo_rocket_schematic").stacksTo(1))
    val ASTRO_MINER_SCHEMATIC = item("astro_miner_schematic", spaceItem().description("astro_miner_schematic").stacksTo(1))
}

private object DeshTier : Tier {
    override fun getUses() = 1024
    override fun getSpeed() = 5f
    override fun getAttackDamageBonus() = 2.5f
    override fun getIncorrectBlocksForDrops() = BlockTags.INCORRECT_FOR_DIAMOND_TOOL
    override fun getEnchantmentValue() = 10
    override fun getRepairIngredient(): Ingredient = Ingredient.EMPTY
}
