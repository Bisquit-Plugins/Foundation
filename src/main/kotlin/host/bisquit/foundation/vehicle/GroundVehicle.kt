package host.bisquit.foundation.vehicle

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.rocket.FuelTank
import host.bisquit.foundation.world.physics.gravityScale
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.syncher.EntityDataSerializers
import net.minecraft.network.syncher.SynchedEntityData
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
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
import net.minecraft.world.entity.InterpolationHandler
import net.minecraft.world.entity.LinearInterpolationHandler
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.MoverType
import net.minecraft.world.entity.player.Input
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.component.CustomData
import net.minecraft.world.level.Level
import net.minecraft.world.level.storage.ValueInput
import net.minecraft.world.level.storage.ValueOutput
import net.minecraft.world.phys.Vec3
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin

enum class VehicleKind(val itemId: String, val tankCapacity: Int, val cargoSlots: Int, val maxSpeed: Float, val acceleration: Float,
    val wheelDegreesPerBlock: Float) {
    BUGGY("buggy", 1000, 54, 0.5f, 0.2f, 150f),
    MARS_ROVER("mars_rover", 3000, 0, 0.8f, 0.4f, 71.6f),
}

/**
 * A buggy or rover. The server drives it from its rider's movement keys, which vanilla already sends as the player's
 * [Input]: forward and back accelerate, the strafe keys turn and jump brakes. It has no controlling passenger, so the
 * rider's client never moves it.
 */
abstract class GroundVehicle(type: EntityType<out GroundVehicle>, level: Level, val kind: VehicleKind) : Entity(type, level) {
    val cargo = SimpleContainer(kind.cargoSlots)
    val fuelTank = FuelTank({ kind.tankCapacity }) { if (!level().isClientSide) entityData.set(FUEL, fuelAmount) }
    val fuelAmount: Int get() = if (level().isClientSide) entityData.get(FUEL) else fuelTank.fluidAmount
    var speed = 0.0
        private set
    private var wheelRotation = 0f
    private var wheelRotationO = 0f
    val steering get() = entityData.get(STEERING)
    private var timeClimbing = 0
    private var shouldClimb = false
    private var roverStepHeight = 0f

    /** What the rider holds; nothing without a player aboard. */
    private val riderInput: Input get() = (firstPassenger as? ServerPlayer)?.lastClientInput ?: Input.EMPTY

    init {
        blocksBuilding = true
    }

    override fun defineSynchedData(builder: SynchedEntityData.Builder) {
        builder.define(FUEL, 0)
        builder.define(STEERING, 0f)
        builder.define(DAMAGE, 0)
        builder.define(HIT_TIME, 0)
        builder.define(ROCK_DIRECTION, 1)
    }

    fun wheelRotation(partialTick: Float) = Mth.rotLerp(partialTick, wheelRotationO, wheelRotation)

    /** Clients glide to each position the server sends. */
    override fun createInterpolationHandler(): InterpolationHandler = LinearInterpolationHandler.create(this, 8)

