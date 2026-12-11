package host.bisquit.foundation.gadget

import host.bisquit.foundation.Foundation
import net.minecraft.core.Direction
import net.minecraft.core.Position
import net.minecraft.core.dispenser.DispenseBehavior
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceKey
import net.minecraft.server.level.ServerLevel
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.ItemUseAnimation
import net.minecraft.world.item.ProjectileItem
import net.minecraft.world.item.TooltipFlag
import net.minecraft.world.item.component.TooltipDisplay
import net.minecraft.world.item.enchantment.EnchantmentHelper
import net.minecraft.world.item.enchantment.Enchantments
import net.minecraft.world.level.ClipContext
import net.minecraft.world.level.Level
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.HitResult
import net.neoforged.neoforge.common.Tags
import java.util.function.Consumer
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

internal fun gadgetItem(id: String): Item = BuiltInRegistries.ITEM.getValue(Foundation.id(id))

class FlagItem(properties: Properties) : Item(properties) {
    override fun use(level: Level, player: Player, hand: InteractionHand): InteractionResult {
        val stack = player.getItemInHand(hand)
        val hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.ANY)
        if (hit.type != HitResult.Type.BLOCK) return InteractionResult.PASS
        if (level.isClientSide) return InteractionResult.SUCCESS
        val pos = hit.blockPos
        if (level.getEntitiesOfClass(Flag::class.java, AABB(pos.x.toDouble(), pos.y.toDouble(), pos.z.toDouble(),
                pos.x + 1.0, pos.y + 3.0, pos.z + 1.0)).isNotEmpty()) {
            player.sendSystemMessage(Component.translatable("message.foundation.flag_already_placed"))
            return InteractionResult.FAIL
        }
        val flag = Flag(GadgetFeature.flag.get(), level)
        flag.setPos(pos.x + 0.5, pos.y + 1.0, pos.z + 0.5)
        flag.facingAngle = (player.yRot - 90).toInt()
        flag.ownerName = player.gameProfile.name
        flag.design = FlagDesigns.designFor(player)
        if (!level.addFreshEntity(flag)) return InteractionResult.FAIL
        val metal = level.metalSounds()
        metal.breakSound.ifPresent { level.playSound(null, pos, it.value(), SoundSource.BLOCKS, metal.volume, metal.pitch + 2f) }
        stack.consume(1, player)
        return InteractionResult.SUCCESS
    }
}

class MeteorChunkItem(properties: Properties, private val hot: Boolean) : Item(properties.dispensed(DISPENSE)), ProjectileItem {
    override fun use(level: Level, player: Player, hand: InteractionHand): InteractionResult {
        val stack = player.getItemInHand(hand)
        if (!level.isClientSide) {
            val meteor = MeteorChunk(GadgetFeature.meteorChunk.get(), level)
            meteor.owner = player
            meteor.thrown = true
            meteor.hot = hot
            if (hot) meteor.igniteForSeconds(20f)
            val yaw = Math.toRadians(player.yRot.toDouble())
            meteor.setPos(player.x - cos(yaw) * 0.16, player.eyeY - 0.10000000149011612, player.z - sin(yaw) * 0.16)
            val direction = player.lookAngle
            meteor.shoot(direction.x, direction.y, direction.z, 1.5f, 1f)
            meteor.pickup = if (player.abilities.instabuild) 2 else 1
            level.addFreshEntity(meteor)
            level.playSound(null, player.x, player.y, player.z, SoundEvents.ARROW_SHOOT, SoundSource.NEUTRAL,
                1f, 0.0001f / (player.random.nextFloat() * 0.1f))
            stack.consume(1, player)
        }
        return InteractionResult.SUCCESS
    }

    override fun asProjectile(level: Level, position: Position, stack: ItemStack, direction: Direction) =
        MeteorChunk(GadgetFeature.meteorChunk.get(), level).also {
            it.setPos(position.x(), position.y(), position.z())
            it.hot = hot
            if (hot) it.igniteForSeconds(20f)
            it.pickup = 1
        }

