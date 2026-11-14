package host.bisquit.foundation.refining

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.machine.Face
import host.bisquit.foundation.machine.gui
import host.bisquit.foundation.machine.inputSlot
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.HolderLookup
import net.minecraft.nbt.CompoundTag
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.BushBlock
import net.minecraft.world.level.block.SaplingBlock
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.material.Fluids
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction

class Terraformer(pos: BlockPos, state: BlockState) : FluidMachine(RefiningMachines.TERRAFORMER.get(), pos, state, if (AdminConfig.hardMode.get()) 60 else 30) {
    override val energyInput = Face.LEFT
    override val batterySlot = 1
    override val fluidTank = tank(2000) { it.fluid.isSame(Fluids.WATER) }
    override val fluidInputs = Face.entries.filterTo(mutableSetOf()) { it != Face.LEFT }
    override val inventory = slots(
        fluidContainer({ fluidTank.isFluidValid(it) }), processingBatterySlot(),
        *Array(4) { inputSlot { it.`is`(Items.BONE_MEAL) } },
        *Array(4) { inputSlot { (it.item as? BlockItem)?.block is BushBlock } },
        *Array(4) { inputSlot { it.`is`(Items.WHEAT_SEEDS) } },
    )
    override val menuType = RefiningMachines.TERRAFORMER_MENU
    var radius by saved(0f)
    var bubbleVisible by saved(true)
    var treesDisabled by saved(false)
    var grassDisabled by saved(false)
    var grassUses by saved(0)
    var treeUses by saved(0)
    var terrainCount by saved(0)
    var grassCount by saved(0)
    private var terrain = mutableListOf<BlockPos>()
    private var grass = mutableListOf<BlockPos>()
    private var scan: Scan? = null
    private val grownTrees = mutableListOf<BlockPos>()
    private var lastActive = false
    private var controlCooldown = 0

    fun toggleOperation(trees: Boolean) {
        if (controlCooldown > 0) return
        if (trees) treesDisabled = !treesDisabled else grassDisabled = !grassDisabled
        controlCooldown = 10
    }

