package host.bisquit.foundation.gadget

import host.bisquit.foundation.Foundation
import net.minecraft.network.syncher.EntityDataSerializers
import net.minecraft.network.syncher.SynchedEntityData
import net.minecraft.sounds.SoundEvents
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.ai.attributes.AttributeModifier
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.Level
import net.minecraft.world.level.storage.ValueInput
import net.minecraft.world.level.storage.ValueOutput
import net.minecraft.world.phys.BlockHitResult
import net.neoforged.neoforge.common.NeoForgeMod

class Grapple(type: EntityType<out Grapple>, level: Level) : EmbeddedProjectile(type, level) {
    val shooter: Player? get() = getOwner() as? Player ?: level().getEntity(entityData.get(SHOOTER)) as? Player
    val attached: Boolean get() = entityData.get(ATTACHED)
    var string: ItemStack
        get() = entityData.get(STRING)
        set(value) { entityData.set(STRING, value.copy()) }
    var roll = 0f
        private set
    var previousRoll = 0f
        private set
    private var pulling = false
    private var pulledPlayer: Player? = null
    private var flightPermission: AttributeModifier? = null
    override val pickupItem get() = string

    override fun defineSynchedData(builder: SynchedEntityData.Builder) {
        super.defineSynchedData(builder)
        builder.define(SHOOTER, 0)
        builder.define(ATTACHED, false)
        builder.define(STRING, ItemStack(Items.STRING))
    }

    override fun tick() {
        previousRoll = roll
        val player = shooter
        if (!level().isClientSide) {
            if (player != null) entityData.set(SHOOTER, player.id)
            if (player != null && (!player.isAlive || player.level() != level())) {
                discard()
                return
            }
            if (attached && player != null && pulling && player.deltaMovement.lengthSqr() < 0.01) {
                if (distanceToSqr(player) < 10) playerTouch(player)
                entityData.set(ATTACHED, false)
                discard()
                return
            }
            pulling = attached
        }
        super.tick()
        if (level().isClientSide && attached && player != null) {
            player.deltaMovement = position().subtract(player.position()).scale(1.0 / 12.0)
        }
    }

    override fun embeddedTick() {
        if (level().isClientSide) return
        entityData.set(ATTACHED, true)
        shooter?.let { player ->
            pulledPlayer = player
            val permission = flightPermission ?: AttributeModifier(Foundation.id("grapple/$uuid"), 1.0,
                AttributeModifier.Operation.ADD_VALUE).also { flightPermission = it }
            player.getAttribute(NeoForgeMod.CREATIVE_FLIGHT)?.let { attribute ->
                if (attribute.getModifier(permission.id()) == null) attribute.addTransientModifier(permission)
            }
            player.deltaMovement = position().subtract(player.position()).scale(1.0 / 16.0)
            player.fallDistance = 0.0
            player.syncVelocity = true
        }
    }

    override fun unstick() {
        entityData.set(ATTACHED, false)
        pulling = false
        releasePlayer()
    }

    override fun remove(reason: RemovalReason) {
        releasePlayer()
        super.remove(reason)
    }

    /** The flight attribute exempts an attached player from vanilla's floating kick. */
    private fun releasePlayer() {
        val player = pulledPlayer ?: return
        flightPermission?.let { player.getAttribute(NeoForgeMod.CREATIVE_FLIGHT)?.removeModifier(it) }
        if (!player.mayFly() && player.abilities.flying) {
            player.abilities.flying = false
            player.onUpdateAbilities()
        }
        pulledPlayer = null
        flightPermission = null
    }

    override fun flightTick() {
        roll += 5f
        if (!level().isClientSide) {
            entityData.set(ATTACHED, false)
            if (shooter?.let { distanceToSqr(it) >= 40 * 40 } == true) {
                discard()
                return
            }
        }
        traceFlight()
        if (stuck || isRemoved) return
        setPos(position().add(deltaMovement))
        updateRotation()
        bubbles()
        if (isInWaterOrRain) clearFire()
        applyEffectsFromBlocks()
    }

    override fun onHitBlock(hit: BlockHitResult) {
        super.onHitBlock(hit)
        playSound(SoundEvents.ARROW_HIT, 1f, 1.2f / (random.nextFloat() * 0.2f + 0.9f))
        shake = 7
    }

    override fun addAdditionalSaveData(output: ValueOutput) {
        super.addAdditionalSaveData(output)
        output.store("String", ItemStack.OPTIONAL_CODEC, string)
    }

    override fun readAdditionalSaveData(input: ValueInput) {
        super.readAdditionalSaveData(input)
        string = input.read("String", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY)
    }

    companion object {
        private val SHOOTER = SynchedEntityData.defineId(Grapple::class.java, EntityDataSerializers.INT)
        private val ATTACHED = SynchedEntityData.defineId(Grapple::class.java, EntityDataSerializers.BOOLEAN)
        private val STRING = SynchedEntityData.defineId(Grapple::class.java, EntityDataSerializers.ITEM_STACK)
    }
}
