package host.bisquit.foundation.admin

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.crafting.CraftingFeature
import host.bisquit.foundation.crafting.UnlockedSchematics
import host.bisquit.foundation.space.CelestialBodies
import host.bisquit.foundation.space.celestialBodies
import host.bisquit.foundation.world.travel.Arrivals
import host.bisquit.foundation.world.travel.Journeys
import host.bisquit.foundation.world.travel.RocketCargo
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.alchemy.PotionContents
import net.minecraft.world.item.alchemy.Potions
import net.neoforged.neoforge.event.entity.player.PlayerEvent

/** A first challenge arrival uses the usual asteroid pod, cargo hold and schematic attachment. */
internal object ChallengeStart {
    fun onLogin(event: PlayerEvent.PlayerLoggedInEvent) {
        val player = event.entity as? ServerPlayer ?: return
        if (!AdminConfig.challenge(8) || player.persistentData.getBoolean("foundation:challenge_started") ||
            UnlockedSchematics.of(player).pages.isNotEmpty()) return
        val destination = player.registryAccess().celestialBodies.getHolderOrThrow(CelestialBodies.ASTEROIDS).value().destination ?: return
        val level = player.server.getLevel(destination.dimension) ?: return
        val landing = Arrivals.of(CelestialBodies.ASTEROIDS).landing(level, player.position(), player.random)
        player.persistentData.putBoolean("foundation:challenge_started", true)
        val pages = setOf("tier_2_rocket", "tier_2_rocket_gc", "tier_3_rocket_gc", "astro_miner").map(Foundation::id).toSet()
        player.setData(CraftingFeature.schematics, UnlockedSchematics(pages))
        player.syncData(CraftingFeature.schematics)
        Journeys.travel(player, RocketCargo(supplies(), 1000), landing)
        player.setRespawnPosition(level.dimension(), BlockPos.containing(landing.position), 0f, true, false)
    }

    fun supplies() = listOf(
        item("oxygen_mask"), item("oxygen_gear"), item("medium_oxygen_tank"), item("heavy_oxygen_tank"), item("heavy_oxygen_tank"),
        item("liquid_oxygen_canister"), item("liquid_oxygen_canister"), item("liquid_oxygen_canister"),
        item("atmospheric_valve", 32), ItemStack(Items.GLASS_PANE, 16), ItemStack(Items.BIRCH_PLANKS, 32),
        item("desh_ingot", 16), item("basic_wafer", 8), item("solar_panel", 2), item("dehydrated_apple", 16),
        ItemStack(Items.EGG, 12), ItemStack(Items.COW_SPAWN_EGG, 2),
        PotionContents.createItemStack(Items.POTION, Potions.LONG_NIGHT_VISION).copyWithCount(4),
        item("cryogenic_chamber"), item("tier_3_rocket_cargo_36"),
    )

    private fun item(id: String, count: Int = 1) = ItemStack(BuiltInRegistries.ITEM.get(Foundation.id(id)), count)
}
