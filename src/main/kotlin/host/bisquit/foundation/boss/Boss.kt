package host.bisquit.foundation.boss

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.registry.ModSounds
import host.bisquit.foundation.dungeon.DungeonChestBlockEntity
import host.bisquit.foundation.mob.Breathless
import net.minecraft.core.BlockPos
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerBossEvent
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvent
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.tags.EnchantmentTags
import net.minecraft.world.BossEvent
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.ExperienceOrb
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.ai.attributes.Attributes
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.entity.monster.Monster
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.enchantment.EnchantmentHelper
import net.minecraft.world.item.enchantment.Enchantments
import net.minecraft.world.level.GameRules
import net.minecraft.world.level.Level
import net.minecraft.world.level.storage.loot.LootParams
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets
import net.minecraft.world.level.storage.loot.parameters.LootContextParams
import net.minecraft.world.phys.Vec3
import java.util.Optional

abstract class Boss(
    type: EntityType<out Boss>,
    level: Level,
    val chestTier: Int,
    private val keyId: String,
    color: BossEvent.BossBarColor,
) : Monster(type, level), Breathless {
    override val canBreatheWithoutOxygen = true
    val bossEvent = ServerBossEvent(displayName ?: name, color, BossEvent.BossBarOverlay.PROGRESS)
    var spawnerPos: BlockPos? = null
        private set
    val spawner: BossSpawner? get() = spawnerPos?.takeIf { level().hasChunkAt(it) }?.let { level().getBlockEntity(it) as? BossSpawner }
    private var roomOccupied = false
    private var defeated = false
    private var deathSource: DamageSource? = null
    protected var lootLevel = 0
        private set
    protected var killedByPlayer = false
        private set

    init {
        setPersistenceRequired()
        xpReward = 0
    }

    fun linkSpawner(pos: BlockPos) {
        spawnerPos = pos.immutable()
    }

    override fun tick() {
        super.tick()
        if (!level().isClientSide) {
            bossEvent.progress = (health / maxHealth).coerceIn(0f, 1f)
            bossEvent.name = displayName ?: name
            val room = spawner?.roomBounds ?: return
            val occupied = level().getEntitiesOfClass(Player::class.java, room) { !it.isSpectator }.isNotEmpty()
            if (isAlive && roomOccupied && !occupied) {
                abandonRoom()
            }
            roomOccupied = occupied
        }
    }

    fun abandonRoom() {
        spawner?.roomBounds?.inflate(11.0)?.let { bounds ->
            level().getEntitiesOfClass(Player::class.java, bounds).forEach {
                it.sendSystemMessage(Component.translatable("boss.foundation.room_abandoned"))
            }
        }
        discard()
    }

    override fun removeWhenFarAway(distance: Double) = false
    override fun kill() {
        health = 0f
        die(damageSources().genericKill())
    }
    override fun isPushable() = false
    override fun knockback(strength: Double, x: Double, z: Double) {}

    override fun spawnAtLocation(stack: ItemStack, offset: Float): ItemEntity? =
        super.spawnAtLocation(stack, offset)?.also { it.deltaMovement = Vec3(0.0, -2.0, 0.0) }

    protected fun broadcastBossSound(sound: SoundEvent, pitch: Float) {
        val server = level() as? ServerLevel ?: return
        server.getPlayers { it.distanceToSqr(this) <= 1600 }.forEach {
            it.playNotifySound(sound, SoundSource.HOSTILE, 10f, pitch)
        }
    }

    override fun startSeenByPlayer(player: ServerPlayer) {
        super.startSeenByPlayer(player)
        bossEvent.addPlayer(player)
    }

    override fun stopSeenByPlayer(player: ServerPlayer) {
        super.stopSeenByPlayer(player)
        bossEvent.removePlayer(player)
    }

    override fun dropAllDeathLoot(level: ServerLevel, source: DamageSource) {
        deathSource = source
        killedByPlayer = lastHurtByPlayerTime > 0
        val attacker = source.entity as? LivingEntity
        lootLevel = if (attacker != null) EnchantmentHelper.getEnchantmentLevel(
            registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.LOOTING), attacker,
        ) else 0
        if (level.gameRules.getBoolean(GameRules.RULE_DOMOBLOOT)) dropExtraLoot(level, source)
    }

    override fun tickDeath() {
        if (deathTime >= 199 && spawnerPos?.let { !level().hasChunkAt(it) } == true) return
        deathTime++
        val server = level() as? ServerLevel ?: return
        if (deathTime == deathSoundTick()) broadcastBossSound(ModSounds.ENTITY_BOSSDEATH.get(), deathSoundPitch())
        if (deathTime in 180..200) {
            server.sendParticles(ParticleTypes.EXPLOSION_EMITTER,
                x + (random.nextFloat() - 0.5f) * bbWidth, y + 2 + (random.nextFloat() - 0.5f) * bbHeight / 2,
                z + (random.nextFloat() - 0.5f) * bbWidth, 1, 0.0, 0.0, 0.0, 0.0)
            if (deathTime % 5 == 0) broadcastBossSound(SoundEvents.GENERIC_EXPLODE.value(), 0.7f)
        }
        if (deathTime > 150 && deathTime % 5 == 0) ExperienceOrb.award(server, position(), 30)
        if (deathTime == 200 && !defeated) {
            ExperienceOrb.award(server, position(), 20)
            val treasure = guaranteedLoot(server)
            spawnAtLocation(ItemStack(BuiltInRegistries.ITEM.getValue(Foundation.id(keyId))), 0.5f)
            val linked = spawner
            defeated = true
            if (linked != null) linked.bossDefeated(this, treasure)
            else DungeonChestBlockEntity.findClosest(level(), position(), chestTier)?.receiveTreasure(treasure)
            remove(RemovalReason.KILLED)
        }
    }

    /** The entity table contains the uniformly chosen dungeon treasure; the key is always dropped. */
    private fun guaranteedLoot(server: ServerLevel): ItemStack {
        val source = deathSource ?: damageSources().generic()
        val params = LootParams.Builder(server)
            .withParameter(LootContextParams.THIS_ENTITY, this)
            .withParameter(LootContextParams.ORIGIN, position())
            .withParameter(LootContextParams.DAMAGE_SOURCE, source)
            .withOptionalParameter(LootContextParams.ATTACKING_ENTITY, source.entity)
            .withOptionalParameter(LootContextParams.DIRECT_ATTACKING_ENTITY, source.directEntity)
            .create(LootContextParamSets.ENTITY)
        return server.server.reloadableRegistries().getLootTable(lootTable).getRandomItems(params, random)
            .firstOrNull() ?: ItemStack.EMPTY
    }

    protected open fun dropExtraLoot(level: ServerLevel, source: DamageSource) {}
    protected open fun deathSoundTick() = 100
    protected open fun deathSoundPitch() = 1.5f

    protected fun dropBow(level: ServerLevel) {
        if (random.nextInt(200) - lootLevel >= 5) return
        val bow = ItemStack(Items.BOW)
        val drop = if (lootLevel > 0) EnchantmentHelper.enchantItem(random, bow, 5, level.registryAccess(),
            Optional.of(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(EnchantmentTags.IN_ENCHANTING_TABLE))) else bow
        spawnAtLocation(drop)
    }

    override fun remove(reason: Entity.RemovalReason) {
        if (!level().isClientSide && !isRemoved && reason.shouldDestroy() && !defeated) spawner?.bossRemoved(this)
        bossEvent.removeAllPlayers()
        super.remove(reason)
    }

    override fun addAdditionalSaveData(tag: CompoundTag) {
        super.addAdditionalSaveData(tag)
        spawnerPos?.let { tag.putLong("BossSpawner", it.asLong()) }
        tag.putInt("BossDeathTime", deathTime)
        tag.putBoolean("BossDefeated", defeated)
        tag.putBoolean("RoomOccupied", roomOccupied)
        tag.putInt("LootLevel", lootLevel)
        tag.putBoolean("KilledByPlayer", killedByPlayer)
    }

    override fun readAdditionalSaveData(tag: CompoundTag) {
        super.readAdditionalSaveData(tag)
        spawnerPos = if (tag.contains("BossSpawner")) BlockPos.of(tag.getLong("BossSpawner")) else null
        deathTime = tag.getInt("BossDeathTime")
        defeated = tag.getBoolean("BossDefeated")
        roomOccupied = tag.getBoolean("RoomOccupied")
        lootLevel = tag.getInt("LootLevel")
        killedByPlayer = tag.getBoolean("KilledByPlayer")
    }

    companion object {
        fun attributes(health: Double, speed: Double) = createMonsterAttributes()
            .add(Attributes.MAX_HEALTH, health).add(Attributes.MOVEMENT_SPEED, speed)
    }
}
