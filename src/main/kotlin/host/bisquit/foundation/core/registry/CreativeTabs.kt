package host.bisquit.foundation.core.registry

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.content.Modules
import net.minecraft.core.registries.Registries
import net.minecraft.network.chat.Component
import net.minecraft.world.item.CreativeModeTab
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.neoforged.bus.api.EventPriority
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent
import net.neoforged.neoforge.registries.DeferredRegister

object CreativeTabs {
    private val register = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Foundation.ID)

    init {
        Tab.entries.forEach { tab ->
            val key = tab.name.lowercase()
            register.register(key) { ->
                CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.${Foundation.ID}.$key"))
                    .icon { contents(tab).firstOrNull()?.let(::ItemStack) ?: ItemStack(Items.BARRIER) }
                    .displayItems { _, output -> contents(tab).forEach(output::accept) }
                    .build()
            }
        }
    }

    private fun contents(tab: Tab) = Modules.all.flatMap { it.tabContents(tab) }

    fun register(bus: IEventBus) {
        register.register(bus)
        bus.addListener(EventPriority.LOWEST, false, BuildCreativeModeTabContentsEvent::class.java, TabOrder::sort)
    }
}
