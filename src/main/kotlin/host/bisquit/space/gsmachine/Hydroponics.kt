package host.bisquit.space.gsmachine

import host.bisquit.space.energy.EnergyBuffer
import host.bisquit.space.energy.gj
import host.bisquit.space.machine.*
import net.minecraft.core.BlockPos
import net.minecraft.core.HolderLookup
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.CropBlock
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.material.Fluids
import net.neoforged.neoforge.fluids.FluidStack

object GsHydroponics : MachineFamily() {
    val BASE = blockEntity("hydroponic_base", ::HydroponicBaseBlockEntity)
    val FARM = blockEntity("hydroponic_farm", ::HydroponicFarmBlockEntity)
    val MENU = menu<HydroponicBaseBlockEntity>("hydroponic_base") {
        slot(0, 78, 120)
        slot(1, 7, 44)
        repeat(machine.moduleLevel) { index ->
            slot(2 + index * 2, 41, 77 - 22 * index)
            slot(3 + index * 2, 108, 77 - 22 * index)
            slot(9 + index, 129, 77 - 22 * index)
        }
        slot(8, 7, 24)
        playerInventory(157)
    }
}

data class HydroponicCrop(
    val seed: Item, val product: Item, val secondary: Item, val chance: Int, val block: Block, val stages: Int,
    val randomProduct: Boolean = false, val randomSecondary: Boolean = false, val productCount: Int = 1,
) {
    fun state(progress: Int): BlockState = if (block is CropBlock) block.getStateForAge(progress * block.maxAge / HydroponicBaseBlockEntity.PROCESS_TIME)
        else block.defaultBlockState()
}

internal val hydroponicCrops = listOf(
    HydroponicCrop(Items.WHEAT_SEEDS, Items.WHEAT, Items.WHEAT_SEEDS, 100, Blocks.WHEAT, 7, randomSecondary = true),
    HydroponicCrop(Items.CARROT, Items.CARROT, Items.AIR, 100, Blocks.CARROTS, 3, randomProduct = true),
    HydroponicCrop(Items.POTATO, Items.POTATO, Items.POISONOUS_POTATO, 2, Blocks.POTATOES, 3, randomProduct = true),
    HydroponicCrop(Items.MELON_SEEDS, Items.MELON, Items.AIR, 100, Blocks.MELON_STEM, 1),
    HydroponicCrop(Items.PUMPKIN_SEEDS, Items.PUMPKIN, Items.AIR, 100, Blocks.PUMPKIN_STEM, 3),
    HydroponicCrop(Items.BEETROOT_SEEDS, Items.BEETROOT, Items.BEETROOT_SEEDS, 100, Blocks.BEETROOTS, 3, randomSecondary = true),
    HydroponicCrop(Items.CACTUS, Items.CACTUS, Items.AIR, 100, Blocks.CACTUS, 0, productCount = 2),
    HydroponicCrop(Items.BROWN_MUSHROOM, Items.BROWN_MUSHROOM, Items.AIR, 100, Blocks.BROWN_MUSHROOM, 0, productCount = 2),
)

class HydroponicBaseBlockEntity(pos: BlockPos, state: BlockState) : MachineBlockEntity(GsHydroponics.BASE.get(), pos, state) {
    override val energy = EnergyBuffer(gj(16000), gj(45))
    override val energyInput = Face.BOTTOM
    override val energyUsage = gj(45)
    override val batterySlot = 0
    override val inventory = slots(*List(20) { index -> when (index) {
        0 -> batterySlot()
        1 -> containerSlot()
        2, 4, 6 -> inputSlot { stack -> hydroponicCrops.any { stack.`is`(it.seed) } }
        8 -> inputSlot { it.`is`(Items.BONE_MEAL) || it.isItem("dolomite_meal") }
        3, 5, 7, 9, 10, 11 -> outputSlot()
        else -> MachineSlot({ false }, insert = null)
    } }.toTypedArray())
    override val menuType = GsHydroponics.MENU
    override val fluidTank = tank(16000) { it.fluid === Fluids.WATER }
    override val fluidInputs = setOf(Face.BACK)
    var moduleLevel by saved(0)
    var water: Int
        get() = fluidTank.fluidAmount
        set(value) { fluidTank.fluid = FluidStack(Fluids.WATER, value) }
    var progress0 by saved(0)
    var progress1 by saved(0)
    var progress2 by saved(0)

