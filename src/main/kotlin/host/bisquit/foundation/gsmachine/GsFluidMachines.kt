package host.bisquit.foundation.gsmachine

import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.energy.EnergyBuffer
import host.bisquit.foundation.energy.gj
import host.bisquit.foundation.fluid.CanisterItem
import host.bisquit.foundation.fluid.SpaceFluidType
import host.bisquit.foundation.fluid.SpaceFluids
import host.bisquit.foundation.machine.*
import host.bisquit.foundation.oxygen.Breathability
import host.bisquit.foundation.recipe.recipesOf
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.HolderLookup
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.item.Items
import net.minecraft.world.item.crafting.RecipeManager
import net.minecraft.world.level.block.BaseFireBlock
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.BucketPickup
import net.minecraft.world.level.block.LiquidBlock
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.material.Fluids
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.capabilities.BlockCapabilityCache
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
    private var fuelMultiplier by saved(1f)
    private var extracted = 0
    val generating get() = gj(if (gas) heat else (heat - 1).coerceAtLeast(0f))

    private var receiver: BlockCapabilityCache<IEnergyStorage, Direction?>? = null
    private var fuelRecipes: RecipeManager? = null
    private var fuelFluid = FluidStack.EMPTY
    private var fuelRecipe: GeneratorFuelRecipe? = null

    /** Fuel matches by fluid and components alone, so the last answer holds until the fluid changes or recipes reload. */
    private fun fuel(stack: FluidStack): GeneratorFuelRecipe? {
        val level = level ?: return null
        if (fuelRecipes !== level.recipeManager || !FluidStack.isSameFluidSameComponents(fuelFluid, stack) || fuelFluid.isEmpty != stack.isEmpty) {
            fuelRecipes = level.recipeManager
            fuelFluid = stack.copyWithAmount(1)
            fuelRecipe = level.recipeManager.recipesOf(GsFluidRecipes.GENERATOR_FUEL.get())
                .firstOrNull { it.value.gas == gas && it.value.matches(FluidMachineInput(stack), level) }?.value
        }
        return fuelRecipe
    }

    val powerOutput: IEnergyStorage = object : IEnergyStorage by energy.output {
        override fun extractEnergy(toExtract: Int, simulate: Boolean): Int {
            val amount = energy.extractEnergy(minOf(toExtract, (outputRate - extracted).coerceAtLeast(0)), simulate)
            if (!simulate) extracted += amount
            return amount
        }
    }

    fun sidedPower(side: Direction?) = when (side) { null, Face.RIGHT.of(facing) -> powerOutput; else -> null }

    override fun setRemoved() {
        receiver = null
        super.setRemoved()
    }

    override fun tick() {
        extracted = 0
        energy.stored += generating
        inventory.transferContainer(0, fluidTank, true)
        if (!gas && level?.random?.nextInt(20) == 0) {
            val world = level ?: return
            if (BuiltInRegistries.BLOCK.getKey(world.getBlockState(worldPosition.below()).block).path == "io_lava_geyser" &&
                world.getFluidState(worldPosition.below(2)).let { it.isSource && it.type === Fluids.LAVA }) {
                fluidTank.fill(FluidStack(Fluids.LAVA, 1), EXECUTE)
            }
        }
        val world = level as? ServerLevel ?: return
        val side = Face.RIGHT.of(facing)
        val target = worldPosition.relative(side)
        val offered = powerOutput.extractEnergy(outputRate, true)
        if (offered > 0 && world.hasChunkAt(target)) {
            val cache = receiver?.takeIf { it.pos() == target && it.context() == side.opposite }
                ?: BlockCapabilityCache.create(Capabilities.EnergyStorage.BLOCK, world, target, side.opposite).also { receiver = it }
            cache.capability?.let { powerOutput.extractEnergy(it.receiveEnergy(offered, false), false) }
        }
        val recipe = fuel(fluidTank.fluid)
        if (recipe == null || fluidTank.fluidAmount <= if (gas) recipe.fuel.amount else 0) {
            heat = 0f
            fuelTicks = 0
        } else if (energy.space > 0) {
            fuelTicks = (ticks % recipe.duration).toInt()
            if (fuelTicks == 0) {
                fluidTank.drain(recipe.fuel.amount, EXECUTE)
                fuelMultiplier = recipe.multiplier
            }
            val factor = (if (gas) AdminConfig.coefficientGasGenerator else AdminConfig.coefficientFuelGenerator).get().toFloat()
            heat = if (gas) 180 * fuelMultiplier * factor
                else minOf(heat + maxOf(heat * 0.005f, 0.3f), (81 * fuelMultiplier * factor - 1).coerceAtLeast(0f))
            outputRate = gj((if (gas) 180 * fuelMultiplier * factor + 1 else 81 * fuelMultiplier * factor - 1).coerceAtLeast(0f))
        }
    }
}

