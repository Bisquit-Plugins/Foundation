package host.bisquit.foundation.utility

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.mob.Breathless
import host.bisquit.foundation.oxygen.PartialSealableBlock
import host.bisquit.foundation.player.GearSlot
import host.bisquit.foundation.player.PlayerGear
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.HolderLookup
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.InteractionResultHolder
import net.minecraft.world.ItemInteractionResult
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.alchemy.PotionContents
import net.minecraft.world.item.alchemy.Potions
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.item.component.BlockItemStateProperties
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Level
import net.minecraft.world.level.LevelReader
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.minecraft.world.level.block.state.properties.BooleanProperty
import net.minecraft.world.level.storage.loot.LootParams
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.BlockHitResult
import net.neoforged.neoforge.items.ItemHandlerHelper

class EmergencyPostBlock(properties: Properties) : UtilityBlock(properties, UtilityRegistries.EMERGENCY_POST), PartialSealableBlock {
    init { registerDefaultState(stateDefinition.any().setValue(KIT, false).setValue(POWERED, false)) }
    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) { builder.add(KIT, POWERED) }
    override fun getStateForPlacement(context: BlockPlaceContext): BlockState =
        defaultBlockState().setValue(POWERED, context.level.hasNeighborSignal(context.clickedPos))
    override fun setPlacedBy(level: Level, pos: BlockPos, state: BlockState, placer: LivingEntity?, stack: ItemStack) {
        if (state.getValue(POWERED)) (level.getBlockEntity(pos) as? EmergencyPostBlockEntity)?.powered(true)
    }
    override fun neighborChanged(state: BlockState, level: Level, pos: BlockPos, block: Block, from: BlockPos, moving: Boolean) {
        val powered = level.hasNeighborSignal(pos)
        if (level.isClientSide || powered == state.getValue(POWERED)) return
        level.setBlock(pos, state.setValue(POWERED, powered), Block.UPDATE_CLIENTS)
        (level.getBlockEntity(pos) as? EmergencyPostBlockEntity)?.powered(powered)
    }
    override fun isSealed(level: BlockGetter, pos: BlockPos, state: BlockState, face: Direction) = face.axis.isVertical
    override fun useWithoutItem(state: BlockState, level: Level, pos: BlockPos, player: Player, hit: BlockHitResult): InteractionResult {
        if (!level.isClientSide) (level.getBlockEntity(pos) as? EmergencyPostBlockEntity)?.click(player, hit.direction, InteractionHand.MAIN_HAND)
        return InteractionResult.sidedSuccess(level.isClientSide)
    }
    override fun useItemOn(stack: ItemStack, state: BlockState, level: Level, pos: BlockPos, player: Player, hand: InteractionHand,
        hit: BlockHitResult): ItemInteractionResult {
        if (!level.isClientSide) (level.getBlockEntity(pos) as? EmergencyPostBlockEntity)?.click(player, hit.direction, hand)
        return ItemInteractionResult.sidedSuccess(level.isClientSide)
    }

    private fun stack(state: BlockState) = if (state.getValue(KIT)) filledStack() else ItemStack(this)
    @Suppress("OVERRIDE_DEPRECATION")
    override fun getCloneItemStack(level: LevelReader, pos: BlockPos, state: BlockState) = stack(state)
    override fun getDrops(state: BlockState, params: LootParams.Builder) = listOf(stack(state))

    companion object {
        val KIT = BooleanProperty.create("kit")
        val POWERED: BooleanProperty = BlockStateProperties.POWERED
        fun filledStack() = utilityItem("emergency_post").apply {
            set(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(KIT, true))
            set(DataComponents.ITEM_NAME, Component.translatable("block.foundation.emergency_post.filled"))
        }
    }
}

class EmergencyPostBlockEntity(pos: BlockPos, state: BlockState) : UtilityBlockEntity(UtilityRegistries.EMERGENCY_POST.get(), pos, state) {
    var open = 0
        private set
    val angles = FloatArray(4)
    val previousAngles = FloatArray(4)
    private var cooldown = 0
    private var initialized = false
    private val lights = BrightAir()

