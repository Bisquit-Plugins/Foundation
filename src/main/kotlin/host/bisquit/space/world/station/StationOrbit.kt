package host.bisquit.space.world.station

import com.mojang.serialization.Codec
import host.bisquit.space.BisquitSpace
import host.bisquit.space.space.CelestialBodies
import host.bisquit.space.space.CelestialBody
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceKey
import net.minecraft.resources.ResourceLocation
import net.minecraft.tags.TagKey
import net.minecraft.util.StringRepresentable
import net.minecraft.world.item.Items
import net.minecraft.world.item.crafting.Ingredient
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.neoforged.neoforge.common.crafting.SizedIngredient
import net.neoforged.neoforge.common.crafting.CompoundIngredient

/**
 * The orbits stations can be built in, one shared dimension each. [fallHeight] is the Y below which anything drops to
 * [planet]; [hull] and [window] are what the starting platform is built from; [cost] is the 1.12 station recipe
 * (GalacticraftCore's for the Overworld, GalaxySpace's for Mars and Venus).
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
        listOf(SizedIngredient.of(ingots("aluminum"), 16))
    }),
    MARS(CelestialBodies.MARS, CelestialBodies.MARS_STATION, 20, "copper_decoration_block_1", "vacuum_glass", {
        listOf(SizedIngredient(CompoundIngredient.of(Ingredient.of(ingots("desh")),
            Ingredient.of(BuiltInRegistries.ITEM.get(BisquitSpace.id("desh_ingot")))), 64),
            item("heavy_duty_plate_tier_4", 10), item("hematite", 10))
    }),
    VENUS(CelestialBodies.VENUS, CelestialBodies.VENUS_STATION, 30, "tin_decoration_block_2", null, {
        listOf(SizedIngredient.of(ingots("copper"), 64), item("heavy_duty_plate_tier_4", 10), item("hematite", 10))
    }),
    ;

    val dimension: ResourceKey<Level> = ResourceKey.create(Registries.DIMENSION, body.location())

    val hull: Block get() = BuiltInRegistries.BLOCK.get(BisquitSpace.id(hullId))
    val window: Block get() = windowId?.let { BuiltInRegistries.BLOCK.get(BisquitSpace.id(it)) } ?: Blocks.GLASS_PANE

    val cost: List<SizedIngredient>
        get() = listOf(SizedIngredient.of(ingots("tin"), 32), item("advanced_wafer", 1), SizedIngredient.of(Items.IRON_INGOT, 24)) + extraCost()

    override fun getSerializedName() = name.lowercase()

    companion object {
        val CODEC: Codec<StationOrbit> = StringRepresentable.fromEnum(::values)

        fun around(planet: ResourceKey<CelestialBody>) = entries.find { it.planet == planet }
        fun forBody(body: ResourceKey<CelestialBody>) = entries.find { it.body == body }
        fun forDimension(dimension: ResourceKey<Level>) = entries.find { it.dimension == dimension }

        private fun ingots(metal: String) = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "ingots/$metal"))
        private fun item(id: String, count: Int) = SizedIngredient.of(BuiltInRegistries.ITEM.get(BisquitSpace.id(id)), count)
    }
}
