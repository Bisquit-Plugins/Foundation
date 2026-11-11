package host.bisquit.space.gsmachine

import host.bisquit.space.admin.AdminConfig
import host.bisquit.space.energy.EnergyBuffer
import host.bisquit.space.energy.gj
import host.bisquit.space.fluid.CanisterItem
import host.bisquit.space.fluid.SpaceFluidType
import host.bisquit.space.fluid.SpaceFluids
import host.bisquit.space.machine.*
import host.bisquit.space.oxygen.Breathability
import host.bisquit.space.space.Atmosphere
import host.bisquit.space.space.celestialBody
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.HolderLookup
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.BaseFireBlock
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.energy.IEnergyStorage
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.FluidUtil
import net.neoforged.neoforge.fluids.capability.IFluidHandler
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.*

object GsFluidMachines : MachineFamily() {
    val FUEL = blockEntity("fuel_generator", { pos, state -> FluidGeneratorBlockEntity(pos, state, false) })
    val GAS = blockEntity("gas_generator", { pos, state -> FluidGeneratorBlockEntity(pos, state, true) })
    val COLLECTOR = blockEntity("gas_collector", ::GasCollectorBlockEntity)
    val BURNER = blockEntity("gas_burner", ::GasBurnerBlockEntity)
    val EXTRACTOR = blockEntity("liquid_extractor", ::LiquidExtractorBlockEntity)
    val SEPARATOR = blockEntity("liquid_separator", ::LiquidSeparatorBlockEntity)
    val FUEL_MENU = menu<FluidGeneratorBlockEntity>("fuel_generator") { slot(0, 16, 14); playerInventory(102) }
    val GAS_MENU = menu<FluidGeneratorBlockEntity>("gas_generator") { slot(0, 16, 14); playerInventory(102) }
    val COLLECTOR_MENU = menu<GasCollectorBlockEntity>("gas_collector") {
        slot(0, 79, 101); slot(1, 80, 63); slot(2, 6, 18)
        repeat(4) { slot(3 + it, 177, 18 + 21 * it) }
        playerInventory(137)
    }
    val BURNER_MENU = menu<GasBurnerBlockEntity>("gas_burner") { slot(0, 79, 91); playerInventory(137) }
    val EXTRACTOR_MENU = menu<LiquidExtractorBlockEntity>("liquid_extractor") {
        slot(0, 10, 80); slot(1, 79, 63)
        repeat(4) { slot(3 + it, 177, 18 + 21 * it) }
        playerInventory(122)
    }
    val SEPARATOR_MENU = menu<LiquidSeparatorBlockEntity>("liquid_separator") {
        slot(0, 79, 91); slot(1, 10, 19); slot(2, 79, 19); slot(3, 145, 19)
        repeat(4) { slot(4 + it, 179, 18 + 21 * it) }
        playerInventory(137)
        machine.outputSync.forEach { sync -> track(sync::fluidId); track(sync::amount) }
    }
}

internal fun FluidStack.isGas() = (fluid.fluidType as? SpaceFluidType)?.gaseous == true

internal fun containerSlot() = MachineSlot({ it.`is`(Items.BUCKET) || FluidUtil.getFluidHandler(it).isPresent }, extract = true)

/** FluidUtil operates on a copy and returns the changed canister or bucket, including its data components. */
internal fun MachineInventory.transferContainer(slot: Int, tank: IFluidHandler, intoTank: Boolean) {
    val stack = this[slot]
    if (stack.isEmpty || stack.count != 1) return
    if (!intoTank && stack.item is CanisterItem && tank.getFluidInTank(0).fluid === SpaceFluids.OXYGEN.source.get()) {
        fillOxygenCanister(slot, tank)
        return
    }
    val result = if (intoTank) FluidUtil.tryEmptyContainer(stack, tank, Int.MAX_VALUE, null, true)
        else FluidUtil.tryFillContainer(stack, tank, Int.MAX_VALUE, null, true)
    if (result.isSuccess) this[slot] = result.result
}