    override fun tick() {
        val level = level ?: return
        if (level.isClientSide) {
            for (index in angles.indices) {
                previousAngles[index] = angles[index]
                angles[index] = (angles[index] + if (open and (1 shl index) != 0) 4f else -4f).coerceIn(0f, 90f)
            }
            return
        }
        if (!initialized) {
            initialized = true
            val offsets = listOf(-6 to 0, 6 to 0, 0 to -6, 0 to 6, -5 to -5, -5 to 5, 5 to 5, 5 to -5)
            lights.replace(level, offsets.mapNotNull { (x, z) ->
                val at = worldPosition.offset(x, 0, z)
                listOf(at, at.above()).firstOrNull { level.hasChunkAt(it) && (level.getBlockState(it).isAir || BrightAir.isAir(level.getBlockState(it))) }
            }.toSet())
            setChanged()
        }
        if (cooldown > 0) cooldown--
        var blocked = open
        for ((index, side) in SIDES.withIndex()) {
            if (open and (1 shl index) == 0) continue
            val at = worldPosition.relative(side)
            if (!level.hasChunkAt(at)) continue
            val shape = level.getBlockState(at).getCollisionShape(level, at)
            val flap = when (side) {
                Direction.NORTH -> AABB(0.125, 0.125, 11 / 16.0, 0.875, 0.875, 1.0)
                Direction.SOUTH -> AABB(0.125, 0.125, 0.0, 0.875, 0.875, 5 / 16.0)
                Direction.WEST -> AABB(11 / 16.0, 0.125, 0.125, 1.0, 0.875, 0.875)
                else -> AABB(0.0, 0.125, 0.125, 5 / 16.0, 0.875, 0.875)
            }
            if (shape.toAabbs().any(flap::intersects)) blocked = blocked and (1 shl index).inv()
        }
        if (blocked != open) { open = blocked; sync() }
        if (level.random.nextInt(15) == 0) {
            val p = worldPosition
            scareMobs(level, AABB(p.x - 14.0, p.y - 7.0, p.z - 14.0, p.x + 14.0, p.y + 7.0, p.z + 14.0), p, 12, 5, 1.1, 14 to 7) { it is Breathless }
        }
    }

    fun click(player: Player, side: Direction, hand: InteractionHand) {
        val level = level ?: return
        if (level.isClientSide || side !in SIDES) return
        val bit = 1 shl SIDES.indexOf(side)
        if (open and bit != 0 && cooldown == 0) {
            if (blockState.getValue(EmergencyPostBlock.KIT)) {
                level.setBlockAndUpdate(worldPosition, blockState.setValue(EmergencyPostBlock.KIT, false))
                ItemHandlerHelper.giveItemToPlayer(player, utilityItem("emergency_kit"), 0)
                sync()
                return
            }
            val held = player.getItemInHand(hand)
            if (held.`is`(utilityItem("emergency_kit").item)) {
                held.shrink(1)
                level.setBlockAndUpdate(worldPosition, blockState.setValue(EmergencyPostBlock.KIT, true))
                open = bit
            }
        }
        cooldown = 12
        open = open xor bit
        sync()
    }

    /** A rising redstone signal opens every flap that has room, a falling one closes them all */
    fun powered(on: Boolean) {
        open = if (on) 15 else 0
        sync()
    }

    override fun getUpdateTag(registries: HolderLookup.Provider) = CompoundTag().apply { putInt("Open", open) }

    override fun broken() { level?.let(lights::clear) }
    override fun saveAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.saveAdditional(tag, registries)
        tag.putInt("Open", open)
        lights.save(tag)
    }
    override fun loadAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.loadAdditional(tag, registries)
        open = tag.getInt("Open") and 15
        lights.load(tag)
    }

    companion object { val SIDES = listOf(Direction.NORTH, Direction.WEST, Direction.SOUTH, Direction.EAST) }
}

class EmergencyKitItem(properties: Properties) : Item(properties) {
    override fun use(level: Level, player: Player, hand: InteractionHand): InteractionResultHolder<ItemStack> {
        val held = player.getItemInHand(hand)
        if (player is ServerPlayer) {
            val gear = PlayerGear.inventory(player)
            for (stack in contents()) {
                val slot = listOf(GearSlot.MASK, GearSlot.GEAR, GearSlot.LEFT_TANK, GearSlot.RIGHT_TANK, GearSlot.PARACHUTE)
                    .firstOrNull { it.accepts(stack) && gear[it].isEmpty }
                if (slot != null) gear[slot] = stack else ItemHandlerHelper.giveItemToPlayer(player, stack, 0)
            }
            held.shrink(1)
        }
        return InteractionResultHolder.sidedSuccess(held, level.isClientSide)
    }

    companion object {
        fun contents() = listOf(
            utilityItem("oxygen_mask"), utilityItem("oxygen_gear"), utilityItem("light_oxygen_tank"), utilityItem("light_oxygen_tank"),
            utilityItem("steel_pickaxe"), utilityItem("canned_beef"),
            PotionContents.createItemStack(Items.POTION, Potions.HEALING), PotionContents.createItemStack(Items.POTION, Potions.LONG_NIGHT_VISION),
            utilityItem("red_parachute"),
        )
    }
}

internal fun utilityItem(id: String) = ItemStack(BuiltInRegistries.ITEM.getValue(Foundation.id(id)))
