package host.bisquit.foundation.suit

import host.bisquit.foundation.energy.EnergyFeature
import host.bisquit.foundation.energy.formatEnergy
import host.bisquit.foundation.energy.gj
import host.bisquit.foundation.gsmachine.SuitModule
import host.bisquit.foundation.gsmachine.installedModules
import host.bisquit.foundation.world.physics.GravityArmor
import net.minecraft.core.Holder
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ArmorItem
import net.minecraft.world.item.ArmorMaterial
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.TooltipFlag
import net.minecraft.world.item.component.ItemAttributeModifiers
import net.neoforged.neoforge.energy.IEnergyStorage
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

interface PoweredGear {
    fun capacity(stack: ItemStack): Int
}

fun energy(stack: ItemStack) = stack.getOrDefault(EnergyFeature.ENERGY, 0)

internal fun consume(stack: ItemStack, joules: Number): Boolean {
    val cost = gj(joules)
    if (energy(stack) < cost) return false
    drain(stack, joules)
    return true
}

internal fun drain(stack: ItemStack, joules: Number) {
    stack.set(EnergyFeature.ENERGY, (energy(stack) - gj(joules)).coerceAtLeast(0))
}

private val moduleBits = SuitModule.entries.associate { it.key to (1 shl it.ordinal) }
private val moduleCache = ConcurrentHashMap<Long, List<SuitModule>>()

/** The installed modules that work in this item, cached per item and installed set since suits query them every tick and frame. */
fun modules(stack: ItemStack): List<SuitModule> {
    val installed = installedModules(stack)
    if (installed.isEmpty()) return emptyList()
    val mask = installed.fold(0) { bits, key -> bits or (moduleBits[key] ?: 0) }
    return moduleCache.getOrPut(BuiltInRegistries.ITEM.getId(stack.item).toLong() shl 32 or mask.toLong()) {
        buildList {
            for (module in SuitModule.entries) {
                if (module.key !in installed || !module.available(stack)) continue
                if (any { it in module.forbidden || module in it.forbidden }) continue
                if (size < SuitModule.sockets(stack)) add(module)
            }
        }
    }
}

internal class GearEnergy(private val stack: ItemStack, private val item: PoweredGear) : IEnergyStorage {
    override fun getEnergyStored() = energy(stack).coerceIn(0, maxEnergyStored)
    override fun getMaxEnergyStored() = item.capacity(stack)
    override fun canExtract() = true
    override fun canReceive() = true
    override fun receiveEnergy(amount: Int, simulate: Boolean): Int {
        if (stack.count != 1) return 0
        val moved = minOf(amount, gj(200), maxEnergyStored - energyStored).coerceAtLeast(0)
        if (!simulate && moved > 0) stack.set(EnergyFeature.ENERGY, energyStored + moved)
        return moved
    }
    override fun extractEnergy(amount: Int, simulate: Boolean): Int {
        if (stack.count != 1) return 0
        val moved = minOf(amount, gj(200), energyStored).coerceAtLeast(0)
        if (!simulate && moved > 0) stack.set(EnergyFeature.ENERGY, energyStored - moved)
        return moved
    }
}

class SpaceSuitItem(material: Holder<ArmorMaterial>, type: Type, val light: Boolean = false) :
    ArmorItem(material, type, Properties().stacksTo(1)), PoweredGear, GravityArmor {
    override fun capacity(stack: ItemStack): Int {
        val expanded = SuitModule.ENERGY in modules(stack)
        return gj(if (light) {
            if (expanded) 120000 else 60000
        } else if (expanded) 180000 else 90000)
    }

    override fun getDefaultAttributeModifiers(): ItemAttributeModifiers = ItemAttributeModifiers.EMPTY
    override fun isBarVisible(stack: ItemStack) = true
    override fun getBarWidth(stack: ItemStack) = (13f * energy(stack) / capacity(stack)).roundToInt().coerceIn(0, 13)
    override fun getBarColor(stack: ItemStack) = 0x2ed8db
    override fun isEnchantable(stack: ItemStack) = false
    override fun isBookEnchantable(stack: ItemStack, book: ItemStack) = false
    override fun isValidRepairItem(stack: ItemStack, ingredient: ItemStack) = false

    override fun appendHoverText(stack: ItemStack, context: Item.TooltipContext, tooltip: MutableList<Component>, flag: TooltipFlag) {
        tooltip += suitText("spacesuit.type").append(" ").append(suitText(if (light) "spacesuit.type.1" else "spacesuit.type.2"))
        tooltip += suitText(if (light) "spacesuit.desc.light" else "spacesuit.desc.heavy")
        tooltip += suitText("module.available_modules").append(" ${SuitModule.sockets(stack)}")
        modules(stack).forEach { tooltip += suitText("module.${it.key}") }
        tooltip += Component.literal("${formatEnergy(energy(stack))}/${formatEnergy(capacity(stack))}")
    }

    override fun gravityOverrideIfLow(player: Player): Int {
        val boots = player.getItemBySlot(EquipmentSlot.FEET)
        return if (SuitModule.GRAVITY in modules(boots) && enabled(boots) && energy(boots) > 0) 100 else 0
    }
    override fun gravityOverrideIfHigh(player: Player) = 0
}

class JetpackItem(material: Holder<ArmorMaterial>) : ArmorItem(material, Type.CHESTPLATE, Properties().stacksTo(1)), PoweredGear {
    override fun capacity(stack: ItemStack) = gj(100000)
    override fun getDefaultAttributeModifiers(): ItemAttributeModifiers = ItemAttributeModifiers.EMPTY
    override fun isBarVisible(stack: ItemStack) = true
    override fun getBarWidth(stack: ItemStack) = (13f * energy(stack) / capacity(stack)).roundToInt().coerceIn(0, 13)
    override fun getBarColor(stack: ItemStack) = 0x2ed8db
    override fun isEnchantable(stack: ItemStack) = false
    override fun isBookEnchantable(stack: ItemStack, book: ItemStack) = false
    override fun appendHoverText(stack: ItemStack, context: Item.TooltipContext, tooltip: MutableList<Component>, flag: TooltipFlag) {
        tooltip += Component.literal("${formatEnergy(energy(stack))}/${formatEnergy(capacity(stack))}")
    }
}

fun enabled(stack: ItemStack) = stack.getOrDefault(SuitFeature.ENABLED, false)
internal fun suitText(key: String) = Component.translatable("suit.foundation.$key")
