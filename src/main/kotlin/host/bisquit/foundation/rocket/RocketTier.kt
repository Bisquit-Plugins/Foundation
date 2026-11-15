package host.bisquit.foundation.rocket

import host.bisquit.foundation.admin.AdminConfig
import com.mojang.serialization.Codec
import io.netty.buffer.ByteBuf
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import net.minecraft.util.StringRepresentable
import net.minecraft.world.phys.Vec3
import kotlin.math.cos
import kotlin.math.sin

/** An engine's mouth in model space (a block per unit, y 0 the pad, front toward -z): where a flame starts and how wide it is. */
data class Nozzle(val x: Double, val y: Double, val z: Double, val radius: Double)

/** [count] nozzles evenly around the axis, [distance] from it, the first at azimuth [start] degrees from the front. */
private fun ring(distance: Double, y: Double, radius: Double, count: Int, start: Double) = List(count) {
    val azimuth = Math.toRadians(start + 360.0 * it / count)
    Nozzle(-sin(azimuth) * distance, y, -cos(azimuth) * distance, radius)
}

/**
 * Everything that differs between rocket tiers. One [RocketEntity] class flies all of them.
 *
 * Launched speed ramps as `timeSinceLaunch / 150` up to [maxSpeed] (or [maxSpeedVacuum] where the body has no
 * atmosphere), multiplied by [thrust]. Every `burnInterval / fuelUsage` ticks of flight burn [burn] mB.
 *
 * [model] names the OBJ model and texture that `tools/rockets/<model>.py` generates; [width], [height], [seat]
 * and [nozzles] are the numbers that script prints.
 */
enum class RocketTier(
    val tier: Int,
    private val baseFuelCapacity: Int,
    val pads: Set<PadKind>,
    val thrust: Double,
    val maxSpeed: Double,
    val maxSpeedVacuum: Double,
    val burn: Int,
    val burnInterval: Int,
    val model: String,
    val width: Float,
    val height: Float,
    /** Where the rider's feet stand, in model space. */
    val seat: Vec3,
    val nozzles: List<Nozzle>,
    /** GalaxySpace rockets carry an engine and puff steam from their fuel engine while idle. */
    val hasEngine: Boolean = false,
    val unmanned: Boolean = false,
    val preLaunchTicks: Int = 400,
) {
    CARGO(Int.MAX_VALUE, 2000, setOf(PadKind.STANDARD), 5.0, 1.0, 1.0, 1, 3,
        "rocket_cargo", 0.9f, 3.8f, Vec3.ZERO, listOf(Nozzle(0.0, 0.03, 0.0, 0.235)), unmanned = true, preLaunchTicks = 20),
    TIER_1(1, 1000, setOf(PadKind.STANDARD), 1.0, 1.0, 1.6, 1, 3,
        "rocket_tier_1", 1.2f, 4.1875f, Vec3(0.0, 1.0, 0.0), listOf(Nozzle(0.0, 0.06, 0.0, 0.34))),
    TIER_2(2, 1500, setOf(PadKind.STANDARD), 2.0, 1.2, 1.8, 1, 2,
        "rocket_tier_2", 1.3f, 7.0625f, Vec3(0.0, 4.2, 0.0),
        listOf(Nozzle(0.0, 0.0, 0.0, 0.3)) + ring(0.853, 0.0, 0.32, 4, 45.0)),
    TIER_3(3, 1500, setOf(PadKind.STANDARD), 2.5, 1.4, 2.0, 1, 2,
        "rocket_tier_3", 1.3f, 8f, Vec3(0.0, 5.3, 0.0), listOf(Nozzle(0.0, 0.3, 0.0, 0.5))),
    TIER_4(4, 2200, setOf(PadKind.STANDARD, PadKind.ADVANCED), 2.5, 1.4, 2.0, 4, 2,
        "rocket_tier_4", 2f, 9.55f, Vec3(0.0, 6.6, 0.0),
        listOf(Nozzle(0.0, 0.0, 0.0, 0.36)) + ring(0.87, 0.0, 0.36, 4, 45.0), hasEngine = true),
    TIER_5(5, 2800, setOf(PadKind.ADVANCED), 2.5, 1.4, 2.0, 4, 2,
        "rocket_tier_5", 2.2f, 10.5f, Vec3(0.0, 4.7, -0.75),
        listOf(Nozzle(1.2, 0.0, 0.6, 0.31), Nozzle(-1.2, 0.0, 0.6, 0.31), Nozzle(0.0, 0.38, -1.02, 0.215), Nozzle(0.27, 0.38, -0.6, 0.215),
            Nozzle(-0.27, 0.38, -0.6, 0.215)), hasEngine = true),
    TIER_6(6, 4500, setOf(PadKind.ADVANCED), 2.5, 1.4, 2.0, 4, 2,
        "rocket_tier_6", 2.1f, 12.67f, Vec3(0.0, 8.2, 0.0),
        listOf(Nozzle(0.0, 0.0, 0.0, 0.3)) + ring(0.68, 0.0, 0.3, 6, 0.0), hasEngine = true);

    val fuelCapacity get() =
        baseFuelCapacity * if (AdminConfig.SERVER_SPEC.isLoaded) AdminConfig.rocketFuelFactor.get() else AdminConfig.rocketFuelFactor.default

    fun accepts(pad: PadKind) = pad in pads
}

/** Ion and sublight engines multiply launch speed. */
enum class RocketEngine(val speed: Double) : StringRepresentable {
    FUEL_ENGINE(1.0), ION_ENGINE(2.0), PLASMA_ENGINE(1.0), SUBLIGHT_ENGINE(5.0), BLACKHOLE_ENGINE(1.0);

    override fun getSerializedName() = name.lowercase()

    companion object {
        val CODEC: Codec<RocketEngine> = StringRepresentable.fromEnum(::values)
        val STREAM_CODEC: StreamCodec<ByteBuf, RocketEngine> = ByteBufCodecs.idMapper({ entries[it] }, RocketEngine::ordinal)
    }
}
