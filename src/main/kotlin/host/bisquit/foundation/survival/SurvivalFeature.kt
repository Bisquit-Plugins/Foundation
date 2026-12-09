package host.bisquit.foundation.survival

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.core.Feature
import host.bisquit.foundation.oxygen.Breathability
import host.bisquit.foundation.oxygen.environment
import host.bisquit.foundation.space.Environment
import host.bisquit.foundation.survival.client.SurvivalHud
import host.bisquit.foundation.survival.test.SurvivalGameTests
import com.mojang.serialization.Codec
import net.minecraft.core.component.DataComponentType
import net.minecraft.core.registries.Registries
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.effect.MobEffect
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.Level
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.attachment.AttachmentType
import net.neoforged.neoforge.attachment.AttachmentSyncHandler
import net.neoforged.neoforge.attachment.IAttachmentHolder
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.tick.EntityTickEvent
import net.neoforged.neoforge.event.tick.LevelTickEvent
import net.neoforged.neoforge.event.tick.PlayerTickEvent
import net.neoforged.neoforge.registries.DeferredRegister
import net.neoforged.neoforge.registries.NeoForgeRegistries
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent

object SurvivalFeature : Feature {
    const val SHIELD_SECONDS = 600

    private val attachments = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Foundation.ID)
    private val effects = DeferredRegister.create(Registries.MOB_EFFECT, Foundation.ID)
    private val components = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Foundation.ID)

    val state = attachments.register("survival") { ->
        AttachmentType.builder { -> SurvivalState() }
            .serialize(SurvivalState.CODEC)
            .sync(SurvivalHudSync)
            .build()
    }

    val radiation = effects.register<MobEffect>("radiation") { -> HazardEffect(0xBB4D1E, HazardDamage.SOLAR,
        20) { 3f * AdminConfig.radiationDamageMultiplier.get().toFloat() } }
    val overheat = effects.register<MobEffect>("overheat") { -> HazardEffect(0x965000, HazardDamage.HEAT, 20) { 0.2f * it } }
    val hypothermia = effects.register<MobEffect>("hypothermia") { -> HazardEffect(0x1E90FF, HazardDamage.COLD, 15) { 0.2f * it } }

    /** Seconds of corrosion a temporary shield controller has left; [SHIELD_SECONDS] when absent. */
    val shieldTime = components.registerComponentType("shield_time") { builder: DataComponentType.Builder<Int> ->
        builder.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT)
    }

    override fun register(modBus: IEventBus) {
        attachments.register(modBus)
        effects.register(modBus)
        components.register(modBus)
        PlantFoodRules.register()
        modBus.addListener { event: RegisterDataMapTypesEvent -> event.register(Protection.THERMAL_PADDING) }
        NeoForge.EVENT_BUS.addListener { event: PlayerTickEvent.Post ->
            val player = event.entity
            if (!player.level().isClientSide && player.isAlive) tick(player, player.level().environment)
        }
        NeoForge.EVENT_BUS.addListener { event: LevelTickEvent.Post ->
            (event.level as? ServerLevel)?.let { PlantFoodRules.tickPlants(it, it.environment) }
        }
        NeoForge.EVENT_BUS.addListener { event: EntityTickEvent.Post ->
            val entity = event.entity
            if (entity is LivingEntity && OxygenRules.mobMayChoke(entity) && !entity.level().isClientSide && entity.isAlive) {
                OxygenRules.tickMob(entity, entity.level().environment)
            }
        }
        if (FMLEnvironment.getDist().isClient) SurvivalHud.register(modBus)
    }

    /**
     * Runs one tick of every survival rule for a player in [environment]. Outside space, air only matters on the
     * Nether-style dimensions' tank recharge ticks. A change to the server-only suffocation counters is written in place,
     * since a new attachment value would send a packet every tick.
     */
    fun tick(player: Player, environment: Environment?) {
        val before = player.getData(state)
        val level = player.level()
        val air = if (environment != null || level.dimension() != Level.OVERWORLD && player.tickCount % OxygenRules.RECHARGE_INTERVAL == 0)
            Breathability.sourcedAir(level, headBounds(player)) else before.air
        var after = ThermalRules.tick(player, environment, air, before.copy(air = air))
        after = OxygenRules.tick(player, environment, air, after)
        CorrosionRules.tick(player, environment)
        after = RadiationRules.tick(player, environment, after)
        PressureRules.tick(player, environment)
        if (after.hudState() == before.hudState()) {
            before.nextSuffocation = after.nextSuffocation
            before.suffocationHits = after.suffocationHits
        } else {
            after.lastSyncedHud = before.lastSyncedHud
            player.setData(state, after)
        }
    }

    override val gameTests = listOf(SurvivalGameTests::class.java)
}

/**
 * Suffocation counters remain server state; the HUD only receives changes it displays. NeoForge sends a packet for
 * every change of the attachment, so an unchanged HUD is sent as a single false.
 */
internal object SurvivalHudSync : AttachmentSyncHandler<SurvivalState> {
    override fun sendToPlayer(holder: IAttachmentHolder, player: ServerPlayer) = holder === player

    override fun write(buffer: RegistryFriendlyByteBuf, attachment: SurvivalState, initialSync: Boolean) {
        val hud = attachment.hudState()
        val changed = initialSync || attachment.lastSyncedHud != hud
        buffer.writeBoolean(changed)
        if (!changed) return
        SurvivalState.STREAM_CODEC.encode(buffer, hud)
        attachment.lastSyncedHud = hud
    }

    override fun read(holder: IAttachmentHolder, buffer: RegistryFriendlyByteBuf, previousValue: SurvivalState?) =
        if (buffer.readBoolean()) SurvivalState.STREAM_CODEC.decode(buffer) else previousValue ?: SurvivalState()
}
