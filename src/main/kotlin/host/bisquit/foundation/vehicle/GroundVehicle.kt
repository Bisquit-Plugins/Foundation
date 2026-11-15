package host.bisquit.foundation.vehicle

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.fluid.SpaceFluids
import host.bisquit.foundation.world.physics.gravityScale
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.syncher.EntityDataAccessor
import net.minecraft.network.syncher.EntityDataSerializers
import net.minecraft.network.syncher.SynchedEntityData
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.util.Mth
import net.minecraft.world.ContainerHelper
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.SimpleContainer
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.damagesource.DamageTypes
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.MoverType
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.component.CustomData
import net.minecraft.world.level.Level
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction
import net.neoforged.neoforge.fluids.capability.templates.FluidTank
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin

enum class VehicleKind(val tankCapacity: Int, val maxSpeed: Float, val acceleration: Float, val wheelDegreesPerBlock: Float) {
    BUGGY(1000, 0.5f, 0.2f, 150f),
    MARS_ROVER(3000, 0.8f, 0.4f, 71.6f);

    fun itemId(variant: Int) = when (this) {
        BUGGY -> if (variant == 0) "buggy" else "buggy_${variant * 18}_cargo"
        MARS_ROVER -> "mars_rover"
    }
}

data class VehicleInput(val forward: Boolean = false, val back: Boolean = false, val left: Boolean = false, val right: Boolean = false, val brake: Boolean = false)

abstract class GroundVehicle(type: EntityType<out GroundVehicle>, level: Level, val kind: VehicleKind) : Entity(type, level) {
    var cargo = SimpleContainer(0)
        private set
    var variant: Int
        get() = entityData.get(VARIANT)
        set(value) {
            entityData.set(VARIANT, if (kind == VehicleKind.BUGGY) value.coerceIn(0, 3) else 0)
        }
    val fuelTank = object : FluidTank(kind.tankCapacity, { isFuel(it) }) {
        override fun fill(resource: FluidStack, action: FluidAction): Int =
            if (isFuel(resource)) super.fill(FluidStack(SpaceFluids.FUEL.source.get(), resource.amount), action) else 0

        override fun onContentsChanged() {
            if (!level().isClientSide) entityData.set(FUEL, fluidAmount)
        }
    }
    val fuelAmount get() = if (level().isClientSide) entityData.get(FUEL) else fuelTank.fluidAmount
    var speed = 0.0
        private set
    private var wheelRotation = 0f
    private var wheelRotationO = 0f
    val steering get() = entityData.get(STEERING)
    private var input = VehicleInput()
    private var timeClimbing = 0
    private var shouldClimb = false
    private var roverStepHeight = 0f
    private var lerpSteps = 0
    private var lerpPosition = Vec3.ZERO
    private var lerpYaw = 0f
    private var lerpPitch = 0f

    init {
        blocksBuilding = true
        noCulling = true
    }

    override fun defineSynchedData(builder: SynchedEntityData.Builder) {
        builder.define(VARIANT, 0)
        builder.define(FUEL, 0)
        builder.define(STEERING, 0f)
        builder.define(DAMAGE, 0)
        builder.define(HIT_TIME, 0)
        builder.define(ROCK_DIRECTION, 1)
    }

    override fun onSyncedDataUpdated(key: EntityDataAccessor<*>) {
        super.onSyncedDataUpdated(key)
        if (key == VARIANT) cargo = SimpleContainer(entityData.get(VARIANT) * 18)
    }

    fun setInput(value: VehicleInput) { input = value }

    fun wheelRotation(partialTick: Float) = Mth.rotLerp(partialTick, wheelRotationO, wheelRotation)

