package host.bisquit.space.rocket

import host.bisquit.space.admin.AdminConfig
import com.mojang.serialization.Codec
import io.netty.buffer.ByteBuf
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import net.minecraft.util.StringRepresentable

/** How a tier's exhaust looks: Galacticraft's single and double flames, or GalaxySpace-style flame balls. */
sealed interface Exhaust {
    /** Tier 1: one flame of nine particles. */
    data object Single : Exhaust

    /** Cargo rocket: nine flames packed half as tight as tier 1's, from below the hull. */
    data object Cargo : Exhaust

    /** Tier 2: a flame with a larger one behind it and four blue side jets. */
    data object Double : Exhaust

    /** Flames around the nozzle at [angles] degrees, 0.1 of the flame distance out, plus one in the middle when [center]. */
    data class Balls(val angles: List<Float>, val center: Boolean) : Exhaust
}

/** The look of a tier: an OBJ model drawn at [scale], raised by [offsetY] and turned by [yaw] degrees. */
data class RocketModel(val obj: String, val scale: Float, val offsetY: Float, val yaw: Float = 0f)

/**
 * Everything that differs between rocket tiers. One [RocketEntity] class flies all of them.
 *
 * Launched speed ramps as `timeSinceLaunch / 150` up to [maxSpeed] (or [maxSpeedVacuum] where the body has no
 * atmosphere), multiplied by [thrust]. Every `burnInterval / fuelUsage` ticks of flight burn [burn] mB.
 */
enum class RocketTier(
    val tier: Int,
    private val baseFuelCapacity: Int,
    val width: Float,
    val height: Float,
    val pads: Set<PadKind>,
    val riderOffset: Double,
    val padOffset: Double,
    val thrust: Double,
    val maxSpeed: Double,
    val maxSpeedVacuum: Double,
    val burn: Int,
    val burnInterval: Int,
    val exhaust: Exhaust,
    val flameDistance: Double,
    val model: RocketModel,
    /** GalaxySpace rockets carry an engine and puff steam from their fuel engine while idle. */
    val hasEngine: Boolean = false,
    val unmanned: Boolean = false,
    val preLaunchTicks: Int = 400,
) {
    CARGO(Int.MAX_VALUE, 2000, 0.98f, 2f, setOf(PadKind.STANDARD), 0.0, -0.05, 5.0, 1.0, 1.0, 1, 3,
        Exhaust.Cargo, 2.0, RocketModel("cargo_rocket", 0.4f, -0.1f), unmanned = true, preLaunchTicks = 20),
    TIER_1(1, 1000, 1.2f, 3.5f, setOf(PadKind.STANDARD), 0.3, 0.0, 1.0, 1.0, 1.6, 1, 3,
        Exhaust.Single, 2.0, RocketModel("rocket_t1", 0.62f, -0.2f)),
    TIER_2(2, 1500, 1.2f, 4.5f, setOf(PadKind.STANDARD), 1.6, -0.2, 2.0, 1.2, 1.8, 1, 2,
        Exhaust.Double, 2.9, RocketModel("rocket_t2", 0.8f, 0.1f)),
    TIER_3(3, 1500, 1.8f, 6f, setOf(PadKind.STANDARD), 1.75, 0.0, 2.5, 1.4, 2.0, 1, 2,
        Exhaust.Balls(listOf(0f, 90f, 180f, 270f), center = false), 3.2, RocketModel("tier3rocket", 0.8f, 1f)),
    TIER_4(4, 2200, 2f, 10f, setOf(PadKind.STANDARD, PadKind.ADVANCED), 3.75, 0.0, 2.5, 1.4, 2.0, 4, 2,
        Exhaust.Balls(listOf(0f, 180f), center = true), 3.2, RocketModel("tier4rocket", 0.8f, -0.15f, 180f), hasEngine = true),
    TIER_5(5, 2800, 2.2f, 11f, setOf(PadKind.ADVANCED), 0.75, 0.0, 2.5, 1.4, 2.0, 4, 2,
        Exhaust.Balls(listOf(0f, 90f, 180f, 270f, -45f, 45f, 135f, 225f), center = true), 3.2,
        RocketModel("tier5rocket", 0.8f, -0.15f, 180f), hasEngine = true),
    TIER_6(6, 4500, 2.2f, 11f, setOf(PadKind.ADVANCED), 2.75, 0.0, 2.5, 1.4, 2.0, 4, 2,
        Exhaust.Balls(listOf(0f, 90f, 180f, 270f), center = true), 3.2, RocketModel("tier6rocket", 0.8f, -0.2f, 180f), hasEngine = true);

    val fuelCapacity get() = baseFuelCapacity * if (AdminConfig.SERVER_SPEC.isLoaded) AdminConfig.rocketFuelFactor.get() else AdminConfig.rocketFuelFactor.default

    fun accepts(pad: PadKind) = pad in pads
}

/** GalaxySpace engine modules. Ion and sublight engines multiply launch speed. */
enum class RocketEngine(val speed: Double) : StringRepresentable {
    FUEL_ENGINE(1.0), ION_ENGINE(2.0), PLASMA_ENGINE(1.0), SUBLIGHT_ENGINE(5.0), BLACKHOLE_ENGINE(1.0);

    override fun getSerializedName() = name.lowercase()

    companion object {
        val CODEC: Codec<RocketEngine> = StringRepresentable.fromEnum(::values)
        val STREAM_CODEC: StreamCodec<ByteBuf, RocketEngine> = ByteBufCodecs.idMapper({ entries[it] }, RocketEngine::ordinal)
    }
}
