package host.bisquit.space.space

import host.bisquit.space.BisquitSpace
import net.minecraft.core.Holder
import net.minecraft.core.Registry
import net.minecraft.core.RegistryAccess
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceKey
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.Level
import java.util.Collections
import java.util.Optional
import java.util.WeakHashMap

/** The `bisquitspace:celestial_body` registry and the bodies code refers to by name. */
object CelestialBodies {
    val REGISTRY: ResourceKey<Registry<CelestialBody>> = ResourceKey.createRegistryKey(BisquitSpace.id("celestial_body"))

    val SOL_SYSTEM = key("sol_system")
    val SUN = key("sun")
    val OVERWORLD = key("overworld")
    val OVERWORLD_STATION = key("overworld_station")
    val MOON = key("moon")
    val MARS = key("mars")
    val MARS_STATION = key("mars_station")
    val VENUS = key("venus")
    val VENUS_STATION = key("venus_station")
    val ASTEROIDS = key("asteroids")

    private fun key(name: String): ResourceKey<CelestialBody> = ResourceKey.create(REGISTRY, BisquitSpace.id(name))
}

/** Every celestial body loaded on this server or sent to this client. */
val RegistryAccess.celestialBodies: Registry<CelestialBody> get() = registryOrThrow(CelestialBodies.REGISTRY)

/** The body this level is the destination of, or null for dimensions outside space such as the Nether. */
val Level.celestialBody: Holder.Reference<CelestialBody>? get() =
    if (this is ServerLevel) levelBodies.getOrPut(this) {
        Optional.ofNullable(registryAccess().celestialBodies.forDimension(dimension()))
    }.orElse(null) else registryAccess().celestialBodies.forDimension(dimension())

private val levelBodies = Collections.synchronizedMap(WeakHashMap<ServerLevel, Optional<Holder.Reference<CelestialBody>>>())

fun Registry<CelestialBody>.forDimension(dimension: ResourceKey<Level>): Holder.Reference<CelestialBody>? =
    holders().filter { it.value().destination?.dimension == dimension }.findFirst().orElse(null)

fun Registry<CelestialBody>.parentOf(body: CelestialBody): Holder.Reference<CelestialBody>? =
    body.parent?.let { getHolder(it).orElse(null) }

fun Registry<CelestialBody>.childrenOf(body: ResourceKey<CelestialBody>): List<Holder.Reference<CelestialBody>> =
    holders().filter { it.value().parent == body }.toList()

/** Localized name, from `celestial_body.<namespace>.<path>`. */
val ResourceKey<CelestialBody>.displayName: Component get() = Component.translatable(location().toLanguageKey("celestial_body"))
