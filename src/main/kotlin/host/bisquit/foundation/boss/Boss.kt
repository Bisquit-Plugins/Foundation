package host.bisquit.foundation.boss

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.registry.ModSounds
import host.bisquit.foundation.dungeon.DungeonChestBlockEntity
import host.bisquit.foundation.mob.Breathless
import net.minecraft.core.BlockPos
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.network.chat.Component
import net.minecraft.network.protocol.game.ClientboundSoundPacket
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
import net.minecraft.util.Mth
import net.minecraft.world.level.Level
import net.minecraft.world.level.gamerules.GameRules
import net.minecraft.world.level.storage.ValueInput
import net.minecraft.world.level.storage.ValueOutput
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
    val bossEvent = ServerBossEvent(Mth.createInsecureUUID(random), displayName ?: name, color, BossEvent.BossBarOverlay.PROGRESS)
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
    override fun kill(level: ServerLevel) {
        health = 0f
        die(damageSources().genericKill())
    }
    override fun isPushable() = false
    override fun knockback(power: Double, xd: Double, zd: Double, source: DamageSource, damage: Float, comesFromEffect: Boolean) {}

    override fun spawnAtLocation(level: ServerLevel, stack: ItemStack, offset: Vec3): ItemEntity? =
        super.spawnAtLocation(level, stack, offset)?.also { it.deltaMovement = Vec3(0.0, -2.0, 0.0) }

    /** Plays [sound] to each player within 40 blocks, at their own position, as 1.12's notify sounds did. */
    protected fun broadcastBossSound(sound: SoundEvent, pitch: Float) {
        val server = level() as? ServerLevel ?: return
        val holder = BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound)
        server.getPlayers { it.distanceToSqr(this) <= 1600 }.forEach {
            it.connection.send(ClientboundSoundPacket(holder, SoundSource.HOSTILE, it.x, it.y, it.z, 10f, pitch, random.nextLong()))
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
        killedByPlayer = lastHurtByPlayerMemoryTime > 0
        val attacker = source.entity as? LivingEntity
        lootLevel = if (attacker != null) EnchantmentHelper.getEnchantmentLevel(
            registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.LOOTING), attacker,
        ) else 0
        if (level.gameRules.get(GameRules.MOB_DROPS)) dropExtraLoot(level, source)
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
            spawnAtLocation(server, ItemStack(BuiltInRegistries.ITEM.getValue(Foundation.id(keyId))), 0.5f)
            val linked = spawner
            defeated = true
            if (linked != null) linked.bossDefeated(this, treasure)
            else DungeonChestBlockEntity.findClosest(level(), position(), chestTier)?.receiveTreasure(treasure)
            remove(RemovalReason.KILLED)
        }
    }

    /** The entity table contains the uniformly chosen dungeon treasure; the key is always dropped. */
    private fun guaranteedLoot(server: ServerLevel): ItemStack {
        val table = lootTable.orElse(null) ?: return ItemStack.EMPTY
        val source = deathSource ?: damageSources().generic()
        val params = LootParams.Builder(server)
            .withParameter(LootContextParams.THIS_ENTITY, this)
            .withParameter(LootContextParams.ORIGIN, position())
            .withParameter(LootContextParams.DAMAGE_SOURCE, source)
            .withOptionalParameter(LootContextParams.ATTACKING_ENTITY, source.entity)
            .withOptionalParameter(LootContextParams.DIRECT_ATTACKING_ENTITY, source.directEntity)
            .create(LootContextParamSets.ENTITY)
        return server.server.reloadableRegistries().getLootTable(table).getRandomItems(params, random)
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
        spawnAtLocation(level, drop)
    }

    override fun remove(reason: Entity.RemovalReason) {
        if (!level().isClientSide && !isRemoved && reason.shouldDestroy() && !defeated) spawner?.bossRemoved(this)
        bossEvent.removeAllPlayers()
        super.remove(reason)
    }

    override fun addAdditionalSaveData(output: ValueOutput) {
        super.addAdditionalSaveData(output)
        spawnerPos?.let { output.putLong("BossSpawner", it.asLong()) }
        output.putInt("BossDeathTime", deathTime)
        output.putBoolean("BossDefeated", defeated)
        output.putBoolean("RoomOccupied", roomOccupied)
        output.putInt("LootLevel", lootLevel)
        output.putBoolean("KilledByPlayer", killedByPlayer)
    }

    override fun readAdditionalSaveData(input: ValueInput) {
        super.readAdditionalSaveData(input)
        spawnerPos = input.getLong("BossSpawner").map(BlockPos::of).orElse(null)
        deathTime = input.getIntOr("BossDeathTime", 0)
        defeated = input.getBooleanOr("BossDefeated", false)
        roomOccupied = input.getBooleanOr("RoomOccupied", false)
        lootLevel = input.getIntOr("LootLevel", 0)
        killedByPlayer = input.getBooleanOr("KilledByPlayer", false)
    }

    companion object {
        /** A death sound nobody hears: its range is zero, for bosses whose death is heard later through the boss death sound. */
        val SILENT: SoundEvent = SoundEvent.createFixedRangeEvent(Foundation.id("silent"), 0f)

        fun attributes(health: Double, speed: Double) = createMonsterAttributes()
            .add(Attributes.MAX_HEALTH, health).add(Attributes.MOVEMENT_SPEED, speed)
    }
}
