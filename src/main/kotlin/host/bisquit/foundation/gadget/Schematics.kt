package host.bisquit.foundation.gadget

import host.bisquit.foundation.Foundation
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.Registries
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket
import net.minecraft.network.syncher.EntityDataSerializers
import net.minecraft.network.syncher.SynchedEntityData
import net.minecraft.server.level.ServerEntity
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvents
import net.minecraft.tags.TagKey
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.decoration.HangingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.GameRules
import net.minecraft.world.level.Level
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent

internal object Schematics {
    val HANGABLE = TagKey.create(Registries.ITEM, Foundation.id("hangable_schematics"))
    val items = mapOf(
        "buggy_schematic" to "schematic_buggy",
        "tier_2_rocket_schematic" to "schematic_rocket_t2",
        "tier_3_rocket_schematic" to "schematic_rocket_t3",
        "cargo_rocket_schematic" to "schematic_rocket_cargo",
        "astro_miner_schematic" to "schematic_astro_miner",
    )

    fun onUse(event: PlayerInteractEvent.RightClickBlock) {
        val stack = event.itemStack
        if (!stack.`is`(HANGABLE)) return
        val face = event.hitVec.direction
        val pos = event.pos.relative(face)
        if (!face.axis.isHorizontal || !event.entity.mayUseItemAt(pos, face, stack)) return
        val schematic = HangingSchematic(GadgetFeature.hangingSchematic.get(), event.level)
        schematic.place(pos, face, stack)
        if (schematic.survives()) {
            if (!event.level.isClientSide) {
                schematic.playPlacementSound()
                event.level.addFreshEntity(schematic)
                stack.shrink(1)
            }
        }
        event.isCanceled = true
        event.cancellationResult = InteractionResult.sidedSuccess(event.level.isClientSide)
    }
}

class HangingSchematic(type: EntityType<out HangingSchematic>, level: Level) : HangingEntity(type, level) {
    private var surfaceTicks = 0
    val item: ItemStack get() = entityData.get(ITEM)

    init { pos = BlockPos.ZERO }

    fun place(position: BlockPos, face: Direction, stack: ItemStack) {
        pos = position
        entityData.set(ITEM, stack.copyWithCount(1))
        setDirection(face)
    }

    override fun defineSynchedData(builder: SynchedEntityData.Builder) {
        builder.define(ITEM, ItemStack.EMPTY)
    }

    override fun calculateBoundingBox(position: BlockPos, face: Direction): AABB {
        val center = Vec3.atCenterOf(position).relative(face, -0.46875)
            .relative(face.counterClockWise, 0.5).add(0.0, 0.5, 0.0)
        return AABB.ofSize(center, if (face.axis == Direction.Axis.X) 0.0625 else 2.0,
            2.0, if (face.axis == Direction.Axis.Z) 0.0625 else 2.0)
    }

    override fun tick() {
        if (!level().isClientSide && surfaceTicks++ == 10) {
            surfaceTicks = 0
            if (!isRemoved && !survives()) {
                discard()
                dropItem(null)
            }
        }
    }

    override fun dropItem(breaker: Entity?) {
        if (!level().gameRules.getBoolean(GameRules.RULE_DOENTITYDROPS)) return
        if (breaker is Player && breaker.abilities.instabuild) return
        spawnAtLocation(item.copy(), 0f)
    }

    override fun playPlacementSound() = playSound(SoundEvents.PAINTING_PLACE, 1f, 1f)
    override fun getPickResult() = item.copy()
    override fun broadcastToPlayer(player: ServerPlayer) =
        super.broadcastToPlayer(player) && player.position().subtract(position()).horizontalDistanceSqr() <= 150.0 * 150
    override fun trackingPosition(): Vec3 = Vec3.atLowerCornerOf(pos)
    override fun getAddEntityPacket(entity: ServerEntity) = ClientboundAddEntityPacket(this, direction.get3DDataValue(), pos)
    override fun recreateFromPacket(packet: ClientboundAddEntityPacket) {
        super.recreateFromPacket(packet)
        setDirection(Direction.from3DDataValue(packet.data))
    }

    override fun addAdditionalSaveData(tag: CompoundTag) {
        super.addAdditionalSaveData(tag)
        tag.putByte("Facing", direction.get2DDataValue().toByte())
        tag.put("Item", item.saveOptional(registryAccess()))
    }

    override fun readAdditionalSaveData(tag: CompoundTag) {
        super.readAdditionalSaveData(tag)
        entityData.set(ITEM, ItemStack.parseOptional(registryAccess(), tag.getCompound("Item")))
        setDirection(Direction.from2DDataValue(tag.getByte("Facing").toInt()))
    }

    companion object {
        private val ITEM = SynchedEntityData.defineId(HangingSchematic::class.java, EntityDataSerializers.ITEM_STACK)
    }
}
