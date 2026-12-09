package host.bisquit.foundation.admin

import com.mojang.serialization.Codec
import com.mojang.serialization.codecs.RecordCodecBuilder
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.player.GearInventory
import host.bisquit.foundation.player.PlayerFeature
import host.bisquit.foundation.player.PlayerGear
import net.minecraft.nbt.CompoundTag
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.util.ProblemReporter
import net.minecraft.world.level.saveddata.SavedData
import net.minecraft.world.level.saveddata.SavedDataType
import net.minecraft.world.level.storage.TagValueInput
import net.minecraft.world.level.storage.TagValueOutput
import net.neoforged.neoforge.event.entity.player.PlayerEvent
import java.util.Locale

/** Saved gear survives disconnects and restarts. Offline restores are applied on the next login. */
internal class GearSaves : SavedData() {
    val inventories = mutableMapOf<String, CompoundTag>()
    val held = mutableSetOf<String>()

    fun save(player: ServerPlayer) {
        val name = player.scoreboardName.lowercase(Locale.ROOT)
        val output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, player.registryAccess())
        GearInventory.Serializer.write(player.getData(PlayerFeature.gear), output)
        inventories[name] = output.buildResult()
        held.add(name)
        player.getData(PlayerFeature.gear).clearContent()
        setDirty()
    }

    fun restore(player: ServerPlayer): Boolean {
        val name = player.scoreboardName.lowercase(Locale.ROOT)
        val saved = inventories.remove(name) ?: return false
        held.remove(name)
        player.setData(PlayerFeature.gear, GearInventory.Serializer.read(player, TagValueInput.create(ProblemReporter.DISCARDING, player.registryAccess(), saved)))
        PlayerGear.sync(player)
        setDirty()
        return true
    }

    companion object {
        internal val CODEC: Codec<GearSaves> = RecordCodecBuilder.create { i ->
            i.group(
                Codec.unboundedMap(Codec.STRING, CompoundTag.CODEC).optionalFieldOf("inventories", mapOf()).forGetter { it.inventories },
                Codec.STRING.listOf().optionalFieldOf("held", listOf()).forGetter { it.held.sorted() },
            ).apply(i) { inventories, held -> GearSaves().apply { this.inventories += inventories; this.held += held } }
        }

        internal val TYPE = SavedDataType(Foundation.id("gear_saves"), ::GearSaves, CODEC)

        fun of(server: MinecraftServer): GearSaves = server.overworld().dataStorage.computeIfAbsent(TYPE)

        fun onLogin(event: PlayerEvent.PlayerLoggedInEvent) {
            val player = event.entity as? ServerPlayer ?: return
            val saves = of(player.level().server)
            if (player.scoreboardName.lowercase(Locale.ROOT) !in saves.held) saves.restore(player)
        }
    }
}
