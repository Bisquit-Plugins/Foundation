package host.bisquit.foundation.crafting

import com.mojang.serialization.MapCodec
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import net.minecraft.resources.Identifier
import net.minecraft.world.entity.player.Player
import net.neoforged.neoforge.event.entity.player.PlayerEvent

/** Only earned pages are stored. The two initial pages come from their descriptions. */
data class UnlockedSchematics(val pages: Set<Identifier> = emptySet()) {
    fun canOpen(page: SchematicPage) = page.enabled && (page.unlockedInitially || page.id in pages)
    val available get() = SchematicPages.enabled.filter(::canOpen)

    companion object {
        val CODEC: MapCodec<UnlockedSchematics> = Identifier.CODEC.listOf().optionalFieldOf("Pages", emptyList())
            .xmap({ UnlockedSchematics(it.toSet()) }, { it.pages.sorted() })
        val STREAM_CODEC: StreamCodec<RegistryFriendlyByteBuf, UnlockedSchematics> =
            Identifier.STREAM_CODEC.apply(ByteBufCodecs.list()).map({ UnlockedSchematics(it.toSet()) }, { it.pages.toList() }).cast()

        fun of(player: Player): UnlockedSchematics = player.getData(CraftingFeature.schematics)

        fun unlock(player: Player, page: SchematicPage): Boolean {
            val current = of(player)
            if (player.level().isClientSide || !page.enabled || current.canOpen(page)) return false
            player.setData(CraftingFeature.schematics, UnlockedSchematics(current.pages + page.id))
            return true
        }

        internal fun onLogin(event: PlayerEvent.PlayerLoggedInEvent) = sync(event.entity)
        internal fun onRespawn(event: PlayerEvent.PlayerRespawnEvent) = sync(event.entity)
        internal fun onDimensionChange(event: PlayerEvent.PlayerChangedDimensionEvent) = sync(event.entity)

        private fun sync(player: Player) {
            of(player)
            player.syncData(CraftingFeature.schematics)
        }
    }
}
