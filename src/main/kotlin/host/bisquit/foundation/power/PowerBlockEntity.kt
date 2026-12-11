package host.bisquit.foundation.power

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.energy.EnergyBuffer
import host.bisquit.foundation.energy.gj
import host.bisquit.foundation.machine.Face
import host.bisquit.foundation.machine.MachineBlockEntity
import host.bisquit.foundation.machine.MachineSlot
import host.bisquit.foundation.machine.holdsEnergy
import host.bisquit.foundation.space.CelestialBodies
import host.bisquit.foundation.space.CelestialBody
import host.bisquit.foundation.space.celestialBodies
import host.bisquit.foundation.space.celestialBody
import host.bisquit.foundation.space.parentOf
import host.bisquit.foundation.weather.GeneratorKind
import host.bisquit.foundation.weather.stormFactor
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.HolderGetter
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.component.CustomData
import net.minecraft.core.particles.DustParticleOptions
import net.minecraft.world.level.Level
import net.minecraft.world.attribute.EnvironmentAttributes
import net.minecraft.world.level.block.state.BlockState
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

class PowerBlockEntity(val kind: PowerKind, pos: BlockPos, state: BlockState) : MachineBlockEntity(PowerMachines.types.getValue(kind).get(), pos, state) {
    override val energy = if (kind.collector) null else EnergyBuffer(gj(kind.capacity), gj(kind.maxOutput), 0)
    override val energyOutput = when (kind) {
        PowerKind.PANEL_CONTROLLER -> Face.BACK
        PowerKind.GEOTHERMAL -> Face.LEFT
        else -> if (kind.collector) null else Face.FRONT
    }
    override val tier = if (kind == PowerKind.ADVANCED_SOLAR) 2 else 1
    override val redstoneControl = false
    override val inventory = if (kind.collector) null else if (kind.wind) slots(
        MachineSlot(::holdsEnergy, extract = true, limit = 1),
        MachineSlot({ fanType(it) >= 0 }, insert = null, limit = 1),
    ) else slots(MachineSlot(::holdsEnergy, extract = true, limit = 1))
    override val menuType = if (kind.collector) null else PowerMachines.menus.getValue(kind)

    override fun pressButton(id: Int): Boolean {
        if (kind != PowerKind.PANEL_CONTROLLER || id != SHOW_AREA_BUTTON) return false
        showArea = !showArea
        setChanged()
        syncIfChanged()
        return true
    }

    override fun toggleDisabled() {
        if (!kind.collector) super.toggleDisabled()
    }

    var generateWatts by saved(0)
    var solarStrength by saved(0)
    var connected by saved(0)
    var showArea by saved(false)
    var validSpout by saved(false)
    var daytime by saved(false)
    var raining by saved(false)
    var boost by saved(1f)
    var currentAngle by saved(0f)
    var targetAngle by saved(0f)
    var fan by saved(-1)
    var windBoost by saved(0f)
    var bladeAngle by saved(0f)
    val generating get() = gj(generateWatts)
    private var arrayModules = emptyList<BlockPos>()
    private var arrayRevision = -1
    private var arrayFacing: Direction? = null

