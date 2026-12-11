package host.bisquit.foundation.admin

import host.bisquit.foundation.content.OxygenTankItem
import net.minecraft.world.item.ItemStack
import net.neoforged.neoforge.common.ModConfigSpec

/** Capacity is read on use, after server configuration loads, rather than during item registration. */
class ConfiguredOxygenTank(properties: Properties, private val capacity: ModConfigSpec.IntValue) : OxygenTankItem(properties) {
    override fun getMaxDamage(stack: ItemStack) = (if (AdminConfig.SERVER_SPEC.isLoaded) capacity.get() else capacity.default) + 1
}
