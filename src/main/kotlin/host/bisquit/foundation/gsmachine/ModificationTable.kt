package host.bisquit.foundation.gsmachine

import com.mojang.serialization.Codec
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.content.oxygenCapacity
import host.bisquit.foundation.machine.*
import host.bisquit.foundation.rocket.RocketEngine
import host.bisquit.foundation.rocket.RocketFeature
import host.bisquit.foundation.rocket.RocketItem
import host.bisquit.foundation.rocket.RocketTier
import host.bisquit.foundation.suit.GasExtractorItem
import net.minecraft.core.BlockPos
import net.minecraft.core.component.DataComponentType
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.Identifier
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.player.Player
import net.minecraft.util.Prediction
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.alchemy.PotionContents
import net.minecraft.world.item.alchemy.Potions
import net.minecraft.world.level.block.state.BlockState
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent
import net.neoforged.neoforge.registries.DeferredRegister
import java.util.concurrent.ConcurrentHashMap

object GsModification : MachineFamily() {
    val TABLE = blockEntity("modification_table", ::ModificationTableBlockEntity)
    val MENU = menu<ModificationTableBlockEntity>("modification_table") {
        slot(0, 10, 55)
        playerInventory(127)
    }
    val components = DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, Foundation.ID)
    val MODULES = components.register("space_suit_modules") { ->
        DataComponentType.builder<List<String>>().persistent(Codec.STRING.listOf())
            .networkSynchronized(ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list())).build()
    }
}

/** The component lists installed module names; the suit type determines its one or two sockets. */
fun installedModules(stack: ItemStack): List<String> = stack.getOrDefault(GsModification.MODULES.get(), emptyList())

enum class SuitModule(val key: String, private val ingredient: String, private val count: Int, private val slot: EquipmentSlot?,
    val active: Boolean, private val light: Boolean = true, private val heavy: Boolean = true) {
    AUTOFEEDING("autofeeding", "foundation:dehydrated_apple", 1, EquipmentSlot.HEAD, false),
    ENERGY("energy", "foundation:advanced_battery", 1, null, false),
    GRAVITY("gravity", "foundation:compressed_cobaltum", 2, EquipmentSlot.FEET, true, light = false),
    JETPACK("jetpack", "foundation:jetpack", 1, EquipmentSlot.CHEST, true, light = false),
    JUMP("jump", "minecraft:piston", 2, EquipmentSlot.FEET, true, heavy = false),
    NIGHTVISION("nightvision", "minecraft:potion", 1, EquipmentSlot.HEAD, true),
    PROTECTION("protection", "foundation:cobaltum_ingot", 16, null, false, light = false),
    SENSOR("sensor", "foundation:sensor_glasses", 1, EquipmentSlot.HEAD, true),
    SPEED("speed", "foundation:tier_1_booster", 2, EquipmentSlot.LEGS, true, heavy = false),
    STEPASSIST("stepassist", "minecraft:slime_ball", 4, EquipmentSlot.FEET, false, light = false),
    WATER_BREATHING("water_breathing", "minecraft:pufferfish", 1, EquipmentSlot.HEAD, false),
    EPP("epp", "foundation:oxygen_tank_epp_1", 1, null, false),
    ION_ENGINE("ion_engine", "foundation:ion_engine", 1, null, false),
    SUBLIGHT_ENGINE("sublight_engine", "foundation:sublight_engine", 1, null, false);

    val forbidden get() = when (this) {
        ENERGY -> setOf(PROTECTION)
        PROTECTION -> setOf(ENERGY)
        GRAVITY -> setOf(JUMP)
        JUMP -> setOf(GRAVITY)
        NIGHTVISION -> setOf(SENSOR)
        SENSOR -> setOf(NIGHTVISION)
        WATER_BREATHING -> setOf(SENSOR)
        ION_ENGINE -> setOf(SUBLIGHT_ENGINE)
        else -> emptySet()
    }

    fun material() = ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(ingredient)), count).also {
        if (this == NIGHTVISION) it.set(DataComponents.POTION_CONTENTS, PotionContents(Potions.LONG_NIGHT_VISION))
        if (this == EPP) it.damageValue = it.oxygenCapacity
    }

    fun accepts(stack: ItemStack): Boolean = stack.`is`(material().item) &&
        (this != NIGHTVISION || stack.get(DataComponents.POTION_CONTENTS)?.potion()?.orElse(null) == Potions.LONG_NIGHT_VISION)

    fun available(suit: ItemStack): Boolean {
        if (suit.item is GasExtractorItem) return this == ENERGY
        val path = BuiltInRegistries.ITEM.getKey(suit.item)
        if (path.namespace == Foundation.ID && path.path in setOf("oxygen_tank_4", "oxygen_tank_5", "oxygen_tank_6")) return this == EPP
        val rocket = suit.item as? RocketItem
        if (rocket != null) return when (rocket.tier) {
            RocketTier.TIER_4, RocketTier.TIER_5 -> this == ION_ENGINE
            RocketTier.TIER_6 -> this == SUBLIGHT_ENGINE
            else -> false
        }
        if (this == EPP || this == ION_ENGINE || this == SUBLIGHT_ENGINE) return false
        val equipped = suit.get(DataComponents.EQUIPPABLE)?.slot() ?: return false
        if (path.namespace != Foundation.ID || !path.path.startsWith("space_suit_")) return false
        return (if ("light" in path.path) light else heavy) && (slot == null || slot == equipped)
    }

    companion object {
        private val bySuit = ConcurrentHashMap<Item, List<SuitModule>>()

        /** The modules an item accepts, by key; availability depends on the item alone. */
        fun forSuit(stack: ItemStack): List<SuitModule> = bySuit.computeIfAbsent(stack.item) { entries.filter { it.available(stack) }.sortedBy { it.key } }
        fun sockets(stack: ItemStack) = if (!stack.has(DataComponents.EQUIPPABLE) ||
            BuiltInRegistries.ITEM.getKey(stack.item).path.startsWith("space_suit_light_")) 1 else 2
    }
}