/** GSUtils packs gaseous oxygen into the LOX canister at one mB per canister unit. */
private fun MachineInventory.fillOxygenCanister(slot: Int, tank: IFluidHandler) {
    val handler = FluidUtil.getFluidHandler(this[slot].copy()).orElse(null) ?: return
    val offered = tank.drain(Int.MAX_VALUE, SIMULATE)
    val liquid = FluidStack(SpaceFluids.LIQUID_OXYGEN.source, offered.amount, offered.componentsPatch)
    val accepted = handler.fill(liquid, SIMULATE)
    if (accepted <= 0) return
    val drained = tank.drain(offered.copyWithAmount(accepted), EXECUTE)
    handler.fill(FluidStack(SpaceFluids.LIQUID_OXYGEN.source, drained.amount, drained.componentsPatch), EXECUTE)
    this[slot] = handler.container
}

/** Generates at the recipe's rate; liquids warm up, gases generate immediately. */
class FluidGeneratorBlockEntity(pos: BlockPos, state: BlockState, val gas: Boolean) :
    MachineBlockEntity(if (gas) GsFluidMachines.GAS.get() else GsFluidMachines.FUEL.get(), pos, state) {
    override val energy = EnergyBuffer(gj(16000), Int.MAX_VALUE, 0)
    override val redstoneControl = false
    override val fluidTank = tank(if (gas) 5000 else 4000) { stack -> fuel(stack) != null }
    override val fluidInputs = setOf(Face.LEFT)
    override val inventory = slots(containerSlot())
    override val menuType = if (gas) GsFluidMachines.GAS_MENU else GsFluidMachines.FUEL_MENU
    var heat by saved(0f)
    var fuelTicks by saved(0)
    var outputRate by saved(gj(if (gas) 179 else 80))
    private var extracted = 0
    val generating get() = gj(if (gas) heat else (heat - 1).coerceAtLeast(0f))

    private fun fuel(stack: FluidStack) = level?.recipeManager?.getAllRecipesFor(GsFluidRecipes.GENERATOR_FUEL.get())
        ?.firstOrNull { it.value.gas == gas && it.value.matches(FluidMachineInput(stack), checkNotNull(level)) }?.value

    val powerOutput: IEnergyStorage = object : IEnergyStorage by energy.output {
        override fun extractEnergy(toExtract: Int, simulate: Boolean): Int {
            val amount = energy.extractEnergy(minOf(toExtract, (outputRate - extracted).coerceAtLeast(0)), simulate)
            if (!simulate) extracted += amount
            return amount
        }
    }

    fun sidedPower(side: Direction?) = when (side) { null, Face.RIGHT.of(facing) -> powerOutput; else -> null }

    override fun tick() {
        extracted = 0
        inventory.transferContainer(0, fluidTank, true)
        if (!gas && level?.random?.nextInt(20) == 0) {
            val world = level ?: return
            if (BuiltInRegistries.BLOCK.getKey(world.getBlockState(worldPosition.below()).block).path == "io_lava_geyser" &&
                world.getFluidState(worldPosition.below(2)).let { it.isSource && it.type === net.minecraft.world.level.material.Fluids.LAVA }) {
                fluidTank.fill(FluidStack(net.minecraft.world.level.material.Fluids.LAVA, 1), EXECUTE)
            }
        }
        val recipe = fuel(fluidTank.fluid)
        if (recipe == null || fluidTank.fluidAmount < recipe.fuel.amount) {
            heat = 0f
            fuelTicks = 0
        } else if (energy.space > 0) {
            if (++fuelTicks >= recipe.duration) {
                fluidTank.drain(recipe.fuel.amount, EXECUTE)
                fuelTicks = 0
            }
            val factor = (if (gas) AdminConfig.coefficientGasGenerator else AdminConfig.coefficientFuelGenerator).get().toFloat()
            heat = if (gas) 180 * recipe.multiplier * factor
                else minOf(heat + maxOf(heat * 0.005f, 0.3f), (81 * recipe.multiplier * factor - 1).coerceAtLeast(0f))
            outputRate = gj((if (gas) 180 * recipe.multiplier * factor + 1 else 81 * recipe.multiplier * factor - 1).coerceAtLeast(0f))
            energy.stored += generating
        }
        val world = level ?: return
        val side = Face.RIGHT.of(facing)
        val target = worldPosition.relative(side)
        if (!world.hasChunkAt(target)) return
        val receiver = world.getCapability(Capabilities.EnergyStorage.BLOCK, target, side.opposite) ?: return
        val offered = powerOutput.extractEnergy(outputRate, true)
        powerOutput.extractEnergy(receiver.receiveEnergy(offered, false), false)
    }
}