class GasCollectorBlockEntity(pos: BlockPos, state: BlockState) : MachineBlockEntity(GsFluidMachines.COLLECTOR.get(), pos, state) {
    override val energy = EnergyBuffer(gj(20000), machinePower(45, 60))
    override val energyInput = Face.BOTTOM
    override val batterySlot = 0
    override val inventory = slots(batterySlot(), containerSlot(), inputSlot(), *Array(4) { upgradeSlot() })
    override val fluidTank = tank(5000) { it.isGas() }
    override val fluidOutputs = setOf(Face.RIGHT)
    override val menuType = GsFluidMachines.COLLECTOR_MENU
    var progress by saved(0)
    var active by saved(false)
    var visible by saved(false)
    private var drainX by saved(-2)
    private var drainY by saved(0)
    private var drainZ by saved(-2)
    private var renderRadius = 2
    val radius get() = if (level?.isClientSide == true) renderRadius else 2 + 2 * (3..6).count { inventory[it].isItem("module_expander") }
    private val speed get() = (3..6).count { inventory[it].isItem("module_speed") }
    override val energyUsage get(): Int {
        val efficiency = (3..6).count { inventory[it].isItem("module_energy") }
        return machinePower(75 + 55 * speed - 15 * efficiency, 90 + 60 * speed - 20 * efficiency).coerceAtLeast(0)
    }

    private fun canCollect() = !disabled && !inventory[2].isEmpty &&
        level?.getBlockState(worldPosition.above())?.isSolidRender(checkNotNull(level), worldPosition.above()) == false &&
        fluidTank.space >= 1000
    override fun shouldUseEnergy() = canCollect()

    /** Examines the next position of the scan, which walks the cube above the collector, and takes a gas source there. */
    internal fun collect() {
        val world = level ?: return
        val radius = radius
        if (drainX !in -radius..radius || drainZ !in -radius..radius || drainY !in 0..radius) {
            drainX = -radius; drainY = 0; drainZ = -radius
        }
        val pos = worldPosition.offset(drainX, drainY, drainZ)
        if (drainX++ == radius) { drainX = -radius; drainZ++ }
        if (drainZ == radius + 1) { drainZ = -radius; drainY++ }
        if (drainY == radius + 1) { drainX = -radius; drainY = 0; drainZ = -radius }
        if (!world.hasChunkAt(pos)) return
        val state = world.getBlockState(pos)
        val source = state.fluidState
        if (state.block !is LiquidBlock || !source.isSource) return
        val fluid = FluidStack(source.type, 1000)
        if (fluid.isGas() && fluidTank.fill(fluid, SIMULATE) == fluid.amount) {
            fluidTank.fill(fluid, EXECUTE)
            world.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState())
        }
    }

    override fun tick() {
        inventory.transferContainer(1, fluidTank, false)
        val running = canCollect() && (hasEnoughEnergyToRun || energyUsage == 0 && energy.stored > 0) && !redstoneOff
        if (active != running) { active = running; syncBlock() }
        if (!running) { progress = 0; return }
        energy.maxExtract = energyUsage
        progress += 1 + speed
        if (progress >= 30) { collect(); progress = 0 }
    }

    fun toggleVisible() { visible = !visible; syncBlock() }
    private fun syncBlock() = level?.sendBlockUpdated(worldPosition, blockState, blockState, Block.UPDATE_CLIENTS)
    override fun getUpdateTag(registries: HolderLookup.Provider) = CompoundTag().apply {
        putBoolean("active", active)
        putBoolean("visible", visible)
        putInt("RenderRadius", radius)
    }
    override fun handleUpdateTag(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.handleUpdateTag(tag, registries)
        if (tag.contains("RenderRadius")) renderRadius = tag.getInt("RenderRadius")
    }
    override fun inventoryChanged(slot: Int) {
        if (slot in 3..6) syncBlock()
    }
}

