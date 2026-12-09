package host.bisquit.foundation.dungeon

import host.bisquit.foundation.boss.Boss
import host.bisquit.foundation.boss.BossSpawner
import net.minecraft.core.BlockPos
import com.mojang.serialization.Codec
import net.minecraft.core.UUIDUtil
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.server.level.ServerLevel
import net.minecraft.sounds.SoundSource
import net.minecraft.world.entity.EntitySpawnReason
import net.minecraft.world.entity.monster.Monster
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.ChunkPos
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.storage.ValueInput
import net.minecraft.world.level.storage.ValueOutput
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.event.EventHooks
import java.util.UUID

class DungeonSpawnerBlockEntity(pos: BlockPos, state: BlockState) : BlockEntity(DungeonFeature.SPAWNER.get(), pos, state), BossSpawner {
    val tier = (state.block as DungeonSpawnerBlock).tier
    override var roomBounds = tier.defaultRoom(pos)
        private set
    var chestPos: BlockPos? = null
        private set
    var bossId: UUID? = null
        private set
    private var bossPos: BlockPos? = null
    private var lastOccupied = false
    private var recoverBoss = true
    private var pendingTreasure: ItemStack? = null
    var cooldownUntil = 0L
        private set

    /** The generator supplies absolute world bounds, including the room's interior height. */
    fun setRoom(bounds: AABB) {
        roomBounds = bounds
        setChanged()
    }

    fun linkChest(pos: BlockPos) {
        chestPos = pos.immutable()
        setChanged()
    }

    fun serverTick() {
        val server = level as? ServerLevel ?: return
        pendingTreasure?.let { treasure ->
            val linked = chestPos
            if (linked != null && !server.hasChunkAt(linked)) return
            val chest = linked?.let { server.getBlockEntity(it) as? DungeonChestBlockEntity }?.takeIf { it.tier == tier }
                ?: DungeonChestBlockEntity.findClosest(server, Vec3.atCenterOf(worldPosition), tier.number)
            chest?.receiveTreasure(treasure)
            pendingTreasure = null
            setChanged()
        }
        if (server.gameTime % SUPPRESS_INTERVAL == 0L) suppressMobs(server)
        val occupied = server.players().any { !it.isSpectator && it.boundingBox.intersects(roomBounds) }
        val entered = occupied && !lastOccupied
        if (lastOccupied != occupied) {
            lastOccupied = occupied
            setChanged()
        }
        val active = bossId?.let { server.getEntity(it) as? Boss }
        if (active != null && !active.isRemoved) {
            if (bossPos != active.blockPosition()) {
                bossPos = active.blockPosition()
                setChanged()
            }
            if (active.isAlive && !occupied) active.abandonRoom()
            return
        }
        if (bossId != null && bossPos?.let { !server.hasChunkAt(it) || !server.areEntitiesLoaded(ChunkPos.pack(it)) } == true) return
        if (bossId != null) {
            bossId = null
            bossPos = null
            recoverBoss = true
            setChanged()
        }
        if (recoverBoss && recoverBoss(server)) return
        if (!entered || System.currentTimeMillis() < cooldownUntil) return
        val boss = tier.bossType.create(server, EntitySpawnReason.SPAWNER) as? Boss ?: return
        boss.setPos(worldPosition.x + 0.5, worldPosition.y + 1.0, worldPosition.z + 0.5)
        boss.linkSpawner(worldPosition)
        EventHooks.finalizeMobSpawn(boss, server, server.getCurrentDifficultyAt(boss.blockPosition()), EntitySpawnReason.SPAWNER, null)
        if (!server.addFreshEntity(boss)) return
        track(boss)
        tier.spawnSound?.let { server.playSound(null, boss.x, boss.y, boss.z, it, SoundSource.AMBIENT, 9f, 1.4f) }
    }

    /**
     * Adopts a boss already standing in the search bounds, once after loading or losing track of it, as soon as the
     * entities around the spawner are loaded. Returns whether one was found.
     */
    private fun recoverBoss(server: ServerLevel): Boolean {
        val bounds = roomBounds
        for (x in (bounds.minX.toInt() shr 4)..(bounds.maxX.toInt() shr 4)) for (z in (bounds.minZ.toInt() shr 4)..(bounds.maxZ.toInt() shr 4)) {
            if (!server.areEntitiesLoaded(ChunkPos.pack(x, z))) return false
        }
        recoverBoss = false
        val existing = server.getEntitiesOfClass(Boss::class.java, bounds)
            .firstOrNull { !it.isRemoved && it.type == tier.bossType && (it.spawnerPos == null || it.spawnerPos == worldPosition) } ?: return false
        track(existing)
        return true
    }

