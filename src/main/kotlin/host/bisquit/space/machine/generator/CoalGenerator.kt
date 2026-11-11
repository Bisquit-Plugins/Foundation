package host.bisquit.space.machine.generator

import host.bisquit.space.energy.EnergyBuffer
import host.bisquit.space.energy.gj
import host.bisquit.space.machine.Face
import host.bisquit.space.machine.MachineBlockEntity
import host.bisquit.space.machine.MachineFamily
import host.bisquit.space.machine.MachineSlot
import host.bisquit.space.machine.inputSlot
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceLocation
import net.minecraft.tags.TagKey
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.state.BlockState
import net.neoforged.neoforge.common.Tags

object Generators : MachineFamily() {
    val COAL_GENERATOR = blockEntity("coal_generator", ::CoalGeneratorBlockEntity)
    val COAL_GENERATOR_MENU = menu<CoalGeneratorBlockEntity>("coal_generator") {
        slot(0, 33, 34)
        playerInventory()
    }
}

/**
 * Burns coal to heat its hull. Heat climbs while fuel burns and falls when it runs out; above [MIN_HEAT] the excess
 * becomes power, so a full-heat generator makes 120 gJ (75 FE) a tick, sent out of its left side.
 */
class CoalGeneratorBlockEntity(pos: BlockPos, state: BlockState) : MachineBlockEntity(Generators.COAL_GENERATOR.get(), pos, state) {
    override val energy = EnergyBuffer(gj(16000), gj(MAX_HEAT - MIN_HEAT))
    override val energyOutput = Face.LEFT
    override val inventory = slots(MachineSlot({ burnTime(it) > 0 }, extract = true))
    override val menuType = Generators.COAL_GENERATOR_MENU

    /** Hull heat in 1.12 gJ per tick. */
    var heat by saved(0f)
    var burnTime by saved(0)

    val generating get() = gj(heat - MIN_HEAT).coerceAtLeast(0)

    override fun tick() {
        energy.stored += generating
        if (burnTime > 0) {
            burnTime--
            heat = minOf(heat + maxOf(heat * 0.005f, ACCELERATION), MAX_HEAT)
        }
        if (burnTime <= 0) {
            val fuel = burnTime(inventory[0])
            if (fuel > 0) {
                burnTime = fuel
                inventory.extractItem(0, 1, false)
            }
        }
        if (burnTime <= 0) heat = maxOf(heat - ACCELERATION, 0f)
    }

    companion object {
        const val MAX_HEAT = 150f
        const val MIN_HEAT = 30f
        private const val ACCELERATION = 0.3f

        private val CHARCOAL_BLOCKS = tag("storage_blocks/charcoal")
        private val COAL_DUSTS = tag("dusts/coal")
        private val CHARCOAL_DUSTS = tag("dusts/charcoal")

        private fun tag(path: String): TagKey<Item> = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", path))

        /** Ticks one item of [stack] burns for, or 0 if it is not coal. */
        fun burnTime(stack: ItemStack) = when {
            stack.`is`(Items.COAL) -> 320
            stack.`is`(Items.CHARCOAL) -> 160
            stack.`is`(Tags.Items.STORAGE_BLOCKS_COAL) -> 3200
            stack.`is`(CHARCOAL_BLOCKS) -> 1600
            stack.`is`(COAL_DUSTS) -> 220
            stack.`is`(CHARCOAL_DUSTS) -> 120
            else -> 0
        }
    }
}