    override fun tick() {
        super.tick()
        if (level().isClientSide) {
            val travelled = Vec3(x - xo, y - yo, z - zo)
            val facing = Vec3(-sin(Math.toRadians(yRot.toDouble())), 0.0, cos(Math.toRadians(yRot.toDouble())))
            wheelRotationO = wheelRotation
            wheelRotation = (wheelRotation + (travelled.horizontalDistance() * kind.wheelDegreesPerBlock * if (travelled.dot(facing) < 0) 1 else -1).toFloat()) % 360f
            return
        }

        if (entityData.get(HIT_TIME) > 0) entityData.set(HIT_TIME, entityData.get(HIT_TIME) - 1)
        if (entityData.get(DAMAGE) > 0) entityData.set(DAMAGE, entityData.get(DAMAGE) - 1)
        entityData.set(STEERING, (steering * 0.9f).coerceIn(-30f, 30f))
        val input = riderInput
        if (input.forward) pressKey(0)
        if (input.backward) pressKey(1)
        if (input.left) pressKey(2)
        if (input.right) pressKey(3)

        var vertical = deltaMovement.y
        if (!onGround()) vertical -= 0.08 * gravityScale(level()) * 0.5
        if (isInWater && speed > 0.2) level().playSound(null, x, y, z, SoundEvents.GENERIC_BURN, SoundSource.NEUTRAL,
            0.5f, 2.6f + (random.nextFloat() - random.nextFloat()) * 0.8f)
        speed *= if (input.jump) 0.8 else 0.98
        if (input.jump && abs(speed) < 0.01) speed = 0.0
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
        val distanceSquared = driving.x * driving.x + driving.z * driving.z
        if (distanceSquared > 0.000001 && tickCount % (floor(2 / distanceSquared).toLong() + 1) == 0L) fuelTank.fluidAmount -= 1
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
    override fun canBeCollidedWith(other: Entity?) = isAlive
    override fun canAddPassenger(passenger: Entity) = passengers.isEmpty()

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

    override fun interact(player: Player, hand: InteractionHand, location: Vec3): InteractionResult {
        if (!level().isClientSide) {
            if (hasPassenger(player)) player.stopRiding() else player.startRiding(this)
        }
        return InteractionResult.SUCCESS
    }

    override fun hurtServer(level: ServerLevel, source: DamageSource, amount: Float): Boolean {
        if (isRemoved || source.`is`(DamageTypes.CACTUS)) return true
        val attacker = source.entity
        if (isInvulnerableToBase(source) || attacker is LivingEntity && attacker !is Player) return false
        entityData.set(ROCK_DIRECTION, -entityData.get(ROCK_DIRECTION))
        entityData.set(HIT_TIME, 10)
        entityData.set(DAMAGE, (entityData.get(DAMAGE) + amount * 10).toInt())
        val creative = attacker is Player && attacker.abilities.instabuild
        if (creative || entityData.get(DAMAGE) > 2) {
            ejectPassengers()
            if (!creative) {
                spawnAtLocation(level, vehicleItem())
                for (slot in 0 until cargo.containerSize) {
                    val stack = cargo.getItem(slot)
                    if (!stack.isEmpty) spawnAtLocation(level, stack.copy())
                }
            }
            cargo.clearContent()
            discard()
        }
        return true
    }

    fun vehicleItem() = ItemStack(BuiltInRegistries.ITEM.getValue(Foundation.id(kind.itemId))).also { stack ->
        CustomData.update(DataComponents.CUSTOM_DATA, stack) { it.putInt("BuggyFuel", fuelAmount) }
    }

    override fun getPickResult() = ItemStack(BuiltInRegistries.ITEM.getValue(Foundation.id(kind.itemId)))

    override fun addAdditionalSaveData(output: ValueOutput) {
        fuelTank.serialize(output.child("fuelTank"))
        ContainerHelper.saveAllItems(output, cargo.items)
    }

    override fun readAdditionalSaveData(input: ValueInput) {
        cargo.clearContent()
        ContainerHelper.loadAllItems(input, cargo.items)
        fuelTank.deserialize(input.childOrEmpty("fuelTank"))
        entityData.set(FUEL, fuelTank.fluidAmount)
    }

    companion object {
        private val FUEL = SynchedEntityData.defineId(GroundVehicle::class.java, EntityDataSerializers.INT)
        private val STEERING = SynchedEntityData.defineId(GroundVehicle::class.java, EntityDataSerializers.FLOAT)
        private val DAMAGE = SynchedEntityData.defineId(GroundVehicle::class.java, EntityDataSerializers.INT)
        private val HIT_TIME = SynchedEntityData.defineId(GroundVehicle::class.java, EntityDataSerializers.INT)
        private val ROCK_DIRECTION = SynchedEntityData.defineId(GroundVehicle::class.java, EntityDataSerializers.INT)
    }
}

class Buggy(type: EntityType<out Buggy>, level: Level) : GroundVehicle(type, level, VehicleKind.BUGGY)
class MarsRover(type: EntityType<out MarsRover>, level: Level) : GroundVehicle(type, level, VehicleKind.MARS_ROVER)
