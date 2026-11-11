package host.bisquit.space.tool

import com.mojang.serialization.Codec
import host.bisquit.space.space.celestialBodies
import host.bisquit.space.space.displayName
import net.minecraft.network.chat.Component
import net.minecraft.core.component.DataComponents
import net.minecraft.nbt.CompoundTag
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.component.CustomData
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResultHolder
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.Item
import net.minecraft.world.level.Level
import net.neoforged.neoforge.network.PacketDistributor

internal fun toolText(oldKey: String) = Component.translatable("tool.bisquitspace.$oldKey")

data class ChecklistState(val checked: Set<String> = emptySet()) {
    companion object {
        val CODEC: Codec<ChecklistState> = Codec.STRING.listOf().xmap({ ChecklistState(it.toSet()) }, { it.checked.sorted() })
    }
}

internal data class ChecklistSection(val id: String, val title: Component, val entries: List<String>)

internal fun checklistState(stack: ItemStack): ChecklistState {
    val tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getCompound("checklistData")
    return ChecklistState(tag.allKeys.filterTo(mutableSetOf(), tag::getBoolean))
}

internal fun saveChecklist(stack: ItemStack, state: ChecklistState) {
    CustomData.update(DataComponents.CUSTOM_DATA, stack) { tag ->
        tag.put("checklistData", CompoundTag().apply { state.checked.forEach { putBoolean(it, true) } })
    }
}

internal fun checklistSections(level: Level) = level.registryAccess().celestialBodies.holders()
    .filter { it.value().reachable }.toList().sortedBy { it.value().tier }.map { body ->
        val id = body.key().location().path
        val entries = when (id) {
            "overworld" -> listOf("equip_parachute")
            "moon" -> listOf("equip_oxygen_suit")
            "overworld_station" -> listOf("equip_oxygen_suit", "create_grapple")
            "mars" -> listOf("equip_oxygen_suit", "thermal_padding")
            "asteroids" -> listOf("equip_oxygen_suit", "craft_grapple_hook", "thermal_padding")
            "venus" -> listOf("equip_oxygen_suit", "equip_shield_controller", "thermal_padding_t2")
            "venus_station", "jupiter_station" -> listOf("equip_oxygen_suit", "equip_parachute")
            else -> emptyList()
        }
        ChecklistSection(id, body.key().displayName, entries)
    }

class PrelaunchChecklistItem(properties: Properties) : Item(properties) {
    override fun isEnchantable(stack: net.minecraft.world.item.ItemStack) = false
    override fun use(level: Level, player: Player, hand: InteractionHand): InteractionResultHolder<net.minecraft.world.item.ItemStack> {
        if (player is ServerPlayer) PacketDistributor.sendToPlayer(player, ChecklistPayload(checklistState(player.getItemInHand(hand)), true))
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide)
    }
}
