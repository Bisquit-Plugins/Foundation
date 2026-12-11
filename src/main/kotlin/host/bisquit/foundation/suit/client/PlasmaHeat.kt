package host.bisquit.foundation.suit.client

import com.mojang.serialization.MapCodec
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.suit.PlasmaToolItem
import host.bisquit.foundation.suit.plasmaHeat
import net.minecraft.client.core.registries.ClientRegistries
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.renderer.item.properties.conditional.ConditionalItemModelProperty
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.item.ItemDisplayContext
import net.minecraft.world.item.ItemStack
import net.neoforged.neoforge.registries.RegisterEvent

/** `foundation:heat`: a plasma tool in its holder's hand that has reached its tool's heat limit. */
internal object PlasmaHeat : ConditionalItemModelProperty {
    private val CODEC: MapCodec<PlasmaHeat> = MapCodec.unit(this)

    override fun type() = CODEC

    override fun get(stack: ItemStack, level: ClientLevel?, owner: LivingEntity?, seed: Int, context: ItemDisplayContext): Boolean {
        val tool = stack.item as? PlasmaToolItem ?: return false
        return owner != null && (owner.mainHandItem === stack || owner.offhandItem === stack) && plasmaHeat(stack) >= tool.maxHeat
    }

    fun register(event: RegisterEvent) = event.register(ClientRegistries.CONDITIONAL_ITEM_MODEL_PROPERTY_TYPE, Foundation.id("heat")) { CODEC }
}
