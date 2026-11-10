package host.bisquit.space.content.asteroids

import host.bisquit.space.BisquitSpace
import net.minecraft.tags.BlockTags
import net.minecraft.world.item.Tier
import net.minecraft.world.item.ArmorItem
import net.minecraft.world.item.ArmorMaterial
import net.minecraft.core.Holder
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.crafting.Ingredient
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EquipmentSlot

internal object TitaniumTier : Tier {
    override fun getUses() = 760
    override fun getSpeed() = 14f
    override fun getAttackDamageBonus() = 4f
    override fun getIncorrectBlocksForDrops() = BlockTags.INCORRECT_FOR_NETHERITE_TOOL
    override fun getEnchantmentValue() = 16
    override fun getRepairIngredient(): Ingredient = Ingredient.of(AsteroidContent.TITANIUM_INGOT)
}

internal object TitaniumAxeTier : Tier {
    override fun getUses() = 768
    override fun getSpeed() = 5f
    override fun getAttackDamageBonus() = 2f
    override fun getIncorrectBlocksForDrops() = BlockTags.INCORRECT_FOR_NETHERITE_TOOL
    override fun getEnchantmentValue() = 8
    override fun getRepairIngredient(): Ingredient = Ingredient.of(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(BisquitSpace.id("compressed_steel")))
}

internal class TitaniumArmor(material: Holder<ArmorMaterial>, type: Type, properties: Properties) : ArmorItem(material, type, properties) {
    override fun getArmorTexture(stack: ItemStack, entity: Entity, slot: EquipmentSlot, layer: ArmorMaterial.Layer, innerModel: Boolean) =
        BisquitSpace.id("textures/model/armor/titanium_${when (slot) {
            EquipmentSlot.HEAD -> 1
            EquipmentSlot.LEGS -> 3
            else -> 2
        }}.png")
}