/** Selects the most abundant gas that has a corresponding gas fluid. Water vapor is not collectable. */
fun collectableGas(gases: List<Atmosphere.Gas>): SpaceFluids.Entry? = gases.firstNotNullOfOrNull { gas ->
    when (gas) {
        Atmosphere.Gas.NITROGEN -> SpaceFluids.NITROGEN
        Atmosphere.Gas.OXYGEN -> SpaceFluids.OXYGEN
        Atmosphere.Gas.CARBON_DIOXIDE -> SpaceFluids.CARBON_DIOXIDE
        Atmosphere.Gas.METHANE -> SpaceFluids.METHANE
        Atmosphere.Gas.HYDROGEN -> SpaceFluids.HYDROGEN
        Atmosphere.Gas.HELIUM -> SpaceFluids.HELIUM
        Atmosphere.Gas.ARGON -> SpaceFluids.ARGON
        Atmosphere.Gas.WATER -> null
    }
}

class GasCollectorBlockEntity(pos: BlockPos, state: BlockState) : MachineBlockEntity(GsFluidMachines.COLLECTOR.get(), pos, state) {
    override val energy = EnergyBuffer(gj(20000), gj(75 + 55 * 4))
    override val energyInput = Face.BOTTOM
    override val batterySlot = 0
    override val inventory = slots(batterySlot(), containerSlot(), inputSlot { it.isItem("atmospheric_valve") }, *Array(4) { upgradeSlot() })
    override val fluidTank = tank(5000) { it.isGas() }
    override val fluidOutputs = setOf(Face.RIGHT)
    override val menuType = GsFluidMachines.COLLECTOR_MENU
    var progress by saved(0)
    var active by saved(false)
    var visible by saved(false)
    val radius get() = 2 + 2 * (3..6).count { inventory[it].isItem("module_expander") }
    private val speed get() = (3..6).count { inventory[it].isItem("module_speed") }
    override val energyUsage get() = gj(75 + 55 * speed - 15 * (3..6).count { inventory[it].isItem("module_energy") }).coerceAtLeast(0)

    private fun atmosphere() = level?.celestialBody?.value()?.environment?.atmosphere?.gases.orEmpty()
    private fun canCollect() = !disabled && inventory[2].isItem("atmospheric_valve") &&
        level?.getBlockState(worldPosition.above())?.isSolidRender(checkNotNull(level), worldPosition.above()) == false &&
        collectableGas(atmosphere())?.let { fluidTank.fill(FluidStack(it.source, 1000), SIMULATE) == 1000 } == true
    override fun shouldUseEnergy() = canCollect()

    internal fun collect(gases: List<Atmosphere.Gas>): Int = collectableGas(gases)?.let { gas ->
        val stack = FluidStack(gas.source, 1000)
        if (fluidTank.fill(stack, SIMULATE) == stack.amount) fluidTank.fill(stack, EXECUTE) else 0
    } ?: 0

    override fun tick() {
        inventory.transferContainer(1, fluidTank, false)
        val running = canCollect() && (hasEnoughEnergyToRun || energyUsage == 0 && energy.stored > 0) && !redstoneOff
        if (active != running) { active = running; syncBlock() }
        if (!running) { progress = 0; return }
        progress += 1 + speed
        if (progress >= 30) { collect(atmosphere()); progress = 0 }
    }

    fun toggleVisible() { visible = !visible; syncBlock() }
    private fun syncBlock() = level?.sendBlockUpdated(worldPosition, blockState, blockState, Block.UPDATE_CLIENTS)
    override fun getUpdateTag(registries: HolderLookup.Provider): CompoundTag = saveWithoutMetadata(registries)
    override fun getUpdatePacket() = ClientboundBlockEntityDataPacket.create(this)
}

class GasBurnerBlockEntity(pos: BlockPos, state: BlockState) : MachineBlockEntity(GsFluidMachines.BURNER.get(), pos, state) {
    override val energy = EnergyBuffer(gj(15000), gj(25))
    override val energyInput = Face.BOTTOM
    override val energyUsage = gj(25)
    override val batterySlot = 0
    override val inventory = slots(batterySlot())
    override val fluidTank = tank(3000) { it.isGas() }
    override val fluidInputs = setOf(Face.RIGHT)
    override val menuType = GsFluidMachines.BURNER_MENU
    var progress by saved(0)
    var active by saved(false)
    override fun shouldUseEnergy() = !disabled && !fluidTank.isEmpty

