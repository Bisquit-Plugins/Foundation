package host.bisquit.foundation.suit

import host.bisquit.foundation.energy.EnergyFeature
import host.bisquit.foundation.energy.formatEnergy
import host.bisquit.foundation.energy.gj
import host.bisquit.foundation.gsmachine.SuitModule
import host.bisquit.foundation.gsmachine.installedModules
import host.bisquit.foundation.world.physics.GravityArmor
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.player.Player
import net.minecraft.sounds.SoundEvents
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.TooltipFlag
import net.minecraft.world.item.component.TooltipDisplay
import net.minecraft.world.item.equipment.Equippable
import net.neoforged.neoforge.transfer.access.ItemAccess
import net.neoforged.neoforge.transfer.energy.ItemAccessEnergyHandler
import net.neoforged.neoforge.transfer.transaction.TransactionContext
import java.util.concurrent.ConcurrentHashMap
import java.util.function.Consumer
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

/** The FE capability of a suit piece or tool: at most 200 gJ per transfer, and only for a single item. */
internal class GearEnergy(access: ItemAccess, capacity: Int) : ItemAccessEnergyHandler(access, EnergyFeature.ENERGY.get(), capacity, gj(200)) {
    override fun insert(amount: Int, transaction: TransactionContext) = if (itemAccess.amount == 1) super.insert(amount, transaction) else 0

    override fun extract(amount: Int, transaction: TransactionContext) = if (itemAccess.amount == 1) super.extract(amount, transaction) else 0
}

private fun armor(slot: EquipmentSlot) =
    Item.Properties().stacksTo(1).component(DataComponents.EQUIPPABLE, Equippable.builder(slot).setEquipSound(SoundEvents.ARMOR_EQUIP_IRON).build())

/** A space suit piece worn in [slot]. It gives no armor points; [SuitFeature] absorbs damage while it holds energy. */
class SpaceSuitItem(slot: EquipmentSlot, val light: Boolean = false) : Item(armor(slot)), PoweredGear, GravityArmor {
    override fun capacity(stack: ItemStack): Int {
        val expanded = SuitModule.ENERGY in modules(stack)
        return gj(if (light) {
            if (expanded) 120000 else 60000
        } else if (expanded) 180000 else 90000)
    }

    override fun isBarVisible(stack: ItemStack) = true
    override fun getBarWidth(stack: ItemStack) = (13f * energy(stack) / capacity(stack)).roundToInt().coerceIn(0, 13)
    override fun getBarColor(stack: ItemStack) = 0x2ed8db

    override fun appendHoverText(stack: ItemStack, context: TooltipContext, display: TooltipDisplay, tooltip: Consumer<Component>, flag: TooltipFlag) {
        tooltip.accept(suitText("spacesuit.type").append(" ").append(suitText(if (light) "spacesuit.type.1" else "spacesuit.type.2")))
        tooltip.accept(suitText(if (light) "spacesuit.desc.light" else "spacesuit.desc.heavy"))
        tooltip.accept(suitText("module.available_modules").append(" ${SuitModule.sockets(stack)}"))
        modules(stack).forEach { tooltip.accept(suitText("module.${it.key}")) }
        tooltip.accept(Component.literal("${formatEnergy(energy(stack))}/${formatEnergy(capacity(stack))}"))
    }

    override fun gravityOverrideIfLow(player: Player): Int {
        val boots = player.getItemBySlot(EquipmentSlot.FEET)
        return if (SuitModule.GRAVITY in modules(boots) && enabled(boots) && energy(boots) > 0) 100 else 0
    }
    override fun gravityOverrideIfHigh(player: Player) = 0
}

class JetpackItem : Item(armor(EquipmentSlot.CHEST)), PoweredGear {
    override fun capacity(stack: ItemStack) = gj(100000)
    override fun isBarVisible(stack: ItemStack) = true
    override fun getBarWidth(stack: ItemStack) = (13f * energy(stack) / capacity(stack)).roundToInt().coerceIn(0, 13)
    override fun getBarColor(stack: ItemStack) = 0x2ed8db
    override fun appendHoverText(stack: ItemStack, context: TooltipContext, display: TooltipDisplay, tooltip: Consumer<Component>, flag: TooltipFlag) {
        tooltip.accept(Component.literal("${formatEnergy(energy(stack))}/${formatEnergy(capacity(stack))}"))
    }
}

fun enabled(stack: ItemStack) = stack.getOrDefault(SuitFeature.ENABLED, false)
internal fun suitText(key: String) = Component.translatable("suit.foundation.$key")
