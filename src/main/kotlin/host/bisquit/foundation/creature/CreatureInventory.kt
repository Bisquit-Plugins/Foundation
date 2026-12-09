package host.bisquit.foundation.creature

import host.bisquit.foundation.Foundation
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.SimpleContainer
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.storage.ValueInput
import net.minecraft.world.level.storage.ValueOutput

internal fun creatureItem(id: String) = BuiltInRegistries.ITEM.getValue(Foundation.id(id))

/** Saves explicit slot indices so equipment and sparse cargo survive a round trip. */
open class CreatureInventory(size: Int) : SimpleContainer(size) {
    fun save(output: ValueOutput.ValueOutputList) {
        for (slot in 0 until containerSize) {
            val stack = getItem(slot)
            if (!stack.isEmpty) output.addChild().apply {
                putInt("Slot", slot)
                store("Stack", ItemStack.CODEC, stack)
            }
        }
    }

    fun load(input: ValueInput.ValueInputList) {
        clearContent()
        for (entry in input) {
            val slot = entry.getIntOr("Slot", -1)
            if (slot in 0 until containerSize) {
                val stack = entry.read("Stack", ItemStack.CODEC).orElse(ItemStack.EMPTY)
                if (stack.isEmpty || canPlaceItem(slot, stack)) super.setItem(slot, stack)
            }
        }
        setChanged()
    }
}

/** Reports every change to [onChanged], which keeps the wolf's synced gear current. */
class AstroWolfInventory(private val onChanged: () -> Unit = {}) : CreatureInventory(3) {
    override fun getMaxStackSize() = 1
    override fun canPlaceItem(index: Int, stack: ItemStack) = when (index) {
        0 -> stack.`is`(creatureItem("oxygen_mask"))
        1 -> stack.`is`(creatureItem("wolf_thermal_suit"))
        2 -> BuiltInRegistries.ITEM.getKey(stack.item).let { it.namespace == Foundation.ID && it.path in TANKS }
        else -> false
    }

    override fun setItem(index: Int, stack: ItemStack) {
        require(stack.isEmpty || canPlaceItem(index, stack)) { "Invalid astro wolf equipment slot $index" }
        super.setItem(index, stack)
    }

    override fun setChanged() = onChanged()

    companion object {
        private val TANKS = setOf("light_oxygen_tank", "medium_oxygen_tank", "heavy_oxygen_tank", "infinite_oxygen",
            "oxygen_tank_4", "oxygen_tank_5", "oxygen_tank_6", "oxygen_tank_epp_1")
    }
}
