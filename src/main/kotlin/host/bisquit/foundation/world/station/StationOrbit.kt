package host.bisquit.foundation.world.station

import com.mojang.serialization.Codec
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.space.CelestialBodies
import host.bisquit.foundation.space.CelestialBody
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceKey
import net.minecraft.resources.Identifier
import net.minecraft.tags.TagKey
import net.minecraft.util.StringRepresentable
import net.minecraft.world.item.Items
import net.minecraft.world.item.crafting.Ingredient
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.neoforged.neoforge.common.crafting.CompoundIngredient
import net.neoforged.neoforge.common.crafting.SizedIngredient

/**
 * The orbits stations can be built in, one shared dimension each. [fallHeight] is the Y below which anything drops to
 * [planet]; [hull] and [window] are what the starting platform is built from; [cost] is the station recipe.
 */
enum class StationOrbit(
    val planet: ResourceKey<CelestialBody>,
    val body: ResourceKey<CelestialBody>,
    val fallHeight: Int,
    private val hullId: String,
    private val windowId: String?,
    private val extraCost: () -> List<SizedIngredient>,
) : StringRepresentable {
    OVERWORLD(CelestialBodies.OVERWORLD, CelestialBodies.OVERWORLD_STATION, 30, "tin_decoration_block_2", null, {
        listOf(SizedIngredient(ingots("aluminum"), 16))
    }),
    MARS(CelestialBodies.MARS, CelestialBodies.MARS_STATION, 20, "copper_decoration_block_1", "vacuum_glass", {
        listOf(SizedIngredient(CompoundIngredient.of(ingots("desh"),
            Ingredient.of(BuiltInRegistries.ITEM.getValue(Foundation.id("desh_ingot")))), 64),
            item("heavy_duty_plate_tier_4", 10), item("hematite", 10))
    }),
    VENUS(CelestialBodies.VENUS, CelestialBodies.VENUS_STATION, 30, "tin_decoration_block_2", null, {
        listOf(SizedIngredient(ingots("copper"), 64), item("heavy_duty_plate_tier_4", 10), item("hematite", 10))
    }),
    ;

    val dimension: ResourceKey<Level> = ResourceKey.create(Registries.DIMENSION, body.identifier())

    val hull: Block get() = BuiltInRegistries.BLOCK.getValue(Foundation.id(hullId))
    val window: Block get() = windowId?.let { BuiltInRegistries.BLOCK.getValue(Foundation.id(it)) } ?: Blocks.GLASS_PANE

    val cost: List<SizedIngredient>
        get() = listOf(SizedIngredient(ingots("tin"), 32), item("advanced_wafer", 1), SizedIngredient.of(Items.IRON_INGOT, 24)) + extraCost()

    override fun getSerializedName() = name.lowercase()

    companion object {
        val CODEC: Codec<StationOrbit> = StringRepresentable.fromEnum(::values)

        fun around(planet: ResourceKey<CelestialBody>) = entries.find { it.planet == planet }
        fun forDimension(dimension: ResourceKey<Level>) = entries.find { it.dimension == dimension }

        private fun ingots(metal: String): Ingredient =
            Ingredient.of(BuiltInRegistries.ITEM.getOrThrow(TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("c", "ingots/$metal"))))
        private fun item(id: String, count: Int) = SizedIngredient.of(BuiltInRegistries.ITEM.getValue(Foundation.id(id)), count)
    }
}
