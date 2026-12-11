package host.bisquit.foundation.space

import com.mojang.serialization.Codec
import com.mojang.serialization.DataResult
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.core.Holder
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceKey
import net.minecraft.resources.Identifier
import net.minecraft.sounds.SoundEvent
import net.minecraft.util.Util
import net.minecraft.world.level.Level
import net.minecraft.world.phys.Vec2
import net.minecraft.world.phys.Vec3
import java.util.Optional
import kotlin.jvm.optionals.getOrNull

/**
 * A star system, star, planet, asteroid belt, moon or space station. Bodies are datapack entries in
 * `data/<namespace>/foundation/celestial_body/<id>.json`, synced to clients. Look them up with the
 * functions in `CelestialBodies.kt`.
 *
 * Map values ([orbit], [galaxyPosition], [size], [icon], [ringColor], [star]) are what the celestial map draws.
 * Everything that applies inside a dimension lives in [destination].
 */
data class CelestialBody(
    val kind: Kind,
    /** A system for stars, a star for planets and belts, a planet for moons and stations. Null only for systems. */
    val parent: ResourceKey<CelestialBody>?,
    /** Null for systems and for the star at the center of a system. */
    val orbit: Orbit?,
    /** Systems only: position on the galaxy map. */
    val galaxyPosition: Vec3?,
    /** Map size relative to the Overworld. */
    val size: Float,
    val icon: Identifier?,
    /** RGB color of the orbit ring on the map. */
    val ringColor: Int,
    val star: Star?,
    /** Present when rockets can travel here. */
    val destination: Destination?,
    val surfaceClass: SurfaceClass? = null,
    val hasDungeons: Boolean = false,
) {
    val reachable get() = destination != null
    val tier get() = destination?.tier
    val environment get() = destination?.environment

    enum class Kind { SYSTEM, STAR, PLANET, ASTEROID_BELT, MOON, STATION }
    enum class SurfaceClass { SELENA, DESERT, TERRA, OCEANIDE, GASGIANT, ICEGIANT, ASTEROID, TITAN, ICEWORLD }

    companion object {
        val CODEC: Codec<CelestialBody> = RecordCodecBuilder.create { i ->
            i.group(
                enumCodec<Kind>().fieldOf("kind").forGetter(CelestialBody::kind),
                ResourceKey.codec(CelestialBodies.REGISTRY).nullableField("parent", CelestialBody::parent),
                Orbit.CODEC.nullableField("orbit", CelestialBody::orbit),
                Vec3.CODEC.nullableField("galaxy_position", CelestialBody::galaxyPosition),
                Codec.FLOAT.optionalFieldOf("size", 1f).forGetter(CelestialBody::size),
                Identifier.CODEC.nullableField("icon", CelestialBody::icon),
                HEX_COLOR.optionalFieldOf("ring_color", 0xFFFFFF).forGetter(CelestialBody::ringColor),
                Star.CODEC.nullableField("star", CelestialBody::star),
                Destination.CODEC.nullableField("destination", CelestialBody::destination),
                enumCodec<SurfaceClass>().nullableField("surface_class", CelestialBody::surfaceClass),
                Codec.BOOL.optionalFieldOf("has_dungeons", false).forGetter(CelestialBody::hasDungeons),
            ).apply(i) { kind, parent, orbit, galaxyPosition, size, icon, ringColor, star, destination, surfaceClass, hasDungeons ->
                CelestialBody(
                    kind, parent.getOrNull(), orbit.getOrNull(), galaxyPosition.getOrNull(), size, icon.getOrNull(), ringColor,
                    star.getOrNull(), destination.getOrNull(), surfaceClass.getOrNull(), hasDungeons,
                )
            }
        }
    }
}

/**
 * Position on the map around the parent. [distance] is in map units where the Overworld's is 1 for planets;
 * moons and stations use their own, larger scale. [period] is the time for one orbit relative to the
 * Overworld's year (negative orbits backwards) and [phase] the starting angle in radians. The orbit ellipse is
 * the circle scaled by [stretch] and shifted by [offset].
 */