    override fun saveAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.saveAdditional(tag, registries)
        tag.putLongArray("GrownTrees", grownTrees.map(BlockPos::asLong))
    }

    override fun loadAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.loadAdditional(tag, registries)
        grownTrees.clear()
        grownTrees.addAll(tag.getLongArray("GrownTrees").map(BlockPos::of))
        terrain.clear()
        grass.clear()
        scan = null
        lastActive = false
    }

    /** A sweep of the bubble's cube, one x slice per tick, whose results replace the lists when it finishes. */
    private class Scan(val grass: Boolean, val trees: Boolean) {
        var slice = 0
        val terrain = mutableListOf<BlockPos>()
        val grassBlocks = mutableListOf<BlockPos>()
    }

    private fun first(slots: IntRange) = slots.firstOrNull { !inventory[it].isEmpty }
    override fun canProcess() = !grassDisabled || !treesDisabled

    override fun tick() {
        val world = level as? ServerLevel ?: return
        if (controlCooldown > 0) controlCooldown--
        emptyContainer(0, fluidTank)
        active = radius == MAX_RADIUS && hasEnoughEnergyToRun && first(2..5) != null && !fluidTank.isEmpty
        if (active != lastActive || ticks % 60 == 0L) startScan()
        scan?.let { scanSlice(world, it) }
        if (terrain.isNotEmpty() && ticks % 15 == 0L) {
            val pos = terrain.removeAt(world.random.nextInt(terrain.size))
            if (terraformable(world, pos)) {
                val water = world.random.nextInt(40) == 0 && Direction.Plane.HORIZONTAL.all { side ->
                    val neighbor = pos.relative(side)
                    world.hasChunkAt(neighbor) && world.getBlockState(neighbor).isCollisionShapeFullBlock(world, neighbor)
                }
                world.setBlockAndUpdate(pos, if (water) Blocks.WATER.defaultBlockState() else Blocks.GRASS_BLOCK.defaultBlockState())
                if (water) fluidTank.drain(50, FluidAction.EXECUTE)
                else {
                    grassUses++
                    fluidTank.drain(1, FluidAction.EXECUTE)
                    if (grassUses % 4 == 0) first(10..13)?.let { inventory.extractItem(it, 1, false) }
                }
                useBonemeal()
            }
        }
        if (active && !treesDisabled && grass.isNotEmpty() && ticks % 50 == 0L) plant(world)
        terrainCount = terrain.size
        grassCount = grass.size
        radius = (radius + if (hasEnoughEnergyToRun && canProcess()) .1f else -.1f).coerceIn(0f, MAX_RADIUS)
        if (ticks % 3 == 0L) syncIfChanged()
        lastActive = active
    }

    private fun terraformable(world: ServerLevel, pos: BlockPos): Boolean {
        if (!world.hasChunkAt(pos)) return false
        val id = BuiltInRegistries.BLOCK.getKey(world.getBlockState(pos).block)
        val above = world.getBlockState(pos.above())
        return if (id == MARS_REGOLITH) !above.isSolidRender(world, pos.above())
        else id in AIR_EXPOSED_TERRAIN && above.isAir
    }

    private fun startScan() {
        val doGrass = !grassDisabled && first(10..13) != null
        val doTrees = !treesDisabled && first(6..9) != null
        if (!active || !doGrass && !doTrees) {
            terrain.clear()
            grass.clear()
            scan = null
        } else scan = Scan(doGrass, doTrees)
    }

    private fun scanSlice(world: ServerLevel, scan: Scan) {
        val extent = MAX_RADIUS.toInt()
        val x = scan.slice - extent
        val center = worldPosition.center
        for (pos in BlockPos.betweenClosed(worldPosition.offset(x, -extent, -extent), worldPosition.offset(x, extent - 1, extent - 1))) {
            if (world.isOutsideBuildHeight(pos) || !world.hasChunkAt(pos) || center.distanceToSqr(pos.x.toDouble(), pos.y.toDouble(),
                pos.z.toDouble()) >= radius * radius) continue
            if (scan.grass && terraformable(world, pos)) scan.terrain += pos.immutable()
            else if (scan.trees && world.getBlockState(pos).`is`(Blocks.GRASS_BLOCK) && world.getBlockState(pos.above()).isAir) {
                scan.grassBlocks += pos.immutable()
            }
        }
        if (++scan.slice < 2 * extent) return
        terrain = scan.terrain
        grass = scan.grassBlocks
        this.scan = null
    }

    private fun plant(world: ServerLevel) {
        val pos = grass.removeAt(world.random.nextInt(grass.size)).above()
        if (!world.hasChunkAt(pos)) return
        val available = (6..9).filter { !inventory[it].isEmpty }
        if (available.isEmpty() || grownTrees.any { it.distSqr(pos) < 9 } || !world.getBlockState(pos).isAir || !world.getBlockState(pos.below())
            .`is`(Blocks.GRASS_BLOCK)) return
        val slot = available[world.random.nextInt(available.size)]
        val block = (inventory[slot].item as? BlockItem)?.block ?: return
        world.setBlockAndUpdate(pos, block.defaultBlockState())
        if (block is SaplingBlock && world.getMaxLocalRawBrightness(pos) >= 9) {
            block.advanceTree(world, pos, world.getBlockState(pos).setValue(SaplingBlock.STAGE, 1), world.random)
            grownTrees += pos
        } else if (block is BushBlock && world.getMaxLocalRawBrightness(pos) >= 5) {
            repeat(12) {
                val state = world.getBlockState(pos)
                if (state.`is`(block)) state.randomTick(world, pos, world.random)
            }
            if (!world.getBlockState(pos).`is`(block)) grownTrees += pos
        }
        treeUses++
        fluidTank.drain(50, FluidAction.EXECUTE)
        inventory.extractItem(slot, 1, false)
        useBonemeal()
    }

    private fun useBonemeal() {
        if ((grassUses + treeUses) % 4 == 0) first(2..5)?.let { inventory.extractItem(it, 1, false) }
    }

    fun terraformingStatus() = status(gui("refining.terraforming"), when {
        !canProcess() -> gui("refining.disabled")
        fluidTank.isEmpty -> gui("refining.no_water")
        first(2..5) == null -> gui("refining.no_bonemeal")
        !grassDisabled && first(10..13) == null -> gui("refining.no_seeds")
        !treesDisabled && first(6..9) == null -> gui("refining.no_saplings")
        radius < MAX_RADIUS -> gui("refining.bubble_expanding")
        !grassDisabled && terrainCount == 0 -> gui("refining.no_valid_blocks")
        !treesDisabled && grassCount == 0 -> gui("refining.no_valid_blocks")
        else -> null
    })

    override fun getUpdateTag(registries: HolderLookup.Provider) = super.getUpdateTag(registries).apply {
        putFloat("radius", radius)
        putBoolean("bubbleVisible", bubbleVisible)
    }
    override fun getUpdatePacket() = updatePacketIfChanged()

    companion object {
        const val MAX_RADIUS = 15f
        private val MARS_REGOLITH = Foundation.id("mars_fine_regolith")
        private val AIR_EXPOSED_TERRAIN = setOf("moon_turf", "venus_soft_rock", "venus_hard_rock").mapTo(mutableSetOf(), Foundation::id)
    }
}