    private fun track(boss: Boss) {
        bossId = boss.uuid
        bossPos = boss.blockPosition()
        boss.linkSpawner(worldPosition)
        setChanged()
    }

    private fun suppressMobs(server: ServerLevel) {
        server.getEntitiesOfClass(Monster::class.java, roomBounds.inflate(3.0)).forEach {
            val id = BuiltInRegistries.ENTITY_TYPE.getKey(it.type).path
            if (id in SUPPRESSED || tier == DungeonTier.MOON && id == "evolved_creeper") it.discard()
        }
    }

    override fun bossDefeated(boss: Boss, treasure: ItemStack) {
        if (boss.uuid != bossId) return
        val world = level
        val waiting = chestPos?.let { world?.hasChunkAt(it) == false } == true
        val chest = chestPos?.takeIf { world?.hasChunkAt(it) == true }?.let { world?.getBlockEntity(it) as? DungeonChestBlockEntity }
            ?.takeIf { it.tier == tier }
            ?: if (waiting) null else DungeonChestBlockEntity.findClosest(world, boss.position(), tier.number)
        if (chest != null) chest.receiveTreasure(treasure)
        else if (waiting) pendingTreasure = treasure.copy()
        bossId = null
        bossPos = null
        cooldownUntil = System.currentTimeMillis() + COOLDOWN_MILLIS
        setChanged()
    }

    override fun bossRemoved(boss: Boss) {
        if (boss.uuid != bossId) return
        bossId = null
        bossPos = null
        setChanged()
    }

    override fun saveAdditional(output: ValueOutput) {
        super.saveAdditional(output)
        output.putDouble("RoomMinX", roomBounds.minX)
        output.putDouble("RoomMinY", roomBounds.minY)
        output.putDouble("RoomMinZ", roomBounds.minZ)
        output.putDouble("RoomMaxX", roomBounds.maxX)
        output.putDouble("RoomMaxY", roomBounds.maxY)
        output.putDouble("RoomMaxZ", roomBounds.maxZ)
        chestPos?.let { output.putLong("Chest", it.asLong()) }
        output.storeNullable("Boss", UUIDUtil.CODEC, bossId)
        bossPos?.let { output.putLong("BossPos", it.asLong()) }
        output.putLong("CooldownUntil", cooldownUntil)
        output.putBoolean("LastOccupied", lastOccupied)
        output.storeNullable("PendingTreasure", ItemStack.CODEC, pendingTreasure)
    }

    override fun loadAdditional(input: ValueInput) {
        super.loadAdditional(input)
        roomBounds = room(input)
        chestPos = input.getLong("Chest").map(BlockPos::of).orElse(null)
        bossId = input.read("Boss", UUIDUtil.CODEC).orElse(null)
        bossPos = input.getLong("BossPos").map(BlockPos::of).orElse(null)
        cooldownUntil = input.getLongOr("CooldownUntil", 0)
        lastOccupied = input.getBooleanOr("LastOccupied", false)
        pendingTreasure = input.read("PendingTreasure", ItemStack.CODEC).orElse(null)
    }

    private fun room(input: ValueInput): AABB {
        val minX = input.read("RoomMinX", Codec.DOUBLE).orElse(null) ?: return tier.defaultRoom(worldPosition)
        return AABB(minX, input.getDoubleOr("RoomMinY", 0.0), input.getDoubleOr("RoomMinZ", 0.0),
            input.getDoubleOr("RoomMaxX", 0.0), input.getDoubleOr("RoomMaxY", 0.0), input.getDoubleOr("RoomMaxZ", 0.0))
    }

    companion object {
        const val COOLDOWN_MILLIS = 900000L
        private const val SUPPRESS_INTERVAL = 10L
        private val SUPPRESSED = setOf("evolved_skeleton", "evolved_zombie", "evolved_spider")
    }
}
