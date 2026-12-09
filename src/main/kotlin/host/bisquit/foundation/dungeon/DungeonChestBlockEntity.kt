package host.bisquit.foundation.dungeon

import host.bisquit.foundation.core.registry.ModSounds
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.HolderLookup
import net.minecraft.nbt.CompoundTag
import net.minecraft.world.entity.ContainerUser
import net.minecraft.network.chat.Component
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket
import net.minecraft.server.level.ServerLevel
import net.minecraft.sounds.SoundSource
import net.minecraft.world.CompoundContainer
import net.minecraft.world.WorldlyContainer
import net.minecraft.world.level.Level
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.ChestMenu
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.block.entity.ChestBlockEntity
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.storage.loot.LootParams
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets
import net.minecraft.world.level.storage.loot.parameters.LootContextParams
import net.minecraft.world.level.storage.ValueInput
import net.minecraft.world.level.storage.ValueOutput
import net.minecraft.world.phys.Vec3
import java.util.Collections
import java.util.UUID
import java.util.WeakHashMap

class DungeonChestBlockEntity(pos: BlockPos, state: BlockState) : ChestBlockEntity(DungeonFeature.CHEST.get(), pos, state), WorldlyContainer {
    val tier = (state.block as DungeonChestBlock).tier
    var locked = true
        private set
    var lootPending = false
        private set
    private var lootSeed = 0L
    private val warningTime = mutableMapOf<UUID, Long>()

    override fun onLoad() {
        super.onLoad()
        if (level is ServerLevel) loadedChests.add(this)
    }

    override fun getDefaultName() = Component.translatable("container.foundation.treasure_chest")
    override fun canOpen(player: Player) = !locked && super.canOpen(player)
    override fun stillValid(player: Player) = !locked && super.stillValid(player)
    override fun startOpen(user: ContainerUser) { if (!locked) super<ChestBlockEntity>.startOpen(user) }
    override fun removeItem(slot: Int, count: Int) = if (locked) ItemStack.EMPTY else super.removeItem(slot, count)
    override fun removeItemNoUpdate(slot: Int) = if (locked) ItemStack.EMPTY else super.removeItemNoUpdate(slot)
    override fun getSlotsForFace(side: Direction) = intArrayOf()
    override fun canPlaceItemThroughFace(slot: Int, stack: ItemStack, side: Direction?) = false
    override fun canTakeItemThroughFace(slot: Int, stack: ItemStack, side: Direction) = false

    fun tryUnlock(player: Player, key: ItemStack): Boolean {
        val server = level as? ServerLevel ?: return !locked
        if (locked) {
            if (player.isSpectator || !key.`is`(tier.key)) {
                val lastWarning = warningTime[player.uuid]
                if (lastWarning == null || server.gameTime - lastWarning >= 100) {
                    player.sendOverlayMessage(Component.translatable("dungeon.foundation.wrong_key", tier.number))
                    warningTime[player.uuid] = server.gameTime
                }
                return false
            }
            if (!player.isCreative) key.shrink(1)
            unlock(player)
            server.playSound(null, worldPosition, ModSounds.PLAYER_UNLOCKCHEST.get(), SoundSource.PLAYERS, 1f, 1f)
        }
        return true
    }

    private fun unlock(player: Player) {
        locked = false
        fillLoot(player)
        sync()
    }

    fun prepareLoot(seed: Long) {
        lootPending = true
        lootSeed = seed
        setChanged()
    }

    private fun fillLoot(player: Player?) {
        val server = level as? ServerLevel ?: return
        if (!lootPending) return
        lootPending = false
        val params = LootParams.Builder(server).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(worldPosition))
            .withOptionalParameter(LootContextParams.THIS_ENTITY, player).withLuck(player?.luck ?: 0f).create(LootContextParamSets.CHEST)
        server.server.reloadableRegistries().getLootTable(tier.lootTable).fill(this, params, if (lootSeed == 0L) server.random.nextLong() else lootSeed)
        setChanged()
    }

    /** Each victory clears and locks the chest, then adds guaranteed treasure. */
    fun receiveTreasure(treasure: ItemStack) {
        super.clearContent()
        locked = true
        fillLoot(null)
        val random = level?.random ?: return
        if (!treasure.isEmpty) setItem(random.nextInt(containerSize), treasure.copy())
        sync()
        level?.players()?.forEach { player ->
            val menu = player.containerMenu as? ChestMenu
            val container = menu?.container
            if (container === this || container is CompoundContainer && container.contains(this)) player.closeContainer()
        }
    }

    private fun sync() {
        setChanged()
        level?.sendBlockUpdated(worldPosition, blockState, blockState, 3)
        level?.updateNeighbourForOutputSignal(worldPosition, blockState.block)
    }

    override fun saveAdditional(output: ValueOutput) {
        super.saveAdditional(output)
        output.putBoolean("DungeonLocked", locked)
        output.putBoolean("LootPending", lootPending)
        output.putLong("DungeonLootSeed", lootSeed)
    }

    override fun loadAdditional(input: ValueInput) {
        super.loadAdditional(input)
        locked = input.getBooleanOr("DungeonLocked", true)
        lootPending = input.getBooleanOr("LootPending", false)
        lootSeed = input.getLongOr("DungeonLootSeed", 0)
    }

    override fun getUpdatePacket() = ClientboundBlockEntityDataPacket.create(this)
    /** Clients only draw the lock: the treasure and loot seed stay on the server. */
    override fun getUpdateTag(registries: HolderLookup.Provider) = CompoundTag().apply { putBoolean("DungeonLocked", locked) }

    companion object {
        /** Server chests only, so only the server thread touches it. */
        private val loadedChests = Collections.newSetFromMap(WeakHashMap<DungeonChestBlockEntity, Boolean>())

        fun findClosest(level: Level?, pos: Vec3, tier: Int) = loadedChests.asSequence()
            .filter { !it.isRemoved && it.level === level && it.tier.number == tier }
            .filter { pos.distanceToSqr(Vec3.atCenterOf(it.blockPos)) < 1_000_000 }
            .minByOrNull { pos.distanceToSqr(Vec3.atCenterOf(it.blockPos)) }
    }
}
