package host.bisquit.foundation.vehicle

import net.minecraft.ChatFormatting
import net.minecraft.core.BlockPos
import net.minecraft.core.component.DataComponents
import net.minecraft.network.chat.Component
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.EntitySpawnReason
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.TooltipFlag
import net.minecraft.world.item.component.CustomData
import net.minecraft.world.item.component.TooltipDisplay
import net.minecraft.world.level.ClipContext
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.HitResult
import java.util.function.Consumer

/** A placeable [kind] vehicle. [prefueled] vehicles are creative items that arrive with a full tank. */
class VehicleItem(properties: Properties, val kind: VehicleKind, val prefueled: Boolean = false) : Item(properties) {
    override fun use(level: Level, player: Player, hand: InteractionHand): InteractionResult {
        val stack = player.getItemInHand(hand)
        val eye = player.eyePosition
        val look = player.getViewVector(1f)
        val hit = level.clip(ClipContext(eye, eye.add(look.scale(5.0)), ClipContext.Block.OUTLINE, ClipContext.Fluid.ANY, player))
        if (hit.type != HitResult.Type.BLOCK) return InteractionResult.PASS
        val obstructed = level.getEntities(player, player.boundingBox.expandTowards(look.scale(5.0)).inflate(1.0)) {
            it.isPickable && it.boundingBox.inflate(it.pickRadius.toDouble()).contains(eye)
        }.isNotEmpty()
        if (obstructed || !place(level, player, stack, hit.blockPos)) return InteractionResult.PASS
        return InteractionResult.SUCCESS
    }

    /** The ray and block-use paths share block-centered spawn and collision rules. */
    fun place(level: Level, player: Player, stack: ItemStack, hitPos: BlockPos): Boolean {
        val pos = if (level.getBlockState(hitPos).`is`(Blocks.SNOW)) hitPos.below() else hitPos
        val type = when (kind) {
            VehicleKind.BUGGY -> VehicleFeature.buggy.get()
            VehicleKind.MARS_ROVER -> VehicleFeature.rover.get()
        }
        val vehicle = type.create(level, EntitySpawnReason.SPAWN_ITEM_USE) ?: return false
        vehicle.setPos(pos.x + 0.5, pos.y + 1.0, pos.z + 0.5)
        if (!level.noCollision(vehicle, vehicle.boundingBox.deflate(0.1))) return false
        vehicle.fuelTank.fluidAmount = if (prefueled) kind.tankCapacity else storedFuel(stack) ?: 0
        if (!level.isClientSide) {
            if (!level.addFreshEntity(vehicle)) return false
            stack.consume(1, player)
        }
        return true
    }

    private fun storedFuel(stack: ItemStack): Int? = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getInt("BuggyFuel").orElse(null)

    override fun appendHoverText(stack: ItemStack, context: TooltipContext, display: TooltipDisplay, tooltip: Consumer<Component>,
        flag: TooltipFlag) {
        if (kind.cargoSlots > 0) tooltip.accept(Component.translatable("vehicle.foundation.storage_space").append(": ${kind.cargoSlots}"))
        if (prefueled) tooltip.accept(Component.translatable("gui.foundation.creative_only").withStyle(ChatFormatting.RED, ChatFormatting.ITALIC))
        storedFuel(stack)?.let { tooltip.accept(Component.translatable("vehicle.foundation.fuel").append(": $it / ${kind.tankCapacity}")) }
    }
}