    override fun tick() {
        super.tick()
        if (level().isClientSide) {
            val before = position()
            if (lerpSteps > 0) {
                setPos(position().add(lerpPosition.subtract(position()).scale(1.0 / lerpSteps)))
                yRot += Mth.wrapDegrees(lerpYaw - yRot) / lerpSteps
                xRot += (lerpPitch - xRot) / lerpSteps
                lerpSteps--
            }
            val travelled = position().subtract(before)
            val facing = Vec3(-sin(Math.toRadians(yRot.toDouble())), 0.0, cos(Math.toRadians(yRot.toDouble())))
            wheelRotationO = wheelRotation
            wheelRotation = (wheelRotation + (travelled.horizontalDistance() * kind.wheelDegreesPerBlock * if (travelled.dot(facing) < 0) 1 else -1).toFloat()) % 360f
            return
        }

        if (entityData.get(HIT_TIME) > 0) entityData.set(HIT_TIME, entityData.get(HIT_TIME) - 1)
        if (entityData.get(DAMAGE) > 0) entityData.set(DAMAGE, entityData.get(DAMAGE) - 1)
        entityData.set(STEERING, (steering * 0.9f).coerceIn(-30f, 30f))
        if (firstPassenger !is Player) input = VehicleInput()
        if (input.forward) pressKey(0)
        if (input.back) pressKey(1)
        if (input.left) pressKey(2)
        if (input.right) pressKey(3)

        var vertical = deltaMovement.y
        if (!onGround()) vertical -= 0.08 * gravityScale(level()) * 0.5
        if (isInWater && speed > 0.2) level().playSound(null, x, y, z, SoundEvents.GENERIC_BURN, SoundSource.NEUTRAL,
            0.5f, 2.6f + (random.nextFloat() - random.nextFloat()) * 0.8f)
        speed *= if (input.brake) 0.8 else 0.98
        if (input.brake && abs(speed) < 0.01) speed = 0.0
        speed = speed.coerceAtMost(kind.maxSpeed.toDouble())
        if (horizontalCollision && shouldClimb) {
            speed *= 0.9
            vertical = (0.15 * (-(timeClimbing - 1).toDouble().pow(2) / 250f) + 0.15f).coerceAtLeast(-0.15)
            shouldClimb = false
        }
        timeClimbing = if ((deltaMovement.x == 0.0 || deltaMovement.z == 0.0) && !onGround()) timeClimbing + 1 else 0
        val yaw = Math.toRadians(yRot.toDouble() - 90f)
        deltaMovement = if (fuelAmount > 0) Vec3(-speed * cos(yaw), vertical, -speed * sin(yaw)) else Vec3(0.0, vertical, 0.0)
        val driving = deltaMovement
        move(MoverType.SELF, driving)
        if (abs(driving.x * driving.z) > 0.000001) {
            val distanceSquared = driving.x * driving.x + driving.z * driving.z
            if (distanceSquared != 0.0 && tickCount % (floor(2 / distanceSquared).toLong() + 1) == 0L) {
                fuelTank.drain(1, FluidAction.EXECUTE)
            }
        }
    }

    private fun pressKey(key: Int) {
        when (key) {
            0, 1 -> {
                speed += kind.acceleration / 20.0 * if (key == 0) 1 else -1
                if (kind == VehicleKind.BUGGY) shouldClimb = true else roverStepHeight = 2f
            }
            2 -> {
                yRot -= 0.5f * 3f
                entityData.set(STEERING, (steering + 0.5f).coerceIn(-30f, 30f))
            }
            3 -> {
                yRot += 0.5f * 3f
                entityData.set(STEERING, (steering - 0.5f).coerceIn(-30f, 30f))
            }
        }
    }

    override fun maxUpStep() = roverStepHeight
    override fun getMovementEmission() = MovementEmission.NONE
    override fun isPushable() = false
    override fun isPickable() = isAlive
    override fun canBeCollidedWith() = isAlive
    override fun canAddPassenger(passenger: Entity) = passengers.isEmpty()
    override fun getControllingPassenger() = firstPassenger as? LivingEntity

    /** Movement belongs to the server; vanilla must not send rider-owned vehicle positions. */
    override fun isControlledByLocalInstance() = false

    override fun positionRider(passenger: Entity, move: MoveFunction) {
        if (!hasPassenger(passenger)) return
        if (kind == VehicleKind.MARS_ROVER) {
            val yaw = Math.toRadians(yRot.toDouble())
            move.accept(passenger, x - sin(yaw) * 1.55, y + 1.4, z + cos(yaw) * 1.55)
            return
        }
        val yaw = Math.toRadians(yRot.toDouble()) + 114.8
        move.accept(passenger, x + cos(yaw) * -0.5, y + 0.4, z + sin(yaw) * -0.5)
    }

    override fun interact(player: Player, hand: InteractionHand): InteractionResult {
        if (!level().isClientSide) {
            if (hasPassenger(player)) player.stopRiding() else player.startRiding(this)
        }
        return InteractionResult.sidedSuccess(level().isClientSide)
    }

