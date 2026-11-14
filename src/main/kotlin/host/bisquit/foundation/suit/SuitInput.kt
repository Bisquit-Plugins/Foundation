package host.bisquit.foundation.suit

import host.bisquit.foundation.Foundation
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.player.Player
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent

data class SuitInput(val jump: Boolean = false, val forward: Boolean = false)

internal class SuitRuntime {
    var input = SuitInput()
    var jumpCharge = 0f
    var nightvision = false
    var stepAssist = false
    var flight = false
}

internal val suitSlots = listOf(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)

/** The client sends held movement keys and a mask of newly pressed suit toggles, never item data or energy. */
internal data class SuitKeys(val held: Int, val toggles: Int) : CustomPacketPayload {
    override fun type() = TYPE

    fun apply(player: Player) {
        if (!player.isAlive || player.isSpectator || held !in 0..3 || toggles !in 0..15) return
        SuitFeature.runtime(player).input = SuitInput(held and 1 != 0, held and 2 != 0)
        suitSlots.forEachIndexed { index, slot ->
            if (toggles and (1 shl index) != 0) {
                val stack = player.getItemBySlot(slot)
                if (stack.item is SpaceSuitItem) stack.set(SuitFeature.ENABLED, !enabled(stack))
            }
        }
    }

    companion object {
        val TYPE = CustomPacketPayload.Type<SuitKeys>(Foundation.id("suit_keys"))
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, SuitKeys> = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SuitKeys::held, ByteBufCodecs.VAR_INT, SuitKeys::toggles, ::SuitKeys,
        )
        fun register(event: RegisterPayloadHandlersEvent) {
            event.registrar("1").playToServer(TYPE, CODEC) { payload, context -> payload.apply(context.player()) }
        }
    }
}