    override fun tick() {
        if (kind.collector) return
        val level = level ?: return
        energy?.let { it.stored += generating }
        if (inventory != null) charge(0, gj(kind.maxOutput * if (tier > 1) 2.5f else 1f))
        val body = level.celestialBody
        val environment = body?.value()?.environment
        val fraction = sunFraction(level, worldPosition)
        val station = body?.value()?.kind == CelestialBody.Kind.STATION
        val venus = body?.key() == CelestialBodies.VENUS
        val retrograde = environment?.retrograde == true
        val modern = kind == PowerKind.MODERN_SOLAR || kind == PowerKind.SOLAR_WIND
        val sun = PowerFormula.sunAngle(fraction, if (modern || station) 0f else 12.5f, retrograde && !modern)
        daytime = station || fraction < 0.25f || fraction > 0.75f
        raining = (environment?.atmosphere?.precipitation ?: true) && (level.isRaining || level.isThundering)
        boost = environment?.solarEnergy ?: 1f
        if (venus && worldPosition.y > 90 && !modern) boost += (worldPosition.y - 90) / 1000f
        if (kind == PowerKind.ARRAY_CONTROLLER && station) boost *= 1.1f
        if (!level.dimensionType().hasSkyLight()) boost = 0f

        when (kind) {
            PowerKind.BASIC_SOLAR, PowerKind.ADVANCED_SOLAR, PowerKind.MODERN_SOLAR, PowerKind.SOLAR_WIND -> {
                if (!disabled && ticks % 20 == 0L) solarStrength = sampleSun(level)
                movePanel(PowerFormula.sunAngle(fraction, if (modern || station) 0f else 12.5f, retrograde && !modern, tracking = true), modern)
                if (kind == PowerKind.SOLAR_WIND) boost = if (body != null || level.dimensionType().hasSkyLight()) solarWindBoost(level) else 0f
                generateWatts = if (disabled) 0 else PowerFormula.solar(solarStrength, sun, currentAngle, boost, daytime, raining,
                    kind == PowerKind.MODERN_SOLAR, kind == PowerKind.SOLAR_WIND)
            }
            PowerKind.ARRAY_CONTROLLER -> {
                if (!disabled && ticks % 20 == 0L) scanArray(level)
                generateWatts = if (disabled) 0 else PowerFormula.array(solarStrength, boost, daytime, raining)
            }
            PowerKind.PANEL_CONTROLLER -> {
                if (ticks % 20 == 0L) scanPanels(level)
                generateWatts = if (disabled) 0 else PowerFormula.controller(connected, solarStrength, boost, daytime, raining)
            }
            PowerKind.GEOTHERMAL -> {
                if (ticks % 20 == 0L) validSpout = PowerGeysers.active(level, worldPosition.below())
                generateWatts = PowerFormula.geothermal(ticks, validSpout, disabled)
                if (blockState.getValue(PowerBlock.ACTIVE) != (generateWatts > 0))
                    level.setBlockAndUpdate(worldPosition, blockState.setValue(PowerBlock.ACTIVE, generateWatts > 0))
            }
            PowerKind.WIND, PowerKind.ADVANCED_WIND -> {
                fan = inventory?.let { fanType(it[1]) } ?: -1
                val surface = level.dimension() == Level.OVERWORLD || body == null && level.dimensionType().hasSkyLight()
                val wind = if (station) 0f else environment?.atmosphere?.wind ?: if (surface) 1f else 0f
                val clear = level.canSeeSky(worldPosition.above())
                windBoost = if (clear) PowerFormula.windBoost(wind, worldPosition.y, surface, level.isThundering) else 0f
                val storm = stormFactor(level, worldPosition, if (kind == PowerKind.WIND) GeneratorKind.WIND else GeneratorKind.ADVANCED_WIND)
                generateWatts = if (disabled) 0 else (storm * PowerFormula.wind(wind, worldPosition.y, clear, fan, kind == PowerKind.ADVANCED_WIND,
                    surface, level.isThundering)).toInt()
                bladeAngle = (bladeAngle + minOf(worldPosition.y / 500f * windBoost * 10, 15f)) % 360
                if (generateWatts > 0 && ticks % 20 == 0L) wearFan()
            }
            PowerKind.ARRAY_MODULE, PowerKind.SINGLE_SOLAR, PowerKind.MODERN_SINGLE_SOLAR -> Unit
        }
        if (kind.animated && ticks % 20 == 0L) syncIfChanged()
    }

    private fun movePanel(sun: Float, modern: Boolean) {
        targetAngle = if (modern) when {
            sun > 30 && sun < 150 && !raining -> targetAngle - (targetAngle - sun) / 20
            !daytime || raining -> 177.5f
            sun < 50 -> 50f
            sun > 150 -> 150f
            else -> targetAngle
        } else when {
            !daytime || raining -> 257.5f
            kind == PowerKind.BASIC_SOLAR -> 77.5f
            sun > 27.5f && sun < 152.5f -> targetAngle - (targetAngle - sun + 12.5f) / 20
            sun <= 27.5f || sun > 270 -> 15f
            else -> 140f
        }
        currentAngle += (targetAngle - currentAngle) / 20
    }

