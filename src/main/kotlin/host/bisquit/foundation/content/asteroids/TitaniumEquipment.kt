package host.bisquit.foundation.content.asteroids

import host.bisquit.foundation.Foundation
import net.minecraft.core.Holder
import net.minecraft.tags.BlockTags
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.item.ArmorItem
import net.minecraft.world.item.ArmorMaterial
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Tier
import net.minecraft.world.item.crafting.Ingredient

internal object TitaniumTier : Tier {
    override fun getUses() = 760
    override fun getSpeed() = 14f
    override fun getAttackDamageBonus() = 4f
    override fun getIncorrectBlocksForDrops() = BlockTags.INCORRECT_FOR_NETHERITE_TOOL
    override fun getEnchantmentValue() = 16
    override fun getRepairIngredient(): Ingredient = Ingredient.EMPTY
}

internal object TitaniumAxeTier : Tier {
    override fun getUses() = 768
    override fun getSpeed() = 5f
    override fun getAttackDamageBonus() = 2f
    override fun getIncorrectBlocksForDrops() = BlockTags.INCORRECT_FOR_DIAMOND_TOOL
    override fun getEnchantmentValue() = 8
    override fun getRepairIngredient(): Ingredient = Ingredient.EMPTY
}

internal class TitaniumArmor(material: Holder<ArmorMaterial>, type: Type, properties: Properties) : ArmorItem(material, type, properties) {
    override fun getArmorTexture(stack: ItemStack, entity: Entity, slot: EquipmentSlot, layer: ArmorMaterial.Layer, innerModel: Boolean) =
        TEXTURES[when (slot) { EquipmentSlot.HEAD -> 0; EquipmentSlot.LEGS -> 2; else -> 1 }]

    private companion object { val TEXTURES = (1..3).map { Foundation.id("textures/model/armor/titanium_$it.png") } }
}