data class Orbit(val distance: Float, val period: Float, val phase: Float, val stretch: Vec2, val offset: Vec2) {
    companion object {
        val CODEC: Codec<Orbit> = RecordCodecBuilder.create { i ->
            i.group(
                Codec.FLOAT.fieldOf("distance").forGetter(Orbit::distance),
                Codec.FLOAT.fieldOf("period").forGetter(Orbit::period),
                Codec.FLOAT.optionalFieldOf("phase", 0f).forGetter(Orbit::phase),
                VEC2.optionalFieldOf("stretch", Vec2.ONE).forGetter(Orbit::stretch),
                VEC2.optionalFieldOf("offset", Vec2.ZERO).forGetter(Orbit::offset),
            ).apply(i, ::Orbit)
        }
    }
}

/** Star classification shown on the map, and the distance band around it drawn as the habitable zone. */
data class Star(val type: Type, val color: Color, val habitableZone: ClosedFloatingPointRange<Float>?) {
    enum class Type { SUBDWARF, DWARF, SUBGIANT, GIANT, SUPERGIANT, HYPERGIANT, BLACK_HOLE }
    enum class Color { BROWN, RED, ORANGE, YELLOW, WHITE, LIGHT_BLUE, BLUE }

    companion object {
        val CODEC: Codec<Star> = RecordCodecBuilder.create { i ->
            i.group(
                enumCodec<Type>().fieldOf("type").forGetter(Star::type),
                enumCodec<Color>().fieldOf("color").forGetter(Star::color),
                VEC2.xmap({ it.x..it.y }, { Vec2(it.start, it.endInclusive) }).nullableField("habitable_zone", Star::habitableZone),
            ).apply(i) { type, color, habitableZone -> Star(type, color, habitableZone.getOrNull()) }
        }
    }
}

/**
 * A body rockets can reach: its [dimension], the lowest rocket [tier] that may land there, the Y at which a
 * rocket leaving it reaches space ([exitHeight]) and the rocket fuel use multiplier ([fuelUsage]).
 */
data class Destination(
    val dimension: ResourceKey<Level>,
    val tier: Int,
    val exitHeight: Int,
    val fuelUsage: Float,
    val environment: Environment,
    /** The music pool heard here. Null plays the general `music.space`. */
    val music: Holder<SoundEvent>? = null,
) {
    companion object {
        val CODEC: Codec<Destination> = RecordCodecBuilder.create { i ->
            i.group(
                ResourceKey.codec(Registries.DIMENSION).fieldOf("dimension").forGetter(Destination::dimension),
                Codec.INT.fieldOf("tier").forGetter(Destination::tier),
                Codec.INT.fieldOf("exit_height").forGetter(Destination::exitHeight),
                Codec.FLOAT.fieldOf("fuel_usage").forGetter(Destination::fuelUsage),
                Environment.MAP_CODEC.forGetter(Destination::environment),
                SoundEvent.CODEC.nullableField("music", Destination::music),
            ).apply(i) { dimension, tier, exitHeight, fuelUsage, environment, music ->
                Destination(dimension, tier, exitHeight, fuelUsage, environment, music.getOrNull())
            }
        }
    }
}

/**
 * Physical conditions inside a destination's dimension. Multipliers are relative to the Overworld, where
 * each is 1.
 *
 * Temperature follows the sun when [thermalSwing] is set: at celestial angle `a` it is
 * `temperature + k * thermalSwing * cos(2πa)`, where `k` is `|temperature|`, or 1 when temperature is 0,
 * and never below -9.102.
 */
