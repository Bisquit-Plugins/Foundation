package host.bisquit.foundation.player

import host.bisquit.foundation.Foundation
import net.minecraft.core.registries.Registries
import net.minecraft.tags.TagKey
import net.minecraft.world.item.ItemStack

enum class GearSlot(kind: String, val x: Int, val y: Int) {
    MASK("oxygen_mask", 125, 26),
    GEAR("oxygen_gear", 125, 44),
    LEFT_TANK("oxygen_tank", 116, 62),
    RIGHT_TANK("oxygen_tank", 134, 62),
    PARACHUTE("parachute", 143, 26),
    FREQUENCY_MODULE("frequency_module", 107, 26),
    THERMAL_HELMET("thermal_helmet", 79, 8),
    THERMAL_CHESTPLATE("thermal_chestplate", 79, 26),
    THERMAL_LEGGINGS("thermal_leggings", 79, 44),
    THERMAL_BOOTS("thermal_boots", 79, 62),
    SHIELD_CONTROLLER("shield_controller", 125, 8);

    val tag = TagKey.create(Registries.ITEM, Foundation.id("gear/$kind"))

    fun accepts(stack: ItemStack) = !stack.isEmpty && stack.`is`(tag)
}
