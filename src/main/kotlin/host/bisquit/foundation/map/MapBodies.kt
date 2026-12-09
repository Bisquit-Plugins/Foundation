package host.bisquit.foundation.map

import host.bisquit.foundation.space.CelestialBody
import host.bisquit.foundation.space.CelestialBody.Kind
import host.bisquit.foundation.space.displayName
import net.minecraft.core.Registry
import net.minecraft.resources.ResourceKey

/** Where a body sits in the map's hierarchy, which decides its orbit scale, icon size and place in the catalog. */
enum class MapRole {
    SYSTEM,

    /** A star at the center of its system. */
    STAR,

    /** Anything orbiting a star: planets, asteroid belts and companion stars. */
    PLANET,

    /** Moons and stations. */
    SATELLITE,
}

class MapBody(val key: ResourceKey<CelestialBody>, val body: CelestialBody) {
    val role = when {
        body.kind == Kind.SYSTEM -> MapRole.SYSTEM
        body.kind == Kind.MOON || body.kind == Kind.STATION -> MapRole.SATELLITE
        body.orbit == null -> MapRole.STAR
        else -> MapRole.PLANET
    }
    val isStation get() = body.kind == Kind.STATION
    val name get() = key.displayName
}

/** The body registry arranged as the map browses it. Children are sorted by orbit distance, systems by id. */
class MapBodies(registry: Registry<CelestialBody>) {
    private val byKey = registry.entrySet().associate { (key, body) -> key to MapBody(key, body) }
    private val children = byKey.values.groupBy { it.body.parent }
        .mapValues { (_, bodies) -> bodies.sortedBy { it.body.orbit?.distance ?: 0f } }

    val all: Collection<MapBody> get() = byKey.values
    val systems = all.filter { it.role == MapRole.SYSTEM }.sortedBy { it.key.identifier().toString() }

    operator fun get(key: ResourceKey<CelestialBody>) = byKey[key]

    fun parentOf(body: MapBody) = body.body.parent?.let(byKey::get)

    fun childrenOf(body: MapBody) = children[body.key].orEmpty()

    fun systemOf(body: MapBody) = generateSequence(body, ::parentOf).firstOrNull { it.role == MapRole.SYSTEM }

    fun mainStar(system: MapBody) = childrenOf(system).firstOrNull { it.role == MapRole.STAR }

    /** What the catalog lists under a system (its planets) or a planet (its moons). */
    fun listedUnder(parent: MapBody): List<MapBody> = when (parent.role) {
        MapRole.SYSTEM -> mainStar(parent)?.let(::childrenOf).orEmpty().filter { it.role == MapRole.PLANET }
        MapRole.PLANET -> childrenOf(parent).filter { it.body.kind == Kind.MOON }
        else -> emptyList()
    }

    fun stationsAround(planet: MapBody) = childrenOf(planet).filter(MapBody::isStation)

    /** Planets of the same system, or moons and stations of the same planet. */
    fun siblingsOf(body: MapBody): List<MapBody> = when (body.role) {
        MapRole.PLANET -> systemOf(body)?.let(::listedUnder).orEmpty()
        MapRole.SATELLITE -> parentOf(body)?.let(::childrenOf).orEmpty()
        else -> emptyList()
    }
}
