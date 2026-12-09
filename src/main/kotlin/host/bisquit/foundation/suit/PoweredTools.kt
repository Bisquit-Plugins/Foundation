package host.bisquit.foundation.suit

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.registry.ModSounds
import host.bisquit.foundation.energy.formatEnergy
import host.bisquit.foundation.energy.gj
import host.bisquit.foundation.fluid.CanisterItem
import host.bisquit.foundation.fluid.SpaceFluids
import host.bisquit.foundation.gsmachine.installedModules
import host.bisquit.foundation.suit.client.SuitClient
import net.minecraft.core.BlockPos
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.ComponentSerialization
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvent
import net.minecraft.sounds.SoundSource
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.InteractionResultHolder
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.TooltipFlag
import net.minecraft.world.item.context.UseOnContext
import net.minecraft.world.level.ClipContext
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.HitResult
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction
import net.neoforged.neoforge.network.PacketDistributor
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent
import kotlin.math.roundToInt

open class PoweredToolItem(private val joules: Int, private val description: String) : Item(Properties().stacksTo(1)), PoweredGear {
    override fun capacity(stack: ItemStack) = gj(joules)
    override fun isBarVisible(stack: ItemStack) = energy(stack) < capacity(stack)
    override fun getBarWidth(stack: ItemStack) = (13f * energy(stack) / capacity(stack)).roundToInt().coerceIn(0, 13)
    override fun getBarColor(stack: ItemStack) = 0x2ed8db
    override fun appendHoverText(stack: ItemStack, context: TooltipContext, tooltip: MutableList<Component>, flag: TooltipFlag) {
        tooltip += suitText(description)
        tooltip += Component.literal("${formatEnergy(energy(stack))}/${formatEnergy(capacity(stack))}")
    }
}

class GeologicalScannerItem : PoweredToolItem(60000, "geological_scanner.desc") {
    override fun useOn(context: UseOnContext): InteractionResult {
        val player = context.player ?: return InteractionResult.PASS
        val level = context.level
        val stack = context.itemInHand
        if (energy(stack) < gj(100)) {
            if (!level.isClientSide && !player.isShiftKeyDown) playScanSound(player, ModSounds.SCANNER_EMPTY.get())
            return InteractionResult.PASS
        }
        if (!level.isClientSide) {
            if (player.isShiftKeyDown) {
                update(stack) { it.putBoolean("scanner_fluid_mode", !it.getBoolean("scanner_fluid_mode")) }
                player.sendSystemMessage(suitText("scanner.title").append(": ${if (data(stack).getBoolean("scanner_fluid_mode")) 1 else 0}"))
            } else scan(player, stack, context.clickedPos)
        }
        return InteractionResult.sidedSuccess(level.isClientSide)
    }

    internal fun scan(player: Player, stack: ItemStack, pos: BlockPos): List<Component> {
        val level = player.level()
        val lines: List<Component>
        val icons: List<ItemStack>
        val duration: Int
        if (!data(stack).getBoolean("scanner_fluid_mode")) {
            val blocks = linkedMapOf<BlockState, Int>()
            for (scan in BlockPos.betweenClosed(pos.offset(-2, -2, -2), pos.offset(2, 2, 2))) {
                if (!level.hasChunkAt(scan)) continue
                val block = level.getBlockState(scan)
                if (!block.isAir) blocks[block] = blocks.getOrDefault(block, 0) + 1
            }
            lines = blocks.map { (block, count) -> block.block.name.copy().append(" x$count") }
            icons = blocks.keys.map { ItemStack(it.block) }
            duration = 50
            if (!player.isCreative) drain(stack, minOf(200, 20 * blocks.size))
        } else {
            var found: Pair<BlockState, Int>? = null
            search@ for (y in player.blockY downTo 6) for (x in -8 until 8) for (z in -8 until 8) {
                val scan = BlockPos(pos.x + x, y, pos.z + z)
                if (!level.hasChunkAt(scan)) continue
                val block = level.getBlockState(scan)
                if (block.`is`(Blocks.LAVA) || block.`is`(requireNotNull(SpaceFluids.OIL.block)
                    .get()) || block.`is`(requireNotNull(SpaceFluids.NATURAL_GAS.block).get())) {
                    found = block to y
                    break@search
                }
            }
            lines = found?.let { (block, y) -> listOf(block.block.name.copy().append(" Y: $y")) }.orEmpty()
            icons = found?.let { listOf(ItemStack(it.first.block)) }.orEmpty()
            duration = 100
            if (!player.isCreative) consume(stack, 20)
        }
        if (player is ServerPlayer) PacketDistributor.sendToPlayer(player, ScanResult(lines, icons, duration))
        playScanSound(player, if (lines.isEmpty()) ModSounds.SCANNER_NOTHING.get() else ModSounds.SCANNER_FOUND.get())
        return lines
    }

