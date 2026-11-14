package host.bisquit.foundation.gadget

import com.mojang.serialization.Codec
import host.bisquit.foundation.Foundation
import net.minecraft.core.Direction
import net.minecraft.core.Position
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.network.chat.Component
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResultHolder
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.ProjectileItem
import net.minecraft.world.item.TooltipFlag
import net.minecraft.world.item.component.CustomData
import net.minecraft.world.item.UseAnim
import net.minecraft.world.item.enchantment.Enchantments
import net.minecraft.world.level.ClipContext
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.SoundType
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.HitResult
import net.neoforged.neoforge.common.Tags
import kotlin.jvm.optionals.getOrNull
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

internal fun gadgetItem(id: String): Item = BuiltInRegistries.ITEM.get(Foundation.id(id))

class FlagItem(properties: Properties) : Item(properties) {
    override fun getUseDuration(stack: ItemStack, entity: LivingEntity) = 72000
    override fun use(level: Level, player: Player, hand: InteractionHand): InteractionResultHolder<ItemStack> {
        player.startUsingItem(hand)
        return InteractionResultHolder.success(player.getItemInHand(hand))
    }

    override fun releaseUsing(stack: ItemStack, level: Level, entity: LivingEntity, remaining: Int) {
        val player = entity as? Player ?: return
        if (level.isClientSide || getUseDuration(stack, entity) - remaining < 20) return
        val hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.ANY)
        if (hit.type != HitResult.Type.BLOCK) return
        val pos = hit.blockPos
        if (level.getEntitiesOfClass(Flag::class.java, AABB(pos.x.toDouble(), pos.y.toDouble(), pos.z.toDouble(),
                pos.x + 1.0, pos.y + 3.0, pos.z + 1.0)).isNotEmpty()) {
            player.displayClientMessage(Component.translatable("message.foundation.flag_already_placed"), false)
            return
        }
        val flag = Flag(GadgetFeature.flag.get(), level)
        flag.setPos(pos.x + 0.5, pos.y + 1.0, pos.z + 0.5)
        flag.facingAngle = (player.yRot - 90).toInt()
        flag.ownerName = player.gameProfile.name
        flag.design = FlagDesigns.designFor(player)
        if (level.addFreshEntity(flag)) {
            level.playSound(null, pos, SoundType.METAL.breakSound, SoundSource.BLOCKS,
                SoundType.METAL.volume, SoundType.METAL.pitch + 2f)
            stack.consume(1, player)
        }
    }
}

class MeteorChunkItem(properties: Properties, private val hot: Boolean) : Item(properties), ProjectileItem {
    override fun use(level: Level, player: Player, hand: InteractionHand): InteractionResultHolder<ItemStack> {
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
        player.swing(hand)
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide)
    }

    override fun asProjectile(level: Level, position: Position, stack: ItemStack, direction: Direction) =
        MeteorChunk(GadgetFeature.meteorChunk.get(), level).also {
            it.setPos(position.x(), position.y(), position.z())
            it.hot = hot
            if (hot) it.igniteForSeconds(20f)
            it.pickup = 1
        }

    override fun createDispenseConfig(): ProjectileItem.DispenseConfig =
        ProjectileItem.DispenseConfig.builder().power(1f).build()

    /** A hot chunk cools [COOLING_TICKS] after it first ticks in an inventory, without touching the stack in between. */
    override fun inventoryTick(stack: ItemStack, level: Level, entity: Entity, slot: Int, selected: Boolean) {
        if (!hot || level.isClientSide) return
        val coolsAt = coolsAt(stack)
        if (coolsAt == null) {
            CustomData.update(DataComponents.CUSTOM_DATA, stack) { it.putLong(COOLS_AT, level.gameTime + COOLING_TICKS) }
            return
        }
        if (level.gameTime < coolsAt) return
        val cooled = stack.transmuteCopy(gadgetItem("meteor_chunk"))
        CustomData.update(DataComponents.CUSTOM_DATA, cooled) { it.remove(COOLS_AT) }
        if (entity is Player) entity.inventory.setItem(slot, cooled)
        else {
            for (equipment in EquipmentSlot.entries) {
                if (entity is LivingEntity && entity.getItemBySlot(equipment) === stack) entity.setItemSlot(equipment, cooled)
            }
        }
    }

    override fun appendHoverText(stack: ItemStack, context: TooltipContext, tooltip: MutableList<Component>, flag: TooltipFlag) {
        if (!hot) return
        val now = context.level()?.gameTime
        val remaining = coolsAt(stack)?.takeIf { now != null }?.let { (it - (now ?: 0)).coerceAtLeast(0) } ?: COOLING_TICKS
        val time = (remaining / 20f).roundToInt() / 2f
        tooltip += Component.translatable("tooltip.foundation.meteor_hot").append(" $time")
            .append(Component.translatable("tooltip.foundation.seconds"))
    }

    companion object {
        /** The legacy 900-point burn timer lost half a point per inventory tick. */
        const val COOLING_TICKS = 1800L
        private const val COOLS_AT = "MeteorCoolsAt"
        private val COOLS_AT_CODEC = Codec.LONG.fieldOf(COOLS_AT)

        /** The game time at which a hot chunk in an inventory turns cold, read without copying its custom data. */
        fun coolsAt(stack: ItemStack): Long? = stack.get(DataComponents.CUSTOM_DATA)?.read(COOLS_AT_CODEC)?.result()?.getOrNull()
    }
}

class GrappleItem(properties: Properties) : Item(properties) {
    override fun getUseDuration(stack: ItemStack, entity: LivingEntity) = 72000
    override fun getUseAnimation(stack: ItemStack) = UseAnim.BOW
    override fun isEnchantable(stack: ItemStack) = false
    override fun use(level: Level, player: Player, hand: InteractionHand): InteractionResultHolder<ItemStack> {
        player.startUsingItem(hand)
        return InteractionResultHolder.success(player.getItemInHand(hand))
    }

    override fun releaseUsing(stack: ItemStack, level: Level, entity: LivingEntity, remaining: Int) {
        val player = entity as? Player ?: return
        if (level.isClientSide) return
        val infinity = stack.getEnchantmentLevel(
            level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.INFINITY)) > 0
        val string = if (player.abilities.instabuild || infinity) ItemStack.EMPTY
            else player.inventory.items.firstOrNull { it.`is`(Tags.Items.STRINGS) } ?: ItemStack.EMPTY
        if (string.isEmpty && !player.abilities.instabuild && !infinity) {
            player.displayClientMessage(Component.translatable("message.foundation.grapple_string"), false)
            return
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
        stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(player.usedItemHand))
        if (!player.abilities.instabuild) string.shrink(1)
    }
}
