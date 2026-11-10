package host.bisquit.space.content.core.items

import host.bisquit.space.BisquitSpace
import net.minecraft.core.Holder
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.item.ArmorItem
import net.minecraft.world.item.ArmorMaterial
import net.minecraft.world.item.ItemStack

/** Uses the separate helmet, body, and leg textures supplied by core armor. */
class CoreArmorItem(
    material: Holder<ArmorMaterial>,
    type: Type,
    properties: Properties,
    texture: String,
) : ArmorItem(material, type, properties) {
    private val texture = BisquitSpace.id("textures/model/armor/$texture.png")

    override fun getArmorTexture(
        stack: ItemStack,
        entity: Entity,
        slot: EquipmentSlot,
        layer: ArmorMaterial.Layer,
        innerModel: Boolean,
    ) = texture
}
