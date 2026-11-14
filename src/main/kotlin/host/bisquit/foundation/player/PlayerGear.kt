package host.bisquit.foundation.player

import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.gsmachine.installedModules
import host.bisquit.foundation.oxygen.Air
import host.bisquit.foundation.oxygen.Breathability
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.SimpleMenuProvider
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.GameRules
import net.minecraft.world.level.Level
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent
import net.neoforged.neoforge.event.entity.player.PlayerEvent
import net.neoforged.neoforge.event.tick.PlayerTickEvent
import net.neoforged.neoforge.network.PacketDistributor

object PlayerGear {
    fun inventory(player: ServerPlayer): GearInventory = player.getData(PlayerFeature.gear)

    internal fun open(player: ServerPlayer) {
        if (!player.isAlive || player.isSpectator || player.containerMenu is GearMenu) return
        player.openMenu(SimpleMenuProvider({ id, inventory, _ ->
            GearMenu(id, inventory, inventory(player))
        }, Component.translatable("container.foundation.player_gear")))
    }

    /** Sends the gear to its wearer and, when [trackers], to everyone who sees them. */
    internal fun sync(player: Player, trackers: Boolean = true) {
        if (player is ServerPlayer && player.connection != null) {
            if (trackers) PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, GearPayload.of(player))
            else PacketDistributor.sendToPlayer(player, GearPayload.of(player))
        }
    }

    internal fun onDrops(event: LivingDropsEvent) {
        val player = event.entity as? ServerPlayer ?: return
        if (player.level().gameRules.getBoolean(GameRules.RULE_KEEPINVENTORY)) return
        val inventory = player.getData(PlayerFeature.gear)
        val previousDrops = player.captureDrops(event.drops)
        try {
            for (slot in GearSlot.entries.reversed()) {
                val stack = inventory.removeItemNoUpdate(slot.ordinal)
                if (!stack.isEmpty) player.drop(stack, true, false)
            }
        } finally {
            player.captureDrops(previousDrops)
        }
        inventory.setChanged()
    }

    internal fun onClone(event: PlayerEvent.Clone) {
        if (event.entity.level().isClientSide || !event.isWasDeath) return
        if (event.original.level().gameRules.getBoolean(GameRules.RULE_KEEPINVENTORY)) {
            val provider = event.entity.registryAccess()
            val saved = GearInventory.Serializer.write(event.original.getData(PlayerFeature.gear), provider)
            event.entity.setData(PlayerFeature.gear, GearInventory.Serializer.read(event.entity, saved, provider))
        }
    }

    internal fun onTick(event: PlayerTickEvent.Post) {
        val player = event.entity as? ServerPlayer ?: return
        rechargeModules(player)
        if (player.tickCount % 10 == 0) GlassPalette.update(player)
        player.getData(PlayerFeature.gear).detectChanges()
    }

    internal fun rechargeModules(player: ServerPlayer) {
        if (player.tickCount % 10 != 0 || player.level().dimension() != Level.OVERWORLD &&
            Breathability.sourcedAir(player.level(), player.eyePosition) == Air.NONE) return
        val gear = inventory(player)
        for (slot in listOf(GearSlot.LEFT_TANK, GearSlot.RIGHT_TANK)) {
            val tank = gear[slot]
            if ("epp" in installedModules(tank) && tank.damageValue > 0) tank.damageValue = (tank.damageValue - AdminConfig.oxygenRecharge.get())
                .coerceAtLeast(0)
        }
    }

    internal fun onLogin(event: PlayerEvent.PlayerLoggedInEvent) = sync(event.entity)

    internal fun onRespawn(event: PlayerEvent.PlayerRespawnEvent) = sync(event.entity)

    internal fun onDimensionChange(event: PlayerEvent.PlayerChangedDimensionEvent) = sync(event.entity)

    internal fun onTracking(event: PlayerEvent.StartTracking) {
        val viewer = event.entity as? ServerPlayer ?: return
        val target = event.target as? ServerPlayer ?: return
        PacketDistributor.sendToPlayer(viewer, GearPayload.of(target))
    }
}
