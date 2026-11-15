package host.bisquit.foundation.vehicle

import net.minecraft.ChatFormatting
import net.minecraft.core.BlockPos
import net.minecraft.core.component.DataComponents
import net.minecraft.network.chat.Component
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResultHolder
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.TooltipFlag
import net.minecraft.world.item.component.CustomData
import net.minecraft.world.level.ClipContext
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.HitResult
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction
import host.bisquit.foundation.fluid.SpaceFluids

/** A placeable [kind] vehicle. [prefueled] vehicles are creative items that arrive with a full tank. */
class VehicleItem(properties: Properties, val kind: VehicleKind, val variant: Int = 0, val prefueled: Boolean = false) : Item(properties) {
    override fun use(level: Level, player: Player, hand: InteractionHand): InteractionResultHolder<ItemStack> {
        val stack = player.getItemInHand(hand)
        val eye = player.eyePosition
        val look = player.getViewVector(1f)
        val hit = level.clip(ClipContext(eye, eye.add(look.scale(5.0)), ClipContext.Block.OUTLINE, ClipContext.Fluid.ANY, player))
        if (hit.type != HitResult.Type.BLOCK) return InteractionResultHolder.pass(stack)
        val obstructed = level.getEntities(player, player.boundingBox.expandTowards(look.scale(5.0)).inflate(1.0)) {
            it.isPickable && it.boundingBox.inflate(it.pickRadius.toDouble()).contains(eye)
        }.isNotEmpty()
        if (obstructed || !place(level, player, stack, hit.blockPos)) return InteractionResultHolder.pass(stack)
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide)
    }

    /** The ray and block-use paths share block-centered spawn and collision rules. */
    fun place(level: Level, player: Player, stack: ItemStack, hitPos: BlockPos): Boolean {
        val pos = if (level.getBlockState(hitPos).`is`(Blocks.SNOW)) hitPos.below() else hitPos
        val vehicle = when (kind) {
            VehicleKind.BUGGY -> VehicleFeature.buggy.get().create(level)
            VehicleKind.MARS_ROVER -> VehicleFeature.rover.get().create(level)
        } ?: return false
        vehicle.variant = variant
        vehicle.setPos(pos.x + 0.5, pos.y + 1.0, pos.z + 0.5)
        if (!level.noCollision(vehicle, vehicle.boundingBox.deflate(0.1))) return false
        val fuel = if (prefueled) kind.tankCapacity
            else stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getInt("BuggyFuel")
        vehicle.fuelTank.fill(FluidStack(SpaceFluids.FUEL.source.get(), fuel.coerceIn(0, kind.tankCapacity)), FluidAction.EXECUTE)
        if (!level.isClientSide) {
            if (!level.addFreshEntity(vehicle)) return false
            stack.consume(1, player)
        }
        return true
    }

    override fun appendHoverText(stack: ItemStack, context: TooltipContext, tooltip: MutableList<Component>, flag: TooltipFlag) {
        if (variant != 0) tooltip += Component.translatable("vehicle.foundation.storage_space").append(": ${variant * 18}")
        if (prefueled) tooltip += Component.translatable("gui.foundation.creative_only").withStyle(ChatFormatting.RED, ChatFormatting.ITALIC)
        val data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag()
        if (data.contains("BuggyFuel")) tooltip += Component.translatable("vehicle.foundation.fuel")
            .append(": ${data.getInt("BuggyFuel")} / ${kind.tankCapacity}")
    }
}
