package host.bisquit.foundation.player.client.render

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.player.GearSlot
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.item.ItemStack

internal val playerGearTexture = Foundation.id("textures/model/player.png")
internal val thermalGlowTexture = Foundation.id("textures/misc/thermal_padding_0.png")
internal val shieldTexture = Foundation.id("textures/misc/shield.png")

internal data class TankAppearance(val texture: ResourceLocation, val textureU: Int, val galaxySpace: Boolean = false)

internal fun tankAppearance(stack: ItemStack): TankAppearance? = when (itemId(stack)) {
    "light_oxygen_tank" -> TankAppearance(playerGearTexture, 4)
    "medium_oxygen_tank" -> TankAppearance(playerGearTexture, 16)
    "heavy_oxygen_tank", "infinite_oxygen" -> TankAppearance(playerGearTexture, 28)
    "oxygen_tank_4", "oxygen_tank_5", "oxygen_tank_6", "oxygen_tank_epp_1" ->
        TankAppearance(Foundation.id("textures/model/${itemId(stack)}.png"), 0, true)
    else -> null
}

internal fun parachuteColor(stack: ItemStack): String? = when (itemId(stack)) {
    "parachute" -> "plain"
    "black_parachute" -> "black"
    "light_blue_parachute" -> "blue"
    "lime_parachute" -> "lime"
    "brown_parachute" -> "brown"
    "blue_parachute" -> "darkblue"
    "gray_parachute" -> "darkgray"
    "green_parachute" -> "darkgreen"
    "light_gray_parachute" -> "gray"
    "magenta_parachute" -> "magenta"
    "orange_parachute" -> "orange"
    "pink_parachute" -> "pink"
    "purple_parachute" -> "purple"
    "red_parachute" -> "red"
    "cyan_parachute" -> "teal"
    "yellow_parachute" -> "yellow"
    else -> null
}

internal fun parachuteTexture(stack: ItemStack) = parachuteColor(stack)?.let {
    Foundation.id("textures/model/parachute/$it.png")
}

internal fun thermalTexture(stack: ItemStack): ResourceLocation? = when (itemId(stack)) {
    "thermal_padding_helmet", "thermal_padding_chestplate", "thermal_padding_leggings", "thermal_padding_boots" ->
        Foundation.id("textures/misc/thermal_padding_1.png")
    "isothermal_helmet", "isothermal_chestplate", "isothermal_leggings", "isothermal_boots" ->
        Foundation.id("textures/misc/thermal_padding_t2_1.png")
    "thermal_helm_tier_3", "thermal_chestplate_tier_3", "thermal_leggings_tier_3", "thermal_boots_tier_3" ->
        Foundation.id("textures/model/armor/thermal_padding_t3_1.png")
    "thermal_helm_tier_4", "thermal_chestplate_tier_4", "thermal_leggings_tier_4", "thermal_boots_tier_4" ->
        Foundation.id("textures/model/armor/thermal_padding_t4_1.png")
    else -> null
}

internal fun gearTexture(slot: GearSlot, stack: ItemStack): ResourceLocation? = when (slot) {
    GearSlot.MASK -> if (itemId(stack) == "oxygen_mask") Foundation.id("textures/model/oxygen.png") else null
    GearSlot.GEAR -> if (itemId(stack) == "oxygen_gear") playerGearTexture else null
    GearSlot.FREQUENCY_MODULE -> if (itemId(stack) == "frequency_module") Foundation.id("textures/model/frequency_module.png") else null
    GearSlot.SHIELD_CONTROLLER -> if (itemId(stack) in listOf("shield_controller", "temp_shield_control"))
        shieldTexture else null
    GearSlot.LEFT_TANK, GearSlot.RIGHT_TANK -> tankAppearance(stack)?.texture
    GearSlot.PARACHUTE -> parachuteTexture(stack)
    else -> thermalTexture(stack)
}

internal data class ThermalPiece(val slot: GearSlot, val texture: ResourceLocation, val galaxySpace: Boolean)

/** What the gear layers draw for one equipment snapshot, worked out once when the snapshot arrives. */
internal class GearLook(private val stacks: List<ItemStack>) {
    private fun texture(slot: GearSlot) = gearTexture(slot, stacks[slot.ordinal])
    val mask = texture(GearSlot.MASK)
    val gear = texture(GearSlot.GEAR)
    val frequencyModule = texture(GearSlot.FREQUENCY_MODULE) != null
    val shield = texture(GearSlot.SHIELD_CONTROLLER) != null
    val parachute = parachuteTexture(stacks[GearSlot.PARACHUTE.ordinal])
    val tanks = listOf(GearSlot.LEFT_TANK, GearSlot.RIGHT_TANK).map { tankAppearance(stacks[it.ordinal]) }
    val thermal = listOf(GearSlot.THERMAL_HELMET, GearSlot.THERMAL_CHESTPLATE, GearSlot.THERMAL_LEGGINGS, GearSlot.THERMAL_BOOTS)
        .mapNotNull { slot -> thermalTexture(stacks[slot.ordinal])?.let { ThermalPiece(slot, it, it.path.startsWith("textures/model/armor/")) } }
}

internal enum class SuitAppearance { SPACE_SUIT, LIGHT_SUIT, JETPACK }

internal fun suitAppearance(stack: ItemStack) = when (itemId(stack)) {
    "space_suit_head", "space_suit_chestplate", "space_suit_leggings", "space_suit_feet" -> SuitAppearance.SPACE_SUIT
    "space_suit_light_head", "space_suit_light_chestplate", "space_suit_light_leggings", "space_suit_light_feet" -> SuitAppearance.LIGHT_SUIT
    "jetpack" -> SuitAppearance.JETPACK
    else -> null
}

private fun itemId(stack: ItemStack): String? {
    if (stack.isEmpty) return null
    val id = BuiltInRegistries.ITEM.getKey(stack.item)
    return id.path.takeIf { id.namespace == Foundation.ID }
}
