package host.bisquit.foundation.rocket

import host.bisquit.foundation.fluid.SpaceFluids
import host.bisquit.foundation.space.celestialBody
import host.bisquit.foundation.world.physics.gravityScale
import net.minecraft.ChatFormatting
import net.minecraft.network.chat.Component
import net.minecraft.world.InteractionResult
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.TooltipFlag
import net.minecraft.world.item.context.UseOnContext
import net.minecraft.world.level.Level
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.capability.IFluidHandler

/**
 * A rocket of [tier]. A crewed rocket carries its pilot and nothing else; a [cargoOnly] rocket carries 54 stacks
 * and no pilot, sent by a launch controller or its own launch button. [prefueled] rockets are creative items that
 * arrive with a full tank. Fuel, cargo and engine travel with the stack as components.
 */
class RocketItem(val tier: RocketTier, val prefueled: Boolean = false, val cargoOnly: Boolean = false, properties: Properties) :
    Item(properties.stacksTo(1)) {

    val cargoSlots get() = if (cargoOnly) 54 else 0

    /** The OBJ model and texture, as `tools/rockets/<tier model>.py` writes them (with `--cargo` for a cargo-only twin). */
    val model get() = if (cargoOnly) "${tier.model}_cargo" else tier.model

    /**
     * Places the rocket on the full pad that the clicked block belongs to, its front toward the player, if that pad
     * is free and of a kind this tier uses.
     */
    override fun useOn(context: UseOnContext): InteractionResult {
        val level = context.level
        val (kind, center) = PadKind.padAt(level, context.clickedPos) ?: return InteractionResult.PASS
        if (!tier.accepts(kind)) return InteractionResult.FAIL
        if (level.isClientSide) return InteractionResult.SUCCESS
        val pad = level.getBlockEntity(center) as? LandingPadBlockEntity ?: return InteractionResult.FAIL
        if (pad.dockedRocket != null) return InteractionResult.FAIL
        if (tier == RocketTier.TIER_6 && context.itemInHand.get(RocketFeature.engine.get()) == RocketEngine.ION_ENGINE &&
            (level.celestialBody == null || gravityScale(level) > 0.25)) {
            context.player?.sendSystemMessage(Component.translatableWithFallback("gui.message.planet_not_for_ion",
                "This planet is not suitable for an ion engine.").withStyle(ChatFormatting.DARK_RED))
            return InteractionResult.FAIL
        }
        val rocket = create(level, context.itemInHand) ?: return InteractionResult.FAIL
        if (prefueled) rocket.fuelTank.fill(FluidStack(SpaceFluids.FUEL.source.get(), tier.fuelCapacity),
            IFluidHandler.FluidAction.EXECUTE)
        rocket.moveTo(center.x + 0.5, center.y + PadKind.TOP, center.z + 0.5, context.horizontalDirection.opposite.toYRot(), 0f)
        level.addFreshEntity(rocket)
        context.itemInHand.consume(1, context.player)
        return InteractionResult.SUCCESS
    }

    override fun isFoil(stack: ItemStack) = prefueled || super.isFoil(stack)

    override fun appendHoverText(stack: ItemStack, context: TooltipContext, tooltip: MutableList<Component>, flag: TooltipFlag) {
        if (cargoSlots > 0) tooltip += Component.translatable("tooltip.foundation.rocket.storage_$cargoSlots").withStyle(ChatFormatting.GRAY)
        if (prefueled) tooltip += Component.translatable("gui.foundation.creative_only").withStyle(ChatFormatting.RED, ChatFormatting.ITALIC)
        if (cargoOnly) tooltip += Component.translatable("tooltip.foundation.rocket.cargo_only").withStyle(ChatFormatting.GOLD)
        if (cargoOnly) tooltip += Component.translatableWithFallback("gui.requires_controller.desc",
            "Requires Launch Controller").withStyle(ChatFormatting.AQUA)
        if (tier == RocketTier.TIER_5 || tier == RocketTier.TIER_6) tooltip += Component.translatableWithFallback("gui.message.need_advanced_lp.desc",
            "Can only be placed on Advanced Landing Pad.").withStyle(ChatFormatting.YELLOW)
        stack.get(RocketFeature.fuel.get())?.let {
            tooltip += Component.translatable("gui.foundation.fuel").append(": $it / ${tier.fuelCapacity}").withStyle(ChatFormatting.GRAY)
        }
        stack.get(RocketFeature.engine.get())?.let {
            tooltip += Component.translatable("gui.foundation.engine_type").withStyle(ChatFormatting.YELLOW)
                .append(Component.literal(" " + it.serializedName).withStyle(ChatFormatting.WHITE))
        }
    }

    companion object {
        /** A rocket entity recreated from [stack] with its fuel, cargo and engine, not yet positioned or spawned. */
        fun create(level: Level, stack: ItemStack): RocketEntity? {
            if (stack.item !is RocketItem) return null
            return RocketFeature.rocket.get().create(level)?.apply { load(stack) }
        }
    }
}