    override fun tick() {
        val world = level ?: return
        val running = shouldUseEnergy() && hasEnoughEnergyToRun
        if (active != running) {
            active = running
            world.sendBlockUpdated(worldPosition, blockState, blockState, Block.UPDATE_CLIENTS)
        }
        if (!running) { progress = 0; return }
        if (++progress < 20) return
        progress = 0
        val above = worldPosition.above()
        if (Breathability.isBreathable(world, Vec3.atCenterOf(above)) && BaseFireBlock.canBePlacedAt(world, above, Direction.UP)) {
            world.setBlockAndUpdate(above, BaseFireBlock.getState(world, above))
        }
        fluidTank.drain(100, EXECUTE)
    }

    override fun getUpdateTag(registries: HolderLookup.Provider): CompoundTag = saveWithoutMetadata(registries)
    override fun getUpdatePacket() = ClientboundBlockEntityDataPacket.create(this)
}

class LiquidExtractorBlockEntity(pos: BlockPos, state: BlockState) : MachineBlockEntity(GsFluidMachines.EXTRACTOR.get(), pos, state) {
    override val energy = EnergyBuffer(gj(16000), gj(45))
    override val energyInput = Face.LEFT
    override val energyUsage get() = gj(45 - 15 * (3..6).count { inventory[it].isItem("module_energy") }).coerceAtLeast(0)
    override val batterySlot = 0
    override val inventory = slots(batterySlot(), containerSlot(), MachineSlot({ false }, insert = null), *Array(4) { upgradeSlot() })
    override val fluidTank = tank(3000) { !it.isGas() }
    override val fluidOutputs = setOf(Face.RIGHT)
    override val menuType = GsFluidMachines.EXTRACTOR_MENU
    var progress by saved(0)
    var scan by saved(0)
    private val range get() = 1 + 2 * (3..6).count { inventory[it].isItem("module_expander") }
    override fun shouldUseEnergy() = !disabled && fluidTank.space > 0

    override fun tick() {
        inventory.transferContainer(1, fluidTank, false)
        if (!shouldUseEnergy()) { progress = 0; return }
        if (redstoneOff || !hasEnoughEnergyToRun && !(energyUsage == 0 && energy.stored > 0)) {
            if (progress > 0 && level?.random?.nextInt(4) == 0) progress--
            return
        }
        if (++progress < 30) return
        progress = 0
        if (pump(worldPosition.relative(facing))) return
        val diameter = 2 * range + 1
        val index = scan.mod(diameter * diameter)
        scan = (index + 1).mod(diameter * diameter)
        pump(worldPosition.offset(index % diameter - range, -1, index / diameter - range))
    }

    private fun pump(pos: BlockPos): Boolean {
        val world = level ?: return false
        if (!world.hasChunkAt(pos)) return false
        val state = world.getBlockState(pos)
        val recipe = world.recipeManager.getAllRecipesFor(GsFluidRecipes.LIQUID_EXTRACTING.get())
            .firstOrNull { it.value.matches(FluidMachineInput(block = state), world) }?.value
        if (recipe != null) {
            if (fluidTank.fill(recipe.fluid, SIMULATE) != recipe.fluid.amount) return false
            fluidTank.fill(recipe.fluid, EXECUTE)
            return true
        }
        val source = state.fluidState
        if (!source.isSource || source.isEmpty || source.type.fluidType.let { (it as? SpaceFluidType)?.gaseous == true }) return false
        val stack = FluidStack(source.type, 1000)
        if (fluidTank.fill(stack, SIMULATE) != stack.amount) return false
        if (state.block is net.minecraft.world.level.block.BucketPickup) {
            val pickedUp = (state.block as net.minecraft.world.level.block.BucketPickup).pickupBlock(null, world, pos, state)
            if (pickedUp.isEmpty) return false
        } else if (state.block is net.minecraft.world.level.block.LiquidBlock) world.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState())
        else return false
        fluidTank.fill(stack, EXECUTE)
        return true
    }
}
