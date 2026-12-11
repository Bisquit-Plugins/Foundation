package host.bisquit.foundation.survival

import com.mojang.serialization.Codec
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.content.oxygen
import host.bisquit.foundation.player.GearInventory
import host.bisquit.foundation.player.PlayerFeature
import net.minecraft.core.registries.Registries
import net.minecraft.tags.TagKey
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.neoforged.neoforge.registries.datamaps.DataMapType

/** Item and entity tags that decide who the environment can hurt, and the thermal padding data map. */
object Protection {
    /** A full set worn as armor protects from high atmospheric pressure. */
    val PRESSURIZED = itemTag("pressurized")

    /** A full set worn as armor protects from solar radiation. */
    val RADIATION_PROOF = itemTag("radiation_proof")

    /** Armor a corrosive atmosphere does not wear down. */
    val CORROSION_RESISTANT = itemTag("corrosion_resistant")

    /** Oxygen tanks that never run out. */
    val INFINITE_OXYGEN = itemTag("infinite_oxygen")

    /** Oxygen tanks that refill themselves in breathable air. */
    val RECHARGING_OXYGEN = itemTag("recharging_oxygen")

    /** Shield controllers that wear out after [SurvivalFeature.SHIELD_SECONDS] seconds in a corrosive atmosphere. */
    val TEMPORARY_SHIELD = itemTag("temporary_shield")

    /** Mobs that live without air. */
    val BREATHLESS: TagKey<EntityType<*>> = TagKey.create(Registries.ENTITY_TYPE, Foundation.id("breathless"))

    /** Vehicles whose passengers are protected from vacuum, radiation and pressure, such as rockets and landers. */
    val LIFE_SUPPORT: TagKey<EntityType<*>> = TagKey.create(Registries.ENTITY_TYPE, Foundation.id("life_support"))

    /** Thermal padding tier: 1 for Galacticraft's padding, 2 for Venus isothermal padding, 3 and 4 for GalaxySpace's. */
    val THERMAL_PADDING: DataMapType<Item, Int> =
        DataMapType.builder(Foundation.id("thermal_padding"), Registries.ITEM, Codec.INT).synced(Codec.INT, false).build()

    private val ARMOR = EquipmentSlot.entries.filter { it.type == EquipmentSlot.Type.HUMANOID_ARMOR }

    fun wearsFullSet(player: Player, tag: TagKey<Item>) = ARMOR.all { player.getItemBySlot(it).`is`(tag) }

    fun lifeSupported(player: Player) = player.vehicle?.`is`(LIFE_SUPPORT) == true

    fun thermalStrength(stack: ItemStack): Int = stack.item.builtInRegistryHolder().getData(THERMAL_PADDING) ?: 0

    fun hasOxygen(tank: ItemStack) = !tank.isEmpty && (tank.`is`(INFINITE_OXYGEN) || tank.oxygen > 0)

    private fun itemTag(name: String): TagKey<Item> = TagKey.create(Registries.ITEM, Foundation.id(name))
}

/** The player's gear slots. `PlayerGear.inventory` only takes server players, and the rules also run on test players. */
internal fun gear(player: Player): GearInventory = player.getData(PlayerFeature.gear)
