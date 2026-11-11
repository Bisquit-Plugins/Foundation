package host.bisquit.space.weather

import host.bisquit.space.BisquitSpace
import net.minecraft.resources.ResourceLocation
import net.minecraft.util.RandomSource

enum class WeatherKind { DUST_STORM, FROZEN_STORM, METEORIC_RAIN, RAIN, ACID_RAIN, LIGHTNING_STORM }

/** Tick ranges are inclusive. Timed weather starts with certainty when its clear timer expires. */
data class WeatherDescription(
    val kind: WeatherKind,
    val initialClear: Int?,
    val duration: IntRange,
    val clearDuration: IntRange = 12000..179999,
    val maximumIntensity: Float = 1f,
    val intensityStep: Float = .01f,
    val startBoundary: Int = 0,
    val stopBoundary: Int = 0,
    val variableIntensity: Boolean = false,
    val frequency: Double = 1.0,
) {
    fun initialState(random: RandomSource) = StormState(untilNext = initialClear ?: clearDuration.sample(random))
}

enum class LightningFrequency {
    BARNARDA_C, TAUCETI_F;

    fun denominator(rain: Float, thunder: Float) = when (this) {
        BARNARDA_C -> if (thunder > 0f) 1000 else 0
        TAUCETI_F -> if (thunder > 0f) 2000 else if (rain > .2f) 1000 else 0
    }
}

data class BodyWeather(
    val weather: List<WeatherDescription> = emptyList(),
    val lightning: LightningFrequency? = null,
    val ambientLightning: Boolean = false,
    val extraWeather: Boolean = false,
    val vanilla: Boolean = false,
)

/** WeatherData, the body providers, and the three AsmodeusCore calculateWeather functions. */
object WeatherTable {
    val dust = WeatherDescription(WeatherKind.DUST_STORM, 72000, 12000..35999)
    val frozen = WeatherDescription(WeatherKind.FROZEN_STORM, 120000, 12000..17999)
    val meteoric = WeatherDescription(WeatherKind.METEORIC_RAIN, 120000, 6000..11999, maximumIntensity = 0f, intensityStep = 0f, stopBoundary = 1)
    val rain = WeatherDescription(WeatherKind.RAIN, null, 12000..23999, startBoundary = 1, stopBoundary = 1)
    val toxicRain = rain.copy(kind = WeatherKind.ACID_RAIN)
    val thunder = WeatherDescription(WeatherKind.LIGHTNING_STORM, null, 3600..15599, startBoundary = 1, stopBoundary = 1)
    val venusRain = WeatherDescription(
        WeatherKind.ACID_RAIN, 100, 1000..4599, 1000..2999, .6f, .004f,
        startBoundary = 1, stopBoundary = 1, variableIntensity = true,
    )

    val bodies: Map<ResourceLocation, BodyWeather> = buildMap {
        for (id in listOf(
            "sol_system", "sun", "overworld_station", "moon", "mars_station", "venus_station", "asteroids",
            "mercury", "jupiter", "saturn", "uranus", "neptune", "pluto", "haumea", "kuiper_belt",
            "phobos", "deimos", "io", "europa", "ganymede", "callisto", "mimas", "enceladus", "tethys",
            "dione", "rhea", "iapetus", "miranda", "ariel", "umbriel", "titania", "oberon", "proteus",
            "triton", "charon", "acentauri_system", "centauri_a", "centauri_b", "proxima_system", "proxima",
            "proxima_c", "proxima_d", "barnards_system", "barnarda_a", "barnarda_b", "barnarda_b1",
            "barnarda_c2", "barnarda_d", "barnarda_e", "tauceti_system", "tauceti", "tauceti_e", "tauceti_g", "tauceti_h",
        )) put(BisquitSpace.id(id), BodyWeather())
        put(BisquitSpace.id("overworld"), BodyWeather(listOf(rain, thunder), vanilla = true))
        put(BisquitSpace.id("mars"), BodyWeather(listOf(dust)))
        put(BisquitSpace.id("barnarda_c1"), BodyWeather(listOf(frozen)))
        put(BisquitSpace.id("ceres"), BodyWeather(listOf(meteoric), extraWeather = true))
        put(BisquitSpace.id("titan"), BodyWeather(listOf(toxicRain, thunder)))
        put(BisquitSpace.id("venus"), BodyWeather(listOf(venusRain), ambientLightning = true))
        put(BisquitSpace.id("proxima_b"), BodyWeather(listOf(rain, thunder)))
        put(BisquitSpace.id("barnarda_c"), BodyWeather(listOf(rain, thunder), LightningFrequency.BARNARDA_C))
        put(BisquitSpace.id("tauceti_f"), BodyWeather(listOf(rain, thunder), LightningFrequency.TAUCETI_F))
    }
}

internal fun IntRange.sample(random: RandomSource) = first + random.nextInt(last - first + 1)