    fun progress(index: Int) = when (index) { 0 -> progress0; 1 -> progress1; else -> progress2 }
    fun setProgress(index: Int, value: Int) { when (index) { 0 -> progress0 = value; 1 -> progress1 = value; else -> progress2 = value } }
    private fun crop(index: Int) = hydroponicCrops.firstOrNull { inventory[2 + 2 * index].`is`(it.seed) }
    private fun canProcess() = !disabled && moduleLevel > 0 && water >= 10 * moduleLevel && (0 until moduleLevel).all { index ->
        crop(index)?.let { inventory.fits(listOf(3 + index * 2), ItemStack(it.product, it.productCount + if (it.randomProduct) 2 else 0)) &&
            (it.secondary == Items.AIR || inventory.fits(listOf(9 + index), ItemStack(it.secondary, if (it.randomSecondary) 2 else 1))) } == true
    }

    override fun shouldUseEnergy() = canProcess()

    override fun tick() {
        val level = level ?: return
        val modules = (1..3).takeWhile { level.getBlockEntity(worldPosition.above(it)) is HydroponicFarmBlockEntity }.size
        if (modules != moduleLevel) {
            moduleLevel = modules
            level.sendBlockUpdated(worldPosition, blockState, blockState, Block.UPDATE_CLIENTS)
        }
        inventory.transferContainer(1, fluidTank, true)
        if (canProcess() && hasEnoughEnergyToRun) {
            water--
            for (index in 0 until moduleLevel) {
                var progress = progress(index) + 1
                if (progress % 100 == 0 && !inventory[8].isEmpty) {
                    progress += 2000
                    inventory.extractItem(8, 1, false)
                }
                if (progress >= PROCESS_TIME) {
                    harvest(index)
                    progress = 0
                }
                setProgress(index, progress)
            }
        } else if (!canProcess()) {
            repeat(3) { setProgress(it, 0) }
        }
        repeat(moduleLevel) { index ->
            val farm = level.getBlockEntity(worldPosition.above(index + 1)) as? HydroponicFarmBlockEntity ?: return@repeat
            farm.updatePlant(crop(index)?.let(hydroponicCrops::indexOf) ?: -1, progress(index))
        }
    }

    private fun harvest(index: Int) {
        val crop = crop(index) ?: return
        val random = level?.random ?: return
        inventory.output(listOf(3 + index * 2), ItemStack(crop.product, crop.productCount + if (crop.randomProduct) random.nextInt(3) else 0))
        if (crop.secondary != Items.AIR && random.nextInt(101 - crop.chance) == 0) {
            inventory.output(listOf(9 + index), ItemStack(crop.secondary, 1 + if (crop.randomSecondary) random.nextInt(2) else 0))
        }
        inventory.extractItem(2 + index * 2, 1, false)
    }

    override fun getUpdateTag(registries: HolderLookup.Provider): CompoundTag = saveWithoutMetadata(registries)
    override fun getUpdatePacket() = ClientboundBlockEntityDataPacket.create(this)

    override fun loadAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.loadAdditional(tag, registries)
        if (!tag.contains("Tank") && tag.contains("water")) water = tag.getInt("water")
    }

    companion object { const val PROCESS_TIME = 12000 }
}

/** The base owns growth and items; each stacked farm only synchronizes the crop it renders. */
class HydroponicFarmBlockEntity(pos: BlockPos, state: BlockState) : MachineBlockEntity(GsHydroponics.FARM.get(), pos, state) {
    var crop by saved(-1)
    var progress by saved(0)
    val plantState get() = hydroponicCrops.getOrNull(crop)?.state(progress)

    fun updatePlant(crop: Int, progress: Int) {
        if (this.crop == crop && this.progress / 100 == progress / 100) return
        this.crop = crop
        this.progress = progress
        level?.sendBlockUpdated(worldPosition, blockState, blockState, Block.UPDATE_CLIENTS)
    }

    override fun getUpdateTag(registries: HolderLookup.Provider): CompoundTag = saveWithoutMetadata(registries)
    override fun getUpdatePacket() = ClientboundBlockEntityDataPacket.create(this)
}
