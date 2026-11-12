package host.bisquit.foundation.tool

import host.bisquit.foundation.player.GearSlot
import host.bisquit.foundation.player.PlayerFeature
import net.minecraft.core.component.DataComponents
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResultHolder
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.TooltipFlag
import net.minecraft.world.item.component.CustomData
import net.minecraft.world.level.Level

class FrequencyModuleItem(properties: Properties) : Item(properties) {
    override fun use(level: Level, player: Player, hand: InteractionHand): InteractionResultHolder<ItemStack> {
        val stack = player.getItemInHand(hand)
        if (player is ServerPlayer && !stack.has(DataComponents.CUSTOM_DATA)) {
            val gear = player.getData(PlayerFeature.gear)
            if (gear[GearSlot.FREQUENCY_MODULE].isEmpty) {
                gear[GearSlot.FREQUENCY_MODULE] = stack.split(1)
                return InteractionResultHolder.success(stack)
            }
        }
        return InteractionResultHolder.pass(stack)
    }

    override fun onLeftClickEntity(stack: ItemStack, player: Player, entity: Entity): Boolean {
        if (player.level().isClientSide || entity is Player) return false
        CustomData.update(DataComponents.CUSTOM_DATA, stack) {
            it.putUUID("TelemetryEntity", entity.uuid)
        }
        player.sendSystemMessage(toolText("gui.tracking.message"))
        return true
    }

    override fun appendHoverText(stack: ItemStack, context: TooltipContext, tooltip: MutableList<Component>, flag: TooltipFlag) {
        tooltip += toolText("gui.frequency_module.desc.0")
        tooltip += toolText("gui.frequency_module.desc.1")
    }
}