    private fun playScanSound(player: Player, sound: SoundEvent) =
        player.level().playSound(null, player.x, player.y, player.z, sound, SoundSource.PLAYERS, 1f, 1f)
}

class GasExtractorItem : PoweredToolItem(6000, "gas_extractor.desc") {
    override fun capacity(stack: ItemStack) = gj(if ("energy" in installedModules(stack)) 18000 else 6000)
    override fun use(level: Level, player: Player, hand: InteractionHand): InteractionResultHolder<ItemStack> {
        val stack = player.getItemInHand(hand)
        if (energy(stack) < gj(100)) return InteractionResultHolder.pass(stack)
        val eye = player.eyePosition
        val hit = level.clip(ClipContext(eye, eye.add(player.getViewVector(1f).scale(player.blockInteractionRange() + 10)), ClipContext.Block.OUTLINE,
            ClipContext.Fluid.ANY, player))
        if (hit.type != HitResult.Type.BLOCK || !level.mayInteract(player, hit.blockPos) || !player.mayUseItemAt(hit.blockPos, hit.direction,
            stack)) return InteractionResultHolder.pass(stack)
        if (!level.getBlockState(hit.blockPos).`is`(requireNotNull(SpaceFluids.NATURAL_GAS.block).get())) return InteractionResultHolder.pass(stack)
        if (!level.isClientSide && !extract(player, stack, hit.blockPos)) return InteractionResultHolder.pass(stack)
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide)
    }

    internal fun extract(player: Player, stack: ItemStack, pos: BlockPos): Boolean {
        if (energy(stack) < gj(100) || !player.level().getBlockState(pos).`is`(requireNotNull(SpaceFluids.NATURAL_GAS.block).get())) return false
        for ((slot, canister) in player.inventory.items.withIndex()) {
            if (canister.item !is CanisterItem || canister.count != 1) continue
            val handler = CanisterItem.Handler(canister)
            val fluid = FluidStack(SpaceFluids.NATURAL_GAS.source, 200)
            if (handler.fill(fluid, FluidAction.SIMULATE) <= 0) continue
            handler.fill(fluid, FluidAction.EXECUTE)
            player.inventory.setItem(slot, handler.container)
            player.level().setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState())
            if (!player.isCreative) consume(stack, 100)
            return true
        }
        return false
    }
}

internal data class ScanResult(val lines: List<Component>, val icons: List<ItemStack>, val ticks: Int) : CustomPacketPayload {
    override fun type() = TYPE
    companion object {
        val TYPE = CustomPacketPayload.Type<ScanResult>(Foundation.id("geological_scan"))
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, ScanResult> = StreamCodec.composite(
            ComponentSerialization.TRUSTED_STREAM_CODEC.apply(ByteBufCodecs.list()), ScanResult::lines,
            ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list()), ScanResult::icons,
            ByteBufCodecs.VAR_INT, ScanResult::ticks, ::ScanResult,
        )
        fun register(event: RegisterPayloadHandlersEvent) {
            event.registrar("1").playToClient(TYPE, CODEC) { payload, _ ->
                if (FMLEnvironment.getDist().isClient) SuitClient.scan(payload)
            }
        }
    }
}
