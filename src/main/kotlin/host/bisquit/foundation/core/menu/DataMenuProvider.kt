package host.bisquit.foundation.core.menu

import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.chat.Component
import net.minecraft.world.MenuProvider
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.AbstractContainerMenu
import net.minecraft.world.inventory.MenuConstructor

/** A menu provider that sends [data] along with the open request, for menus the client builds from it. Vanilla's `SimpleMenuProvider` is final */
class DataMenuProvider(
    private val title: Component,
    private val data: (RegistryFriendlyByteBuf) -> Unit,
    private val constructor: MenuConstructor,
) : MenuProvider {
    override fun getDisplayName() = title
    override fun createMenu(containerId: Int, inventory: Inventory, player: Player): AbstractContainerMenu? =
        constructor.createMenu(containerId, inventory, player)
    override fun writeClientSideData(menu: AbstractContainerMenu, buffer: RegistryFriendlyByteBuf) = data(buffer)
}
