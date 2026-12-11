package host.bisquit.foundation.content

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.datagen.ExtraTags
import net.minecraft.resources.ResourceKey
import net.minecraft.sounds.SoundEvents
import net.minecraft.tags.ItemTags
import net.minecraft.tags.TagKey
import net.minecraft.world.item.Item
import net.minecraft.world.item.ToolMaterial
import net.minecraft.world.item.equipment.ArmorMaterial
import net.minecraft.world.item.equipment.ArmorType
import net.minecraft.world.item.equipment.EquipmentAsset
import net.minecraft.world.item.equipment.EquipmentAssets
import net.minecraft.world.level.block.Block

/** No item is in this tag, so nothing repairs gear made of a material that uses it. It must exist, or the gear fails to load. */
private val UNREPAIRABLE: TagKey<Item> = ItemTags.create(Foundation.id("unrepairable")).also { ExtraTags.item(it) }

/** The items that repair armor of [material] in an anvil; tag them where they are declared. */
fun repairsArmor(material: String): TagKey<Item> = ItemTags.create(Foundation.id("repairs_${material}_armor"))

/** The equipment asset `foundation:<name>`, which draws worn armor from `equipment/<name>.json`. */
fun equipmentAsset(name: String): ResourceKey<EquipmentAsset> = ResourceKey.create(EquipmentAssets.ROOT_ID, Foundation.id(name))

/** A tool material that no item repairs, like every Galacticraft and GalaxySpace tool tier. */
fun toolMaterial(incorrectForDrops: TagKey<Block>, uses: Int, speed: Float, damageBonus: Float, enchantment: Int) =
    ToolMaterial(incorrectForDrops, uses, speed, damageBonus, enchantment, UNREPAIRABLE)

/**
 * Armor drawn with equipment asset `foundation:<name>`. [durability] is multiplied per piece as in vanilla, and [defense]
 * lists helmet, chestplate, leggings and boots.
 */
fun armorMaterial(name: String, durability: Int, defense: List<Int>, enchantment: Int, toughness: Float = 0f, repair: TagKey<Item> = UNREPAIRABLE) =
    ArmorMaterial(
        durability, listOf(ArmorType.HELMET, ArmorType.CHESTPLATE, ArmorType.LEGGINGS, ArmorType.BOOTS).zip(defense).toMap(),
        enchantment, SoundEvents.ARMOR_EQUIP_IRON, toughness, 0f, repair, equipmentAsset(name),
    )
