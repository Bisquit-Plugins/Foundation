package host.bisquit.foundation.creature

import host.bisquit.foundation.Foundation
import net.minecraft.core.HolderLookup
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.ListTag
import net.minecraft.world.SimpleContainer
import net.minecraft.world.item.ItemStack

internal fun creatureItem(id: String) = BuiltInRegistries.ITEM.get(Foundation.id(id))

/** Saves explicit slot indices so equipment and sparse cargo survive a round trip. */
open class CreatureInventory(size: Int) : SimpleContainer(size) {
    fun save(provider: HolderLookup.Provider) = ListTag().apply {
        for (slot in 0 until containerSize) {
            val stack = getItem(slot)
            if (!stack.isEmpty) add(CompoundTag().apply {
                putInt("Slot", slot)
                put("Stack", stack.saveOptional(provider))
            })
        }
    }

    fun load(tag: ListTag, provider: HolderLookup.Provider) {
        clearContent()
        for (index in 0 until tag.size) {
            val entry = tag.getCompound(index)
            val slot = entry.getInt("Slot")
            if (slot in 0 until containerSize) {
                val stack = ItemStack.parseOptional(provider, entry.getCompound("Stack"))
                if (stack.isEmpty || canPlaceItem(slot, stack)) super.setItem(slot, stack)
            }
        }
        setChanged()
    }
}

class SlimelingInventory(private val slimeling: Slimeling) : CreatureInventory(28) {
    val hasCargo get() = getItem(0).`is`(creatureItem("slimeling_cargo"))
    private var hadCargo = false

    override fun canPlaceItem(index: Int, stack: ItemStack) = when (index) {
        0 -> stack.`is`(creatureItem("slimeling_cargo"))
        in 1..27 -> hasCargo
        else -> false
    }

    override fun setChanged() {
        super.setChanged()
        if (hadCargo && !hasCargo && !slimeling.level().isClientSide) {
            for (slot in 1..27) {
                val stack = removeItemNoUpdate(slot)
                if (!stack.isEmpty) slimeling.spawnAtLocation(stack)
            }
        }
        hadCargo = hasCargo
    }
}

class AstroWolfInventory : CreatureInventory(3) {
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

    companion object {
        private val TANKS = setOf("light_oxygen_tank", "medium_oxygen_tank", "heavy_oxygen_tank", "infinite_oxygen",
            "oxygen_tank_4", "oxygen_tank_5", "oxygen_tank_6", "oxygen_tank_epp_1")
    }
}
