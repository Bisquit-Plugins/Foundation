package host.bisquit.space.map.client

import host.bisquit.space.map.MapBodies
import host.bisquit.space.map.MapBody
import host.bisquit.space.map.MapRole
import host.bisquit.space.space.CelestialBody.Kind
import host.bisquit.space.space.Environment
import host.bisquit.space.space.Star
import net.minecraft.network.chat.Component
import kotlin.math.roundToInt

internal fun mapText(key: String, vararg args: String): Component = Component.translatable("gui.bisquitspace.map.$key", *args)

/**
 * One line of the info panel. Normal mode draws it [y] below the panel's first line. Small mode splits the panel into
 * pages and draws it [smallY] below the page top on [page], or on every page when [page] is null.
 */
internal data class InfoLine(val text: Component, val y: Int, val page: Int?, val smallY: Int, val header: Boolean = false)

internal object BodyInfo {
    const val PAGES = 3

    fun lines(body: MapBody, bodies: MapBodies): List<InfoLine> {
        val star = body.body.star
        val generalPage = if (star != null) null else 0
        val lines = mutableListOf(
            InfoLine(mapText("general_information"), 0, generalPage, 0, header = true),
            InfoLine(labelled("type", typeOf(body)), 10, generalPage, 10),
            InfoLine(labelled("class", classOf(body)), 20, generalPage, 20),
        )
        val environment = body.body.environment
        if (environment != null) lines += environmentLines(environment)
        when {
            body.role == MapRole.STAR -> lines += InfoLine(labelled("planets", "${bodies.childrenOf(body).size}"), 38, null, 39)
            body.role == MapRole.PLANET && star == null -> {
                val moons = labelled("moons", "${bodies.listedUnder(body).size}")
                lines += if (environment == null) InfoLine(moons, 38, null, 39) else InfoLine(moons, 208, 2, 70)
            }
        }
        return lines
    }

    private fun environmentLines(environment: Environment): List<InfoLine> {
        val atmosphere = environment.atmosphere
        val gravity = if (environment.zeroGravity) 0 else (environment.gravity * 100).roundToInt()
        val day = environment.dayLength
        val temperature = if (environment.temperature == 0f) 30f else environment.temperature * 30
        val solar = ((environment.solarEnergy - 1) * 1000).roundToInt() / 10f
        val gases = atmosphere.gases.joinToString(", ") { gas -> gas.name.lowercase().replace('_', ' ').replaceFirstChar(Char::uppercaseChar) }
        return listOf(
            InfoLine(mapText("physical_parameters"), 40, 0, 40, header = true),
            InfoLine(labelled("gravity", "$gravity%"), 50, 0, 50),
            InfoLine(labelled("day_length", "${day / 1000}h ${day % 1000 * 60 / 1000}m"), 60, 0, 60),
            InfoLine(mapText("atmospheric_parameters"), 82, 1, 0, header = true),
            InfoLine(labelled("pressure", "${atmosphere.pressure} P"), 92, 1, 10),
            InfoLine(labelled("temperature", "$temperature C"), 102, 1, 20),
            InfoLine(labelled("solar_energy", "$solar%"), 124, 1, 40),
            InfoLine(labelled("wind", "${atmosphere.wind} W/l"), 134, 1, 50),
            InfoLine(labelled("solar_radiation", yesNo(environment.radiation)), 144, 1, 60),
            InfoLine(mapText("atmosphere_composition"), 166, 2, 0, header = true),
            InfoLine(labelled("breathable", yesNo(atmosphere.breathable)), 176, 2, 10),
            InfoLine(labelled("corrosive", yesNo(atmosphere.corrosive)), 186, 2, 20),
            InfoLine(if (gases.isEmpty()) mapText("no_atmosphere") else Component.literal(gases), 196, 2, 30),
        )
    }

    fun typeOf(body: MapBody): Component = mapText("body_type." + when {
        body.body.star?.type == Star.Type.BLACK_HOLE -> "black_hole"
        body.body.star != null -> "star"
        body.body.kind == Kind.MOON -> "moon"
        body.body.kind == Kind.STATION -> "satellite"
        else -> "planet"
    })

    /** The star's color and size, or a reachable body's temperature band and surface class, as the original classified them. */
    fun classOf(body: MapBody): Component {
        val star = body.body.star
        if (star != null) {
            val type = if (star.type == Star.Type.BLACK_HOLE) mapText("body_type.black_hole") else mapText("star_type." + star.type.name.lowercase())
            return Component.empty().append(mapText("star_color." + star.color.name.lowercase())).append(" ").append(type)
        }
        val environment = body.body.environment ?: return mapText("unknown")
        if (environment.dayLength == 0L) return mapText("body_class.asteroid")
        val temperature = environment.temperature
        val band = when {
            temperature >= 2f -> "hot"
            temperature >= 1f -> "warm"
            temperature > -1f -> "comfort"
            temperature > -2f -> "cool"
            else -> "cold"
        }
        val surface = when {
            environment.atmosphere.breathable -> "terra"
            environment.atmosphere.gases.isEmpty() -> "selena"
            else -> "desert"
        }
        return Component.empty().append(mapText("temperature_class.$band")).append(" ").append(mapText("body_class.$surface"))
    }

    private fun labelled(key: String, value: Component): Component = Component.empty().append(mapText(key)).append(" ").append(value)

    private fun labelled(key: String, value: String) = labelled(key, Component.literal(value))

    private fun yesNo(value: Boolean) = mapText(if (value) "yes" else "no")
}
