package host.bisquit.foundation.weather

import net.neoforged.neoforge.common.ModConfigSpec

object WeatherConfig {
    private val builder = ModConfigSpec.Builder()
    val damage = builder.translation("config.foundation.weather.enableWeatherDamage")
        .comment("Enable damage from dust storms and toxic rain.").define("weather.enableWeatherDamage", true)
    val stormDamageRate = builder.translation("config.foundation.weather.stormDamageRate")
        .comment("Damage multiplier for dust storms.").defineInRange("weather.stormDamageRate", 1.0, 0.0, Double.MAX_VALUE)
    val toxicRainDamageRate = builder.translation("config.foundation.weather.toxicRainDamageRate")
        .comment("Damage multiplier for Titan's toxic rain.").defineInRange("weather.toxicRainDamageRate", 1.0, 0.0, Double.MAX_VALUE)
    val extraWeather = builder.translation("config.foundation.weather.enableExtraWeatherOnBodies")
        .comment("Enable Ceres meteoric rain.").define("weather.enableExtraWeatherOnBodies", true)
    val SPEC: ModConfigSpec = builder.build()
}
