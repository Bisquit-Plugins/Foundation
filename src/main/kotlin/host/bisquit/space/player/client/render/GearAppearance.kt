package host.bisquit.space.player.client.render

import host.bisquit.space.BisquitSpace
import host.bisquit.space.player.GearSlot
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.item.ItemStack

internal val playerGearTexture = BisquitSpace.id("textures/model/player.png")
internal val thermalGlowTexture = BisquitSpace.id("textures/misc/thermal_padding_0.png")

internal data class TankAppearance(val texture: ResourceLocation, val textureU: Int, val galaxySpace: Boolean = false)

internal fun tankAppearance(stack: ItemStack): TankAppearance? = when (itemId(stack)) {
    "light_oxygen_tank" -> TankAppearance(playerGearTexture, 4)
    "medium_oxygen_tank" -> TankAppearance(playerGearTexture, 16)
    "heavy_oxygen_tank", "infinite_oxygen" -> TankAppearance(playerGearTexture, 28)
    "oxygen_tank_4", "oxygen_tank_5", "oxygen_tank_6", "oxygen_tank_epp_1" ->
        TankAppearance(BisquitSpace.id("textures/model/${itemId(stack)}.png"), 0, true)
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
    BisquitSpace.id("textures/model/parachute/$it.png")
}

internal fun thermalTexture(stack: ItemStack): ResourceLocation? = when (itemId(stack)) {
    "thermal_padding_helmet", "thermal_padding_chestplate", "thermal_padding_leggings", "thermal_padding_boots" ->
        BisquitSpace.id("textures/misc/thermal_padding_1.png")
    "isothermal_helmet", "isothermal_chestplate", "isothermal_leggings", "isothermal_boots" ->
        BisquitSpace.id("textures/misc/thermal_padding_t2_1.png")
    "thermal_helm_tier_3", "thermal_chestplate_tier_3", "thermal_leggings_tier_3", "thermal_boots_tier_3" ->
        BisquitSpace.id("textures/model/armor/thermal_padding_t3_1.png")
    "thermal_helm_tier_4", "thermal_chestplate_tier_4", "thermal_leggings_tier_4", "thermal_boots_tier_4" ->
        BisquitSpace.id("textures/model/armor/thermal_padding_t4_1.png")
    else -> null
}

internal fun gearTexture(slot: GearSlot, stack: ItemStack): ResourceLocation? = when (slot) {
    GearSlot.MASK -> if (itemId(stack) == "oxygen_mask") BisquitSpace.id("textures/model/oxygen.png") else null
    GearSlot.GEAR -> if (itemId(stack) == "oxygen_gear") playerGearTexture else null
    GearSlot.FREQUENCY_MODULE -> if (itemId(stack) == "frequency_module") BisquitSpace.id("textures/model/frequency_module.png") else null
    GearSlot.SHIELD_CONTROLLER -> if (itemId(stack) in listOf("shield_controller", "temp_shield_control"))
        BisquitSpace.id("textures/misc/shield.png") else null
    GearSlot.LEFT_TANK, GearSlot.RIGHT_TANK -> tankAppearance(stack)?.texture
    GearSlot.PARACHUTE -> parachuteTexture(stack)
    else -> thermalTexture(stack)
}

internal enum class SuitAppearance { SPACE_SUIT, LIGHT_SUIT, JETPACK }

internal fun suitAppearance(stack: ItemStack) = when (itemId(stack)) {
    "space_suit_head", "space_suit_chest", "space_suit_legs", "space_suit_feet" -> SuitAppearance.SPACE_SUIT
    "space_suit_light_head", "space_suit_light_chest", "space_suit_light_legs", "space_suit_light_feet" -> SuitAppearance.LIGHT_SUIT
    "jetpack" -> SuitAppearance.JETPACK
    else -> null
}

private fun itemId(stack: ItemStack): String? {
    if (stack.isEmpty) return null
    val id = BuiltInRegistries.ITEM.getKey(stack.item)
    return id.path.takeIf { id.namespace == BisquitSpace.ID }
}