class ModificationTableBlockEntity(pos: BlockPos, state: BlockState) : MachineBlockEntity(GsModification.TABLE.get(), pos, state) {
    override val inventory = slots(MachineSlot({ SuitModule.forSuit(it).isNotEmpty() }, insert = null, limit = 1))
    override val menuType = GsModification.MENU

    fun toggleModule(player: Player, module: SuitModule): Boolean {
        val suit = inventory[0]
        if (!module.available(suit)) return false
        val installed = installedModules(suit)
        val removing = module.key in installed
        val materials = module.material()
        if (!removing) {
            if (installed.size >= SuitModule.sockets(suit) || SuitModule.entries.any {
                it.key in installed && (it in module.forbidden || module in it.forbidden)
            }) return false
            if (!player.isCreative) {
                if (player.inventory.nonEquipmentItems.filter(module::accepts).sumOf { it.count } < materials.count) return false
                var remaining = materials.count
                for (stack in player.inventory.nonEquipmentItems) {
                    if (!module.accepts(stack)) continue
                    val consumed = minOf(remaining, stack.count)
                    stack.shrink(consumed)
                    remaining -= consumed
                    if (remaining == 0) break
                }
            }
        } else if (!player.isCreative) {
            if (!player.inventory.add(materials)) player.drop(materials, false, Prediction.SERVER_ONLY)
        }
        inventory[0] = suit.copy().apply {
            set(GsModification.MODULES.get(), if (removing) installed - module.key else installed + module.key)
            if (module == SuitModule.ION_ENGINE || module == SuitModule.SUBLIGHT_ENGINE) set(RocketFeature.engine.get(),
                if (removing) RocketEngine.FUEL_ENGINE else if (module == SuitModule.ION_ENGINE) RocketEngine.ION_ENGINE else RocketEngine.SUBLIGHT_ENGINE)
        }
        player.inventory.setChanged()
        return true
    }
}

internal data class MachineAction(val pos: BlockPos, val action: Int, val value: Float = 0f) : CustomPacketPayload {
    override fun type() = TYPE
    companion object {
        val TYPE = CustomPacketPayload.Type<MachineAction>(Foundation.id("gs_machine_action"))
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, MachineAction> = StreamCodec.composite(
            BlockPos.STREAM_CODEC, MachineAction::pos,
            ByteBufCodecs.VAR_INT, MachineAction::action,
            ByteBufCodecs.FLOAT, MachineAction::value,
            ::MachineAction,
        )

        fun register(event: RegisterPayloadHandlersEvent) {
            event.registrar("1").playToServer(TYPE, CODEC) { payload, context ->
                val player = context.player()
                if (!player.isAlive || player.isSpectator || !payload.value.isFinite()) return@playToServer
                val menu = player.containerMenu as? MachineMenu<*>
                val machine = menu?.machine
                if (machine != null && machine.blockPos == payload.pos && menu.stillValid(player)) {
                    when (machine) {
                        is LiquidSeparatorBlockEntity -> if (payload.action == 0) machine.toggleReverse()
                        is GasCollectorBlockEntity -> if (payload.action == 0) machine.toggleVisible()
                        is ModificationTableBlockEntity -> SuitModule.entries.getOrNull(payload.action)?.let { machine.toggleModule(player, it) }
                        is AreaBlockEntity -> when (payload.action) {
                            0 -> machine.visible = !machine.visible
                            1 -> if (payload.value in 0f..2f) machine.strength = payload.value
                        }
                    }
                }
            }
        }
    }
}
