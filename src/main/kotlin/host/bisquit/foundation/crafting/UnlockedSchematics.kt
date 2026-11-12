package host.bisquit.foundation.crafting

import net.minecraft.core.HolderLookup
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.ListTag
import net.minecraft.nbt.StringTag
import net.minecraft.nbt.Tag
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.entity.player.Player
import net.neoforged.neoforge.attachment.IAttachmentHolder
import net.neoforged.neoforge.attachment.IAttachmentSerializer
import net.neoforged.neoforge.event.entity.player.PlayerEvent

/** Only earned pages are stored. The two initial pages come from their descriptions. */
data class UnlockedSchematics(val pages: Set<ResourceLocation> = emptySet()) {
    fun canOpen(page: SchematicPage) = page.enabled && (page.unlockedInitially || page.id in pages)
    val available get() = SchematicPages.enabled.filter(::canOpen)

    companion object {
        val STREAM_CODEC: StreamCodec<RegistryFriendlyByteBuf, UnlockedSchematics> =
            ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.list()).map({ UnlockedSchematics(it.toSet()) }, { it.pages.toList() }).cast()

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

    object Serializer : IAttachmentSerializer<CompoundTag, UnlockedSchematics> {
        override fun write(attachment: UnlockedSchematics, provider: HolderLookup.Provider) = CompoundTag().apply {
            put("Pages", ListTag().apply { attachment.pages.sorted().forEach { add(StringTag.valueOf(it.toString())) } })
        }

        override fun read(holder: IAttachmentHolder, tag: CompoundTag, provider: HolderLookup.Provider) = UnlockedSchematics(
            tag.getList("Pages", Tag.TAG_STRING.toInt()).mapNotNull { ResourceLocation.tryParse(it.asString) }.toSet(),
        )
    }
}
