package host.bisquit.foundation.content.client

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.content.asteroids.AsteroidContent
import host.bisquit.foundation.content.core.items.CoreItems
import host.bisquit.foundation.content.mars.MarsItems
import net.minecraft.client.resources.model.EquipmentClientInfo
import net.minecraft.core.component.DataComponents
import net.minecraft.resources.Identifier
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.item.ItemStack
import net.neoforged.api.distmarker.Dist
import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.fml.common.EventBusSubscriber
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent

/**
 * Worn armor whose helmet, body and legs each have their own texture, `textures/model/armor/<name>_1..3.png`, where the
 * equipment asset alone would give every piece the same one. Boots share the body texture.
 */
@EventBusSubscriber(modid = Foundation.ID, value = [Dist.CLIENT])
object ArmorTextures {
    private fun textures(name: String) = object : IClientItemExtensions {
        override fun getArmorTexture(stack: ItemStack, type: EquipmentClientInfo.LayerType, layer: EquipmentClientInfo.Layer, default: Identifier) =
            Foundation.id("textures/model/armor/${name}_${piece(stack)}.png")
    }

    private fun piece(stack: ItemStack) = when (stack.get(DataComponents.EQUIPPABLE)?.slot()) {
        EquipmentSlot.HEAD -> 1
        EquipmentSlot.LEGS -> 3
        else -> 2
    }

    @SubscribeEvent
    fun register(event: RegisterClientExtensionsEvent) {
        event.registerItem(textures("steel"), CoreItems.STEEL_HELMET.get(), CoreItems.STEEL_CHESTPLATE.get(), CoreItems.STEEL_LEGGINGS.get(),
            CoreItems.STEEL_BOOTS.get())
        event.registerItem(textures("titanium"), AsteroidContent.TITANIUM_HELMET.get(), AsteroidContent.TITANIUM_CHESTPLATE.get(),
            AsteroidContent.TITANIUM_LEGGINGS.get(), AsteroidContent.TITANIUM_BOOTS.get())
        event.registerItem(textures("desh"), MarsItems.DESH_HELMET.get(), MarsItems.DESH_CHESTPLATE.get(), MarsItems.DESH_LEGGINGS.get(),
            MarsItems.DESH_BOOTS.get())
        event.registerItem(textures("sensor"), CoreItems.SENSOR_GLASSES.get())
    }
}
