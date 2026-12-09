package host.bisquit.foundation.survival

import com.mojang.serialization.Codec
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import host.bisquit.foundation.oxygen.Air
import io.netty.buffer.ByteBuf
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec

/**
 * What the environment has done to a player so far, synced to that player for the HUD.
 * [thermalLevel] runs from -22 (frozen) to 22 (overheated); [radiation] from 0 to 58.
 * [nextSuffocation] counts player ticks until the next possible suffocation damage and pauses while offline.
 * [air] is what breathable sources provide at the player's eyes.
 */
data class SurvivalState(
    val thermalLevel: Int = 0,
    val thermalNormalising: Boolean = true,
    val radiation: Int = 0,
    val oxygenValid: Boolean = true,
    val air: Air = Air.NONE,
    var nextSuffocation: Long = 0,
    var suffocationHits: Int = 0,
) {
    internal var lastSyncedHud: SurvivalState? = null

    internal fun hudState() = copy(nextSuffocation = 0, suffocationHits = 0)

    companion object {
        val CODEC: MapCodec<SurvivalState> = RecordCodecBuilder.mapCodec { i ->
            i.group(
                Codec.INT.optionalFieldOf("thermal_level", 0).forGetter(SurvivalState::thermalLevel),
                Codec.INT.optionalFieldOf("radiation", 0).forGetter(SurvivalState::radiation),
                Codec.LONG.optionalFieldOf("next_suffocation", 0L).forGetter(SurvivalState::nextSuffocation),
                Codec.INT.optionalFieldOf("suffocation_hits", 0).forGetter(SurvivalState::suffocationHits),
                Codec.BOOL.optionalFieldOf("oxygen_valid", true).forGetter(SurvivalState::oxygenValid),
            ).apply(i) { thermal, radiation, next, hits, oxygen ->
                SurvivalState(thermalLevel = thermal, radiation = radiation, nextSuffocation = next, suffocationHits = hits, oxygenValid = oxygen)
            }
        }

        val STREAM_CODEC: StreamCodec<ByteBuf, SurvivalState> = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SurvivalState::thermalLevel,
            ByteBufCodecs.BOOL, SurvivalState::thermalNormalising,
            ByteBufCodecs.VAR_INT, SurvivalState::radiation,
            ByteBufCodecs.BOOL, SurvivalState::oxygenValid,
            ByteBufCodecs.VAR_INT.map({ Air.entries[it] }, Air::ordinal), SurvivalState::air,
            ByteBufCodecs.VAR_LONG, SurvivalState::nextSuffocation,
            ::SurvivalState,
        )
    }
}
