package host.bisquit.foundation.map

import host.bisquit.foundation.space.CelestialBody
import io.netty.buffer.ByteBuf
import net.minecraft.core.UUIDUtil
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import net.minecraft.resources.ResourceKey
import net.minecraft.server.level.ServerPlayer
import net.neoforged.neoforge.common.crafting.SizedIngredient
import java.util.UUID

/**
 * Space stations as the celestial map sees them. Every function takes the planet a station orbits, the parent of a
 * station body such as `overworld_station`. The station feature installs its implementation in
 * [CelestialMap.stations]; until then [None] knows no stations and builds none.
 */
interface SpaceStations {
    /** Stations around [planet] that [player] may travel to. */
    fun visible(player: ServerPlayer, planet: ResourceKey<CelestialBody>): List<Station>

    /** Materials [player] pays to build a station around [planet], or null when they cannot build one there. */
    fun cost(player: ServerPlayer, planet: ResourceKey<CelestialBody>): List<SizedIngredient>?

    /** Builds a station around [planet] for [player], taking the materials. False when it was refused. */
    fun create(player: ServerPlayer, planet: ResourceKey<CelestialBody>): Boolean

    /** Renames a station [player] owns. False when it was refused. */
    fun rename(player: ServerPlayer, station: Int, name: String): Boolean

    object None : SpaceStations {
        override fun visible(player: ServerPlayer, planet: ResourceKey<CelestialBody>) = emptyList<Station>()
        override fun cost(player: ServerPlayer, planet: ResourceKey<CelestialBody>): List<SizedIngredient>? = null
        override fun create(player: ServerPlayer, planet: ResourceKey<CelestialBody>) = false
        override fun rename(player: ServerPlayer, station: Int, name: String) = false
    }
}

data class Station(val id: Int, val name: String, val owner: UUID, val ownerName: String) {
    companion object {
        const val MAX_NAME_LENGTH = 32

        val STREAM_CODEC: StreamCodec<ByteBuf, Station> = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Station::id,
            ByteBufCodecs.stringUtf8(MAX_NAME_LENGTH), Station::name,
            UUIDUtil.STREAM_CODEC, Station::owner,
            ByteBufCodecs.STRING_UTF8, Station::ownerName,
            ::Station,
        )
    }
}
