package host.bisquit.foundation.content.core.items

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.registry.ContentModule
import host.bisquit.foundation.core.registry.Tab
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceKey
import net.minecraft.resources.ResourceLocation
import net.minecraft.sounds.SoundEvent
import net.minecraft.tags.ItemTags
import net.minecraft.world.item.Item
import net.minecraft.world.item.Rarity

/** One disc per soundtrack piece; each plays the jukebox song of the same name from data/foundation/jukebox_song. */
object MusicDiscs : ContentModule("music_discs") {
    private val sounds = registry(Registries.SOUND_EVENT)
    private val musicDiscs = ItemTags.create(ResourceLocation.parse("c:music_discs"))

    val TRACKS = listOf("earthrise", "blue_sunset", "freefall", "sulfur_rain", "under_europa", "heliopause")

    val DISCS = TRACKS.associateWith { track ->
        val sound = "music_disc.$track"
        sounds.register(sound) { -> SoundEvent.createVariableRangeEvent(Foundation.id(sound)) }
        val song = ResourceKey.create(Registries.JUKEBOX_SONG, Foundation.id(track))
        item("music_disc_$track", Item.Properties().stacksTo(1).rarity(Rarity.RARE).jukeboxPlayable(song), Tab.WIP).tag(musicDiscs)
    }
}