    override fun lerpTo(x: Double, y: Double, z: Double, yaw: Float, pitch: Float, steps: Int) {
        lerpPosition = Vec3(x, y, z)
        lerpYaw = yaw
        lerpPitch = pitch
        lerpSteps = steps + 5
    }

    override fun lerpTargetX() = if (lerpSteps > 0) lerpPosition.x else x
    override fun lerpTargetY() = if (lerpSteps > 0) lerpPosition.y else y
    override fun lerpTargetZ() = if (lerpSteps > 0) lerpPosition.z else z
    override fun lerpTargetYRot() = if (lerpSteps > 0) lerpYaw else yRot
    override fun lerpTargetXRot() = if (lerpSteps > 0) lerpPitch else xRot

    override fun hurt(source: DamageSource, amount: Float): Boolean {
        if (isRemoved || source.`is`(DamageTypes.CACTUS)) return true
        val attacker = source.entity
        if (isInvulnerableTo(source) || attacker is LivingEntity && attacker !is Player) return false
        if (level().isClientSide) return true
        entityData.set(ROCK_DIRECTION, -entityData.get(ROCK_DIRECTION))
        entityData.set(HIT_TIME, 10)
        entityData.set(DAMAGE, (entityData.get(DAMAGE) + amount * 10).toInt())
        val creative = attacker is Player && attacker.abilities.instabuild
        if (creative || entityData.get(DAMAGE) > 2) {
            ejectPassengers()
            if (!creative) {
                spawnAtLocation(vehicleItem())
                for (slot in 0 until cargo.containerSize) {
                    val stack = cargo.getItem(slot)
                    if (!stack.isEmpty) spawnAtLocation(stack.copy())
                }
            }
            cargo.clearContent()
            discard()
        }
        return true
    }

    fun vehicleItem() = ItemStack(BuiltInRegistries.ITEM.get(Foundation.id(VehicleKind.BUGGY.itemId(variant)))).also { stack ->
        CustomData.update(DataComponents.CUSTOM_DATA, stack) { it.putInt("BuggyFuel", fuelAmount) }
    }

    override fun getPickResult() = ItemStack(BuiltInRegistries.ITEM.get(Foundation.id(VehicleKind.BUGGY.itemId(variant))))

    override fun addAdditionalSaveData(tag: CompoundTag) {
        tag.putInt("buggyType", variant)
        tag.put("fuelTank", fuelTank.writeToNBT(registryAccess(), CompoundTag()))
        ContainerHelper.saveAllItems(tag, cargo.items, registryAccess())
    }

    override fun readAdditionalSaveData(tag: CompoundTag) {
        variant = tag.getInt("buggyType")
        cargo.clearContent()
        ContainerHelper.loadAllItems(tag, cargo.items, registryAccess())
        fuelTank.readFromNBT(registryAccess(), tag.getCompound("fuelTank"))
        entityData.set(FUEL, fuelTank.fluidAmount)
    }

    companion object {
        private val VARIANT = SynchedEntityData.defineId(GroundVehicle::class.java, EntityDataSerializers.INT)
        private val FUEL = SynchedEntityData.defineId(GroundVehicle::class.java, EntityDataSerializers.INT)
        private val STEERING = SynchedEntityData.defineId(GroundVehicle::class.java, EntityDataSerializers.FLOAT)
        private val DAMAGE = SynchedEntityData.defineId(GroundVehicle::class.java, EntityDataSerializers.INT)
        private val HIT_TIME = SynchedEntityData.defineId(GroundVehicle::class.java, EntityDataSerializers.INT)
        private val ROCK_DIRECTION = SynchedEntityData.defineId(GroundVehicle::class.java, EntityDataSerializers.INT)
        fun isFuel(stack: FluidStack) = !stack.isEmpty &&
            (SpaceFluids.FUEL.source.get().isSame(stack.fluid) || SpaceFluids.FUEL_GC.source.get().isSame(stack.fluid))
    }
}

class Buggy(type: EntityType<out Buggy>, level: Level) : GroundVehicle(type, level, VehicleKind.BUGGY)
class MarsRover(type: EntityType<out MarsRover>, level: Level) : GroundVehicle(type, level, VehicleKind.MARS_ROVER)