data class Environment(
    /** Downward acceleration of living entities. */
    val gravity: Float,
    /** Downward acceleration of arrows and other projectiles. */
    val arrowGravity: Float,
    /** Entities float as in orbit, regardless of [gravity]. */
    val zeroGravity: Boolean,
    val fallDamage: Float,
    /**
     * Ticks per day; 0 means the sun stands still. A body with a day has a world clock and a day timeline named after its
     * dimension (vanilla's day stretched to this length), which its dimension type uses as `default_clock` and `timelines`,
     * so sleeping and `/time` there move only that clock.
     */
    val dayLength: Long,
    /** The sun rises in the west. */
    val retrograde: Boolean,
    /** Thermal level: 0 is the Overworld, below is colder, above is hotter. */
    val temperature: Float,
    val thermalSwing: Float,
    /** Solar panel output. */
    val solarEnergy: Float,
    /** Players under open sky build up solar radiation. */
    val radiation: Boolean,
    /** Pressure a submerged player feels per block of water above: `0.1 * waterPressure`. */
    val waterPressure: Float,
    /** A meteor falls near each player about once every `750 * meteorFrequency` ticks; 0 means never. */
    val meteorFrequency: Float,
    val atmosphere: Atmosphere,
) {
    companion object {
        val MAP_CODEC: MapCodec<Environment> = RecordCodecBuilder.mapCodec { i ->
            i.group(
                Codec.FLOAT.fieldOf("gravity").forGetter(Environment::gravity),
                Codec.FLOAT.fieldOf("arrow_gravity").forGetter(Environment::arrowGravity),
                Codec.BOOL.optionalFieldOf("zero_gravity", false).forGetter(Environment::zeroGravity),
                Codec.FLOAT.fieldOf("fall_damage").forGetter(Environment::fallDamage),
                Codec.LONG.fieldOf("day_length").forGetter(Environment::dayLength),
                Codec.BOOL.optionalFieldOf("retrograde", false).forGetter(Environment::retrograde),
                Codec.FLOAT.fieldOf("temperature").forGetter(Environment::temperature),
                Codec.FLOAT.optionalFieldOf("thermal_swing", 0f).forGetter(Environment::thermalSwing),
                Codec.FLOAT.fieldOf("solar_energy").forGetter(Environment::solarEnergy),
                Codec.BOOL.fieldOf("radiation").forGetter(Environment::radiation),
                Codec.FLOAT.optionalFieldOf("water_pressure", 0f).forGetter(Environment::waterPressure),
                Codec.FLOAT.fieldOf("meteor_frequency").forGetter(Environment::meteorFrequency),
                Atmosphere.CODEC.fieldOf("atmosphere").forGetter(Environment::atmosphere),
            ).apply(i, ::Environment)
        }
    }
}

data class Atmosphere(
    /** Main gases, most abundant first. Empty is a vacuum. */
    val gases: List<Gas>,
    val breathable: Boolean,
    /** Surface pressure in Overworld atmospheres. Above 10 harms players without pressure protection. */
    val pressure: Float,
    /** Corrodes armor. */
    val corrosive: Boolean,
    val precipitation: Boolean,
    /** Drives flags and wind turbines. */
    val wind: Float,
    /** Volume of sounds heard outside breathable air: 0 is silence, above 1 also carries farther. */
    val soundVolume: Float,
) {
    enum class Gas { NITROGEN, OXYGEN, CARBON_DIOXIDE, WATER, METHANE, HYDROGEN, HELIUM, ARGON }

    companion object {
        val CODEC: Codec<Atmosphere> = RecordCodecBuilder.create { i ->
            i.group(
                enumCodec<Gas>().listOf().optionalFieldOf("gases", listOf()).forGetter(Atmosphere::gases),
                Codec.BOOL.fieldOf("breathable").forGetter(Atmosphere::breathable),
                Codec.FLOAT.fieldOf("pressure").forGetter(Atmosphere::pressure),
                Codec.BOOL.optionalFieldOf("corrosive", false).forGetter(Atmosphere::corrosive),
                Codec.BOOL.optionalFieldOf("precipitation", false).forGetter(Atmosphere::precipitation),
                Codec.FLOAT.fieldOf("wind").forGetter(Atmosphere::wind),
                Codec.FLOAT.fieldOf("sound_volume").forGetter(Atmosphere::soundVolume),
            ).apply(i, ::Atmosphere)
        }
    }
}

private inline fun <reified E : Enum<E>> enumCodec(): Codec<E> = Codec.STRING.comapFlatMap(
    { name -> enumValues<E>()
        .find { it.name.lowercase() == name }?.let { DataResult.success(it) } ?: DataResult.error { "Unknown ${E::class.simpleName}: $name" } },
    { it.name.lowercase() },
)

/** An optional field for a nullable property. Codecs cannot carry nulls, so the builder sees an [Optional]. */
private fun <O : Any, T : Any> Codec<T>.nullableField(name: String, getter: (O) -> T?): RecordCodecBuilder<O, Optional<T>> =
    optionalFieldOf(name).forGetter { Optional.ofNullable(getter(it)) }

private val VEC2: Codec<Vec2> = Codec.FLOAT.listOf().comapFlatMap(
    { list -> Util.fixedSize(list, 2).map { Vec2(it[0], it[1]) } },
    { listOf(it.x, it.y) },
)

private val HEX_COLOR: Codec<Int> = Codec.STRING.comapFlatMap(
    { text -> text.removePrefix("#").takeIf { it.length == 6 }?.toIntOrNull(16)
        ?.let { DataResult.success(it) } ?: DataResult.error { "Not an #RRGGBB color: $text" } },
    { "#%06X".format(it) },
)