class GasBurnerBlockEntity(pos: BlockPos, state: BlockState) : MachineBlockEntity(GsFluidMachines.BURNER.get(), pos, state) {
    override val energy = EnergyBuffer(gj(15000), gj(25))
    override val energyInput = Face.BOTTOM
    override val energyUsage get() = machinePower(25, 45)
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

    override fun getUpdateTag(registries: HolderLookup.Provider) = CompoundTag().apply { putBoolean("active", active) }
}

class LiquidExtractorBlockEntity(pos: BlockPos, state: BlockState) : MachineBlockEntity(GsFluidMachines.EXTRACTOR.get(), pos, state) {
    override val energy = EnergyBuffer(gj(16000), machinePower(45, 60))
    override val energyInput = Face.LEFT
    override val energyUsage get(): Int {
        val efficiency = (3..6).count { inventory[it].isItem("module_energy") }
        return machinePower(45 - 15 * efficiency, 60 - 20 * efficiency).coerceAtLeast(0)
    }
    override val batterySlot = 0
    override val inventory = slots(batterySlot(), containerSlot(), MachineSlot({ false }, insert = null), *Array(4) { upgradeSlot() })
    override val fluidTank = tank(3000) { !it.isGas() }
    override val fluidOutputs = setOf(Face.RIGHT)
    override val menuType = GsFluidMachines.EXTRACTOR_MENU
    var progress by saved(0)
    var scan by saved(0)
    private val range get() = 1 + 2 * (3..6).count { inventory[it].isItem("module_expander") }
    override fun shouldUseEnergy() = !disabled && progress > 0

    override fun tick() {
        inventory.transferContainer(1, fluidTank, false)
        if (disabled || fluidTank.space <= 0) { progress = 0; return }
        energy.maxExtract = energyUsage
        if (redstoneOff || !hasEnoughEnergyToRun && !(energyUsage == 0 && energy.stored > 0)) {
            if (progress in 1 until 30 && level?.random?.nextInt(4) == 0) progress++
            return
        }
        if (progress == 0) { progress = 30; return }
        if (--progress > 0) return
        progress = 30
        val diameter = 2 * range + 1
        val index = scan.mod(diameter * diameter)
        scan = (index + 1).mod(diameter * diameter)
        pump(worldPosition.offset(index % diameter - range, -1, index / diameter - range))
    }

    private fun pump(pos: BlockPos): Boolean {
        val world = level ?: return false
        if (!world.hasChunkAt(pos)) return false
        val state = world.getBlockState(pos)
        val recipe = world.recipeManager.recipesOf(GsFluidRecipes.LIQUID_EXTRACTING.get())
            .firstOrNull { it.value.matches(FluidMachineInput(block = state), world) }?.value
        if (recipe != null) {
            return fluidTank.fill(recipe.fluid, EXECUTE) > 0
        }
        val source = state.fluidState
        if (!source.isSource || source.isEmpty || source.type.fluidType.let { (it as? SpaceFluidType)?.gaseous == true }) return false
        val stack = FluidStack(source.type, 1000)
        if (fluidTank.fill(stack, SIMULATE) < stack.amount) return false
        val block = state.block
        if (block is BucketPickup) {
            val pickedUp = block.pickupBlock(null, world, pos, state)
            if (pickedUp.isEmpty) return false
        } else if (state.block is LiquidBlock) world.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState())
        else return false
        fluidTank.fill(stack, EXECUTE)
        return true
    }
}
