package host.bisquit.foundation.fluid

import host.bisquit.foundation.Foundation
import net.minecraft.core.component.DataComponentType
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.network.chat.Component
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResultHolder
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.ClipContext
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.HitResult
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.SimpleFluidContent
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction
import net.neoforged.neoforge.fluids.capability.templates.FluidHandlerItemStack
import net.neoforged.neoforge.registries.DeferredRegister
import kotlin.math.roundToInt

class CanisterItem(val fluid: SpaceFluids.Entry, properties: Properties) : Item(
    properties.stacksTo(1).component(CONTENTS, SimpleFluidContent.copyOf(FluidStack(fluid.source.get(), CAPACITY))),
) {
    override fun isBarVisible(stack: ItemStack) = true
    override fun getBarWidth(stack: ItemStack) = (13f * fillFraction(stack)).roundToInt()
    override fun getBarColor(stack: ItemStack) = 0x3BB5E8
    override fun hasCraftingRemainingItem(stack: ItemStack) = true
    override fun getCraftingRemainingItem(stack: ItemStack) = emptyCanister()
    override fun getName(stack: ItemStack): Component =
        if (fillFraction(stack) == 0f) Component.translatable("item.foundation.empty_canister") else super.getName(stack)

    override fun use(level: Level, player: Player, hand: InteractionHand): InteractionResultHolder<ItemStack> {
        val stack = player.getItemInHand(hand)
        if (fluid !== SpaceFluids.LIQUID_NITROGEN) return InteractionResultHolder.pass(stack)
        val handler = Handler(stack)
        if (handler.drain(125, FluidAction.SIMULATE).amount != 125) return InteractionResultHolder.pass(stack)
        val hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY)
        if (hit.type != HitResult.Type.BLOCK || !level.mayInteract(player, hit.blockPos) || !player.mayUseItemAt(hit.blockPos, hit.direction,
            stack)) return InteractionResultHolder.pass(stack)
        val frozen = when (level.getBlockState(hit.blockPos).block) {
            Blocks.WATER -> Blocks.ICE
            Blocks.LAVA -> Blocks.OBSIDIAN
            else -> return InteractionResultHolder.pass(stack)
        }
        if (!level.isClientSide) {
            level.setBlockAndUpdate(hit.blockPos, frozen.defaultBlockState())
            handler.drain(125, FluidAction.EXECUTE)
            level.playSound(null, hit.blockPos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.NEUTRAL, 1f, level.random.nextFloat() * 0.4f + 0.8f)
        }
        return InteractionResultHolder.sidedSuccess(handler.container, level.isClientSide)
    }

    class Handler(stack: ItemStack) : FluidHandlerItemStack(CONTENTS, stack, CAPACITY) {
        override fun isFluidValid(tank: Int, stack: FluidStack) = tank == 0 && canFillFluidType(stack)

        override fun canFillFluidType(fluid: FluidStack): Boolean {
            val target = SpaceFluids.forCanister(fluid.fluid) ?: return false
            return this.fluid.isEmpty || this.fluid.fluid.isSame(target.source.get())
        }

        override fun fill(resource: FluidStack, action: FluidAction): Int {
            val target = SpaceFluids.forCanister(resource.fluid) ?: return 0
            return super.fill(FluidStack(target.source, resource.amount, resource.componentsPatch), action)
        }

        override fun setFluid(fluid: FluidStack) {
            val target = SpaceFluids.forCanister(fluid.fluid) ?: return
            val item = BuiltInRegistries.ITEM.getValue(Foundation.id(requireNotNull(target.canisterId)))
            if (container.item != item) container = container.transmuteCopy(item)
            super.setFluid(fluid)
        }

        override fun setContainerToEmpty() {
            super.setContainerToEmpty()
            container = emptyCanister()
        }
    }

    companion object {
        const val CAPACITY = 1000
        val components = DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, Foundation.ID)
        val CONTENTS = components.register("canister_contents") { ->
            DataComponentType.builder<SimpleFluidContent>().persistent(SimpleFluidContent.CODEC)
                .networkSynchronized(SimpleFluidContent.STREAM_CODEC).build()
        }

        fun fillFraction(stack: ItemStack) = stack.getOrDefault(CONTENTS, SimpleFluidContent.EMPTY).amount.toFloat() / CAPACITY

        fun emptyCanister() = ItemStack(BuiltInRegistries.ITEM.getValue(Foundation.id("oil_canister"))).apply { remove(CONTENTS) }

        fun registerCapabilities(event: RegisterCapabilitiesEvent) {
            SpaceFluids.all.mapNotNull { it.canisterId }.forEach { id ->
                event.registerItem(Capabilities.FluidHandler.ITEM, { stack, _ -> Handler(stack) }, BuiltInRegistries.ITEM.getValue(Foundation.id(id)))
            }
        }
    }
}