    /** A hot chunk cools [COOLING_TICKS] after it first ticks in an inventory, without touching the stack in between. */
    override fun inventoryTick(stack: ItemStack, level: ServerLevel, entity: Entity, slot: EquipmentSlot?) {
        if (!hot) return
        val coolsAt = coolsAt(stack)
        if (coolsAt == null) {
            stack.set(GadgetFeature.coolsAt, level.gameTime + COOLING_TICKS)
            return
        }
        if (level.gameTime < coolsAt) return
        val cooled = stack.transmuteCopy(gadgetItem("meteor_chunk"))
        cooled.remove(GadgetFeature.coolsAt)
        if (entity is Player) {
            val inventory = entity.inventory
            (0 until inventory.containerSize).firstOrNull { inventory.getItem(it) === stack }?.let { inventory.setItem(it, cooled) }
        } else if (entity is LivingEntity && slot != null) entity.setItemSlot(slot, cooled)
    }

    override fun appendHoverText(stack: ItemStack, context: TooltipContext, display: TooltipDisplay, tooltip: Consumer<Component>,
        flag: TooltipFlag) {
        if (!hot) return
        val now = context.level()?.gameTime
        val remaining = coolsAt(stack)?.takeIf { now != null }?.let { (it - (now ?: 0)).coerceAtLeast(0) } ?: COOLING_TICKS
        val time = (remaining / 20f).roundToInt() / 2f
        tooltip.accept(Component.translatable("tooltip.foundation.meteor_hot").append(" $time")
            .append(Component.translatable("tooltip.foundation.seconds")))
    }

    companion object {
        /** The legacy 900-point burn timer lost half a point per inventory tick. */
        const val COOLING_TICKS = 1800L

        private val DISPENSE: ResourceKey<List<DispenseBehavior>> = ResourceKey.create(Registries.DISPENSE_BEHAVIOR, Foundation.id("meteor_chunk"))

        /** The game time at which a hot chunk in an inventory turns cold. */
        fun coolsAt(stack: ItemStack): Long? = stack.get(GadgetFeature.coolsAt)
    }
}

class GrappleItem(properties: Properties) : Item(properties) {
    override fun getUseDuration(stack: ItemStack, entity: LivingEntity) = 72000
    override fun getUseAnimation(stack: ItemStack) = ItemUseAnimation.BOW
    override fun use(level: Level, player: Player, hand: InteractionHand): InteractionResult {
        player.startUsingItem(hand)
        return InteractionResult.CONSUME
    }

    override fun releaseUsing(stack: ItemStack, level: Level, entity: LivingEntity, remaining: Int): Boolean {
        val player = entity as? Player ?: return false
        if (level.isClientSide) return false
        val infinity = EnchantmentHelper.getItemEnchantmentLevel(
            level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.INFINITY), stack) > 0
        val string = if (player.abilities.instabuild || infinity) ItemStack.EMPTY
            else player.inventory.nonEquipmentItems.firstOrNull { it.`is`(Tags.Items.STRINGS) } ?: ItemStack.EMPTY
        if (string.isEmpty && !player.abilities.instabuild && !infinity) {
            player.sendSystemMessage(Component.translatable("message.foundation.grapple_string"))
            return false
        }
        val grapple = Grapple(GadgetFeature.grapple.get(), level)
        grapple.owner = player
        grapple.string = string.copyWithCount(1)
        val direction = player.lookAngle
        grapple.setPos(player.eyePosition.add(direction))
        grapple.shoot(direction.x, direction.y, direction.z, 3f, 1f)
        grapple.pickup = if (player.abilities.instabuild) 2 else 1
        level.addFreshEntity(grapple)
        level.playSound(null, player.x, player.y, player.z, SoundEvents.ARROW_SHOOT, SoundSource.NEUTRAL,
            1f, 1f / (player.random.nextFloat() * 0.4f + 1.2f) + 0.5f)
        stack.hurtAndBreak(1, player, player.usedItemHand)
        if (!player.abilities.instabuild) string.shrink(1)
        return true
    }
}
