package host.bisquit.foundation.admin

import host.bisquit.foundation.player.GearInventory
import host.bisquit.foundation.player.PlayerFeature
import host.bisquit.foundation.player.PlayerGear
import net.minecraft.core.HolderLookup
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.ListTag
import net.minecraft.nbt.StringTag
import net.minecraft.nbt.Tag
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.level.saveddata.SavedData
import net.neoforged.neoforge.event.entity.player.PlayerEvent
import java.util.Locale

/** Saved gear survives disconnects and restarts. Offline restores are applied on the next login. */
internal class GearSaves : SavedData() {
    val inventories = mutableMapOf<String, CompoundTag>()
    val held = mutableSetOf<String>()

    fun save(player: ServerPlayer) {
        val name = player.scoreboardName.lowercase(Locale.ROOT)
        inventories[name] = GearInventory.Serializer.write(player.getData(PlayerFeature.gear), player.registryAccess())
        held.add(name)
        player.getData(PlayerFeature.gear).clearContent()
        setDirty()
    }

    fun restore(player: ServerPlayer): Boolean {
        val name = player.scoreboardName.lowercase(Locale.ROOT)
        val saved = inventories.remove(name) ?: return false
        held.remove(name)
        player.setData(PlayerFeature.gear, GearInventory.Serializer.read(player, saved, player.registryAccess()))
        PlayerGear.sync(player)
        setDirty()
        return true
    }

    override fun save(tag: CompoundTag, provider: HolderLookup.Provider) = tag.apply {
        inventories.forEach { (name, inventory) -> put(name, inventory) }
        put("Held", ListTag().apply { held.sorted().forEach { add(StringTag.valueOf(it)) } })
    }

    companion object {
        internal val factory = Factory(::GearSaves, { tag, _ ->
            GearSaves().apply {
                tag.allKeys.filter { tag.contains(it, Tag.TAG_COMPOUND.toInt()) }.forEach { inventories[it] = tag.getCompound(it) }
                tag.getList("Held", Tag.TAG_STRING.toInt()).forEach { held.add(it.asString) }
            }
        })

        fun of(server: MinecraftServer): GearSaves = server.overworld().dataStorage.computeIfAbsent(factory, "foundation_gear_saves")

        fun onLogin(event: PlayerEvent.PlayerLoggedInEvent) {
            val player = event.entity as? ServerPlayer ?: return
            val saves = of(player.server)
            if (player.scoreboardName.lowercase(Locale.ROOT) !in saves.held) saves.restore(player)
        }
    }
}