    private fun sampleSun(level: Level): Int {
        if (!daytime || raining) return 0
        val radians = Math.toRadians(currentAngle - 77.5)
        var samples = 0
        for (x in -1..1) for (z in -1..1) {
            val clear = if (kind == PowerKind.BASIC_SOLAR) {
                val pos = worldPosition.offset(x, 2, z)
                level.hasChunkAt(pos) && level.canSeeSky(pos)
            }
            else (0 until 100).all { distance ->
                val pos = worldPosition.offset(x + (distance * -sin(radians)).toInt(), 3 + (distance * abs(cos(radians))).toInt(), z)
                !level.hasChunkAt(pos) || !level.getBlockState(pos).isSolidRender
            }
            if (clear) samples++
        }
        return samples
    }

    /** AsmodeusCore solar wind uses inverse-square orbital distance; Galacticraft providers default to 1. */
    private fun solarWindBoost(level: Level): Float {
        if (level.dimension() == Level.OVERWORLD) return 0.007f
        val holder = level.celestialBody ?: return 1f
        val body = holder.value()
        if (holder.key() in GALACTICRAFT_BODIES || body.kind == CelestialBody.Kind.STATION) return 1f
        val planet = if (body.kind == CelestialBody.Kind.MOON) level.registryAccess().celestialBodies.parentOf(body)?.value() ?: body else body
        return planet.orbit?.distance?.let(PowerFormula::solarWindBoost) ?: 1f
    }

    /** Counts the lit modules within 16 blocks among those connected to the controller, refound only when modules change. */
    private fun scanArray(level: Level) {
        if (!daytime || raining) {
            connected = 0
            solarStrength = 0
            return
        }
        if (arrayRevision != moduleRevision || arrayFacing != facing) {
            arrayRevision = moduleRevision
            arrayFacing = facing
            arrayModules = connectedModules(level)
        }
        connected = arrayModules.size
        solarStrength = arrayModules.count(level::canSeeSky)
    }

    /** The whole connected array is walked, since a module in range may only connect through modules outside it. */
    private fun connectedModules(level: Level): List<BlockPos> {
        val visited = mutableSetOf<BlockPos>()
        val queue = ArrayDeque<BlockPos>()
        val modules = mutableListOf<BlockPos>()
        Direction.Plane.HORIZONTAL.filter { it != facing }.forEach { queue.add(worldPosition.relative(it)) }
        while (queue.isNotEmpty()) {
            val pos = queue.removeFirst()
            if (!visited.add(pos) || !level.hasChunkAt(pos)) continue
            val module = level.getBlockState(pos).block as? PowerBlock ?: continue
            if (module.kind != PowerKind.ARRAY_MODULE) continue
            if (abs(pos.x - worldPosition.x) <= 16 && abs(pos.z - worldPosition.z) <= 16) modules += pos
            Direction.Plane.HORIZONTAL.forEach { queue.add(pos.relative(it)) }
        }
        return modules
    }

    /** Counts mini-panels in a strip 5 wide that starts beside the controller and runs 20 blocks out of its face, each line unbroken. */
    private fun scanPanels(level: Level) {
        var connected = 0
        var solarStrength = 0
        for (across in -2..2) {
            for (distance in 0..PANEL_REACH) {
                val pos = worldPosition.relative(facing, distance).relative(facing.clockWise, across)
                if (!level.hasChunkAt(pos)) continue
                val panel = (level.getBlockState(pos).block as? PowerBlock)?.kind
                if (panel != PowerKind.SINGLE_SOLAR && panel != PowerKind.MODERN_SINGLE_SOLAR) continue
                if (distance > 1) {
                    val previousPos = pos.relative(facing.opposite)
                    if (!level.hasChunkAt(previousPos)) break
                    val previous = (level.getBlockState(previousPos).block as? PowerBlock)?.kind
                    if (previous != PowerKind.SINGLE_SOLAR && previous != PowerKind.MODERN_SINGLE_SOLAR) break
                }
                if (!level.canSeeSky(pos.above())) continue
                connected++
                if (panel == PowerKind.MODERN_SINGLE_SOLAR) solarStrength++
            }
        }
        this.connected = connected
        this.solarStrength = solarStrength
    }

