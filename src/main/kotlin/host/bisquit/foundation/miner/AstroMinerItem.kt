package host.bisquit.foundation.miner

import host.bisquit.foundation.space.CelestialBody
import host.bisquit.foundation.space.celestialBody
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.InteractionResult
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.context.UseOnContext

class AstroMinerItem(properties: Properties) : Item(properties) {
    override fun onItemUseFirst(stack: ItemStack, context: UseOnContext) = deploy(context)
    override fun useOn(context: UseOnContext) = deploy(context)

    private fun deploy(context: UseOnContext): InteractionResult {
        val level = context.level
        val base = MinerMachines.base(level, context.clickedPos) ?: return InteractionResult.PASS
        if (level.isClientSide) return InteractionResult.SUCCESS
        val player = context.player as? ServerPlayer ?: return InteractionResult.FAIL
        fun fail(key: String): InteractionResult {
            player.displayClientMessage(Component.translatable("miner.foundation.$key"), false)
            return InteractionResult.FAIL
        }
        if (level.celestialBody?.value()?.kind == CelestialBody.Kind.STATION) return fail("station")
        if (!base.complete) return fail("blocked")
        if (base.linkedMinerId != null) return fail("linked")
        if (!base.readyToLink) return InteractionResult.FAIL
        if (base.energy.stored <= base.energyUsage || base.redstoneOff) return fail("no_power")
        if (!player.isCreative && player.getData(MinerOwners.DATA).count >= MinerOwners.LIMIT) return fail("limit")
        val miner = AstroMiner.docked(base, player)
        if (!miner.clearDock()) {
            miner.dropCargo()
            return fail("blocked")
        }
        if (!level.addFreshEntity(miner)) {
            miner.dropCargo()
            return InteractionResult.FAIL
        }
        base.link(miner)
        base.findTargetPoints()
        MinerOwners.remember(player, miner)
        if (!player.isCreative) context.itemInHand.shrink(1)
        return InteractionResult.SUCCESS
    }
}
