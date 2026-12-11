package host.bisquit.foundation.oxygen

import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.core.BlockPos
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.SimpleMenuProvider
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.AbstractContainerMenu
import net.minecraft.world.inventory.DataSlot
import net.minecraft.world.item.ItemStack
import net.minecraft.world.phys.Vec3

/** The oxygen detector's screen: whether it senses air and whether its signal is inverted, toggled by button 0. */
class OxygenDetectorMenu(id: Int, inventory: Inventory, val pos: BlockPos) : AbstractContainerMenu(OxygenFeature.detectorMenu.get(), id) {
    private val level = inventory.player.level()
    private val sensing = DataSlot.standalone()
    private val invertedSlot = DataSlot.standalone()
    val active get() = sensing.get() == 1
    val inverted get() = invertedSlot.get() == 1
    val powered get() = active != inverted

    init {
        addDataSlot(sensing)
        addDataSlot(invertedSlot)
        sync()
    }

    private fun sync() {
        val state = level.getBlockState(pos).takeIf { it.block is OxygenDetectorBlock } ?: return
        sensing.set(if (state.getValue(OxygenDetectorBlock.ACTIVE)) 1 else 0)
        invertedSlot.set(if (state.getValue(OxygenDetectorBlock.INVERTED)) 1 else 0)
    }

    override fun broadcastChanges() {
        if (!level.isClientSide) sync()
        super.broadcastChanges()
    }

    override fun clickMenuButton(player: Player, id: Int): Boolean {
        val state = level.getBlockState(pos)
        if (id != INVERT_BUTTON || !stillValid(player) || state.block !is OxygenDetectorBlock) return false
        level.setBlockAndUpdate(pos, state.cycle(OxygenDetectorBlock.INVERTED))
        return true
    }

    override fun stillValid(player: Player) =
        level.getBlockState(pos).block is OxygenDetectorBlock && player.distanceToSqr(Vec3.atCenterOf(pos)) <= 64.0

    override fun quickMoveStack(player: Player, index: Int): ItemStack = ItemStack.EMPTY

    companion object {
        const val INVERT_BUTTON = 0

        fun open(player: ServerPlayer, pos: BlockPos, title: Component) {
            player.openMenu(object : SimpleMenuProvider({ id, inventory, _ -> OxygenDetectorMenu(id, inventory, pos) }, title) {
                override fun writeClientSideData(menu: AbstractContainerMenu, buffer: RegistryFriendlyByteBuf) {
                    buffer.writeBlockPos(pos)
                }
            })
        }
    }
}