    /** On the client, traces the border of the area [scanPanels] reads with red dust, half a block apart, while [showArea] is on. */
    internal fun clientTick(level: Level) {
        if (!showArea || level.gameTime % 10 != 0L) return
        val forward = facing.unitVec3i
        val side = facing.clockWise.unitVec3i
        fun dust(along: Double, across: Double) = level.addParticle(AREA_DUST,
            worldPosition.x + 0.5 + forward.x * along + side.x * across, worldPosition.y + 0.3,
            worldPosition.z + 0.5 + forward.z * along + side.z * across, 0.0, 0.0, 0.0)
        for (step in 0..(PANEL_REACH + 1) * 2) {
            dust(step * 0.5 - 0.5, -2.5)
            dust(step * 0.5 - 0.5, 2.5)
        }
        for (step in 1..9) {
            dust(-0.5, step * 0.5 - 2.5)
            dust(PANEL_REACH + 0.5, step * 0.5 - 2.5)
        }
    }

    private fun wearFan() {
        val inventory = inventory ?: return
        val stack = inventory[1]
        val wear = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getIntOr("destroyedLvl", 0)
        inventory[1] = if (wear >= FAN_DURABILITY[fan]) stack.copyWithCount(stack.count - 1)
            else stack.copy().also { worn -> CustomData.update(DataComponents.CUSTOM_DATA, worn) { it.putInt("destroyedLvl", wear + 1) } }
    }

    override fun getUpdateTag(registries: HolderGetter.Provider) = super.getUpdateTag(registries).apply {
        if (kind.animated) {
            putFloat("currentAngle", currentAngle)
            putFloat("targetAngle", targetAngle)
            putFloat("bladeAngle", bladeAngle)
            putFloat("windBoost", windBoost)
            putInt("fan", fan)
            putBoolean("raining", raining)
        }
        if (kind == PowerKind.PANEL_CONTROLLER) putBoolean("showArea", showArea)
    }

    override fun onLoad() {
        super.onLoad()
        if (kind == PowerKind.ARRAY_MODULE && level?.isClientSide == false) moduleRevision++
        if (level?.isClientSide == false) {
            generateWatts = 0
            solarStrength = 0
            connected = 0
            validSpout = false
        }
    }
    override fun setRemoved() {
        if (kind == PowerKind.ARRAY_MODULE && level?.isClientSide == false) moduleRevision++
        super.setRemoved()
    }

    override fun getUpdatePacket() = updatePacketIfChanged()

    companion object {
        /** Bumped whenever an array module is loaded, placed, removed or unloaded on the server. */
        private var moduleRevision = 0
        const val SHOW_AREA_BUTTON = 1
        private const val PANEL_REACH = 20
        private val AREA_DUST = DustParticleOptions(0xFF2626, 1f)
        private val FANS = listOf("iron_fan", "steel_fan", "plastic_fan", "carbon_fan").map(Foundation::id)
        private val FAN_DURABILITY = listOf(600 * 3, 1800 * 3, 7200 * 3, 21600 * 3)
        private val GALACTICRAFT_BODIES = setOf(CelestialBodies.MOON, CelestialBodies.VENUS, CelestialBodies.ASTEROIDS)
        fun fanType(stack: ItemStack) = FANS.indexOf(BuiltInRegistries.ITEM.getKey(stack.item))

        /** How far through its day the sky above [pos] is, 0 at noon, as the body's timeline sets the sun. */
        fun sunFraction(level: Level, pos: BlockPos) = level.environmentAttributes().getValue(EnvironmentAttributes.SUN_ANGLE, pos) / 360f
    }
}
