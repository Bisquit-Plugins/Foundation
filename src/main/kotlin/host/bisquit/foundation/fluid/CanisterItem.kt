package host.bisquit.foundation.fluid

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.machine.simulate
import host.bisquit.foundation.machine.transact
import net.minecraft.core.component.DataComponentType
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.network.chat.Component
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemInstance
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.ItemStackTemplate
import net.minecraft.world.level.ClipContext
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.HitResult
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.SimpleFluidContent
import net.neoforged.neoforge.registries.DeferredRegister
import net.neoforged.neoforge.transfer.ItemAccessResourceHandler
import net.neoforged.neoforge.transfer.access.ItemAccess
import net.neoforged.neoforge.transfer.fluid.FluidResource
import net.neoforged.neoforge.transfer.item.ItemResource
import net.neoforged.neoforge.transfer.transaction.TransactionContext
import kotlin.math.roundToInt

class CanisterItem(val fluid: SpaceFluids.Entry, properties: Properties) : Item(
    properties.stacksTo(1).delayedComponent(CONTENTS.get()) { SimpleFluidContent.copyOf(FluidStack(fluid.source.get(), CAPACITY)) },
) {
    override fun isBarVisible(stack: ItemStack) = true
    override fun getBarWidth(stack: ItemStack) = (13f * fillFraction(stack)).roundToInt()
    override fun getBarColor(stack: ItemStack) = 0x3BB5E8
    override fun getCraftingRemainder(instance: ItemInstance): ItemStackTemplate = ItemStackTemplate.fromNonEmptyStack(emptyCanister())
    override fun getName(stack: ItemStack): Component =
        if (fillFraction(stack) == 0f) Component.translatable("item.foundation.empty_canister") else super.getName(stack)

    override fun use(level: Level, player: Player, hand: InteractionHand): InteractionResult {
        if (fluid !== SpaceFluids.LIQUID_NITROGEN) return InteractionResult.PASS
        val handler = Handler(ItemAccess.forPlayerInteraction(player, hand))
        val contents = handler.getResource(0)
        if (contents.isEmpty || simulate { handler.extract(0, contents, DOSE, it) } != DOSE) return InteractionResult.PASS
        val hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY)
        if (hit.type != HitResult.Type.BLOCK || !level.mayInteract(player, hit.blockPos) ||
            !player.mayUseItemAt(hit.blockPos, hit.direction, player.getItemInHand(hand))) return InteractionResult.PASS
        val frozen = when (level.getBlockState(hit.blockPos).block) {
            Blocks.WATER -> Blocks.ICE
            Blocks.LAVA -> Blocks.OBSIDIAN
            else -> return InteractionResult.PASS
        }
        if (!level.isClientSide) {
            level.setBlockAndUpdate(hit.blockPos, frozen.defaultBlockState())
            transact { handler.extract(0, contents, DOSE, it) }
            level.playSound(null, hit.blockPos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.NEUTRAL, 1f, level.random.nextFloat() * 0.4f + 0.8f)
        }
        return InteractionResult.SUCCESS
    }

    /**
     * The fluid in a canister. Any canister fluid goes into an empty canister, which turns into that fluid's canister;
     * the Galacticraft oil and fuel become the canisters' oil and fuel. A drained canister becomes [emptyCanister].
     */
    class Handler(access: ItemAccess) : ItemAccessResourceHandler<FluidResource>(access, 1) {
        override fun getResourceFrom(accessResource: ItemResource, index: Int): FluidResource =
            if (accessResource.item is CanisterItem) FluidResource.of(accessResource.getOrDefault(CONTENTS, SimpleFluidContent.EMPTY).copy())
            else FluidResource.EMPTY

        override fun getAmountFrom(accessResource: ItemResource, index: Int) =
            if (accessResource.item is CanisterItem) accessResource.getOrDefault(CONTENTS, SimpleFluidContent.EMPTY).amount else 0

        override fun update(accessResource: ItemResource, index: Int, newResource: FluidResource, newAmount: Int): ItemResource {
            if (newAmount == 0) return ItemResource.of(emptyCanister())
            val canister = SpaceFluids.forCanister(newResource.fluid)?.canisterId ?: return ItemResource.EMPTY
            val item = BuiltInRegistries.ITEM.getValue(Foundation.id(canister))
            return ItemResource.of(item, accessResource.componentsPatch).with(CONTENTS, SimpleFluidContent.copyOf(newResource.toStack(newAmount)))
        }

        override fun isValid(index: Int, resource: FluidResource) = SpaceFluids.forCanister(resource.fluid) != null

        override fun getCapacity(index: Int, resource: FluidResource) = CAPACITY

        override fun insert(index: Int, resource: FluidResource, amount: Int, transaction: TransactionContext): Int {
            val target = SpaceFluids.forCanister(resource.fluid) ?: return 0
            return super.insert(index, FluidResource.of(target.source.get(), resource.componentsPatch), amount, transaction)
        }
    }

    companion object {
        const val CAPACITY = 1000
        private const val DOSE = 125
        val components = DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, Foundation.ID)
        val CONTENTS = components.register("canister_contents") { ->
            DataComponentType.builder<SimpleFluidContent>().persistent(SimpleFluidContent.CODEC)
                .networkSynchronized(SimpleFluidContent.STREAM_CODEC).build()
        }

        fun fillFraction(stack: ItemStack) = stack.getOrDefault(CONTENTS, SimpleFluidContent.EMPTY).amount.toFloat() / CAPACITY

        fun emptyCanister() = ItemStack(BuiltInRegistries.ITEM.getValue(Foundation.id("oil_canister"))).apply { remove(CONTENTS) }

        fun registerCapabilities(event: RegisterCapabilitiesEvent) {
            SpaceFluids.all.mapNotNull { it.canisterId }.forEach { id ->
                event.registerItem(Capabilities.Fluid.ITEM, { _, access -> Handler(access) }, BuiltInRegistries.ITEM.getValue(Foundation.id(id)))
            }
        }
    }
}
