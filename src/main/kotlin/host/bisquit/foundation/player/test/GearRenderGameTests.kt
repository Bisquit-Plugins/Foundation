package host.bisquit.foundation.player.test

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.player.GearSlot
import host.bisquit.foundation.player.client.render.SuitAppearance
import host.bisquit.foundation.player.client.render.gearTexture
import host.bisquit.foundation.player.client.render.parachuteColor
import host.bisquit.foundation.player.client.render.parachuteTexture
import host.bisquit.foundation.player.client.render.suitAppearance
import host.bisquit.foundation.player.client.render.tankAppearance
import host.bisquit.foundation.player.client.render.thermalTexture
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate

@GameTestHolder(Foundation.ID)
@PrefixGameTestTemplate(false)
object GearRenderGameTests {
    @GameTest(template = "empty")
    @JvmStatic
    fun tankModelsAndTextures(helper: GameTestHelper) {
        for ((id, u) in mapOf("light_oxygen_tank" to 4, "medium_oxygen_tank" to 16, "heavy_oxygen_tank" to 28, "infinite_oxygen" to 28)) {
            val appearance = tankAppearance(stack(id))
            helper.assertTrue(appearance?.texture == Foundation.id("textures/model/player.png") &&
                appearance.textureU == u && !appearance.galaxySpace, "$id must use the original player texture and tank UV $u")
        }
        for (id in listOf("oxygen_tank_4", "oxygen_tank_5", "oxygen_tank_6", "oxygen_tank_epp_1")) {
            val appearance = tankAppearance(stack(id))
            helper.assertTrue(appearance?.texture == Foundation.id("textures/model/$id.png") &&
                appearance.textureU == 0 && appearance.galaxySpace, "$id must use the GalaxySpace tank model and its own texture")
        }
        helper.succeed()
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun parachuteColors(helper: GameTestHelper) {
        val colors = mapOf(
            "parachute" to "plain", "black_parachute" to "black", "light_blue_parachute" to "blue",
            "lime_parachute" to "lime", "brown_parachute" to "brown", "blue_parachute" to "darkblue",
            "gray_parachute" to "darkgray", "green_parachute" to "darkgreen", "light_gray_parachute" to "gray",
            "magenta_parachute" to "magenta", "orange_parachute" to "orange", "pink_parachute" to "pink",
            "purple_parachute" to "purple", "red_parachute" to "red", "cyan_parachute" to "teal", "yellow_parachute" to "yellow",
        )
        for ((id, color) in colors) {
            val parachute = stack(id)
            helper.assertTrue(parachuteColor(parachute) == color &&
                parachuteTexture(parachute) == Foundation.id("textures/model/parachute/$color.png"), "$id must render the $color parachute")
        }
        helper.succeed()
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun thermalPaddingTiers(helper: GameTestHelper) {
        val tiers = mapOf(
            "textures/misc/thermal_padding_1.png" to listOf("thermal_padding_helmet", "thermal_padding_chestplate", "thermal_padding_leggings",
                "thermal_padding_boots"),
            "textures/misc/thermal_padding_t2_1.png" to listOf("isothermal_helmet", "isothermal_chestplate", "isothermal_leggings", "isothermal_boots"),
            "textures/model/armor/thermal_padding_t3_1.png" to listOf("thermal_helm_tier_3", "thermal_chestplate_tier_3", "thermal_leggings_tier_3",
                "thermal_boots_tier_3"),
            "textures/model/armor/thermal_padding_t4_1.png" to listOf("thermal_helm_tier_4", "thermal_chestplate_tier_4", "thermal_leggings_tier_4",
                "thermal_boots_tier_4"),
        )
        for ((texture, items) in tiers) for (id in items) {
            helper.assertTrue(thermalTexture(stack(id)) == Foundation.id(texture), "$id must use $texture")
        }
        helper.succeed()
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun otherGearAndEmptySlots(helper: GameTestHelper) {
        for ((slot, id, texture) in listOf(
            Triple(GearSlot.MASK, "oxygen_mask", "textures/model/oxygen.png"),
            Triple(GearSlot.GEAR, "oxygen_gear", "textures/model/player.png"),
            Triple(GearSlot.FREQUENCY_MODULE, "frequency_module", "textures/model/frequency_module.png"),
            Triple(GearSlot.SHIELD_CONTROLLER, "shield_controller", "textures/misc/shield.png"),
            Triple(GearSlot.SHIELD_CONTROLLER, "temp_shield_control", "textures/misc/shield.png"),
        )) {
            helper.assertTrue(gearTexture(slot, stack(id)) == Foundation.id(texture), "$id must render in $slot with $texture")
        }
        for (slot in GearSlot.entries) {
            helper.assertTrue(gearTexture(slot, ItemStack.EMPTY) == null, "An empty $slot must draw nothing")
            helper.assertTrue(gearTexture(slot, ItemStack(Items.STONE)) == null, "An unrelated item must draw nothing in $slot")
        }
        helper.assertTrue(tankAppearance(ItemStack.EMPTY) == null && parachuteColor(ItemStack.EMPTY) == null &&
            thermalTexture(ItemStack.EMPTY) == null && suitAppearance(ItemStack.EMPTY) == null, "Empty equipment must select no model")
        for (part in listOf("head", "chest", "legs", "feet")) {
            helper.assertTrue(suitAppearance(stack("space_suit_$part")) == SuitAppearance.SPACE_SUIT, "Space suit $part must use its OBJ")
            helper.assertTrue(suitAppearance(stack("space_suit_light_$part")) == SuitAppearance.LIGHT_SUIT, "Light suit $part must use the armor model")
        }
        helper.assertTrue(suitAppearance(stack("jetpack")) == SuitAppearance.JETPACK, "Jetpack must use its OBJ")
        helper.succeed()
    }

    private fun stack(id: String): ItemStack {
        val item = BuiltInRegistries.ITEM.get(Foundation.id(id))
        check(item != Items.AIR) { "Missing gear item $id" }
        return ItemStack(item)
    }
}
