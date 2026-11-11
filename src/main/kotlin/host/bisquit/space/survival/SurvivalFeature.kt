package host.bisquit.space.survival

import host.bisquit.space.admin.AdminConfig
import com.mojang.serialization.Codec
import host.bisquit.space.BisquitSpace
import host.bisquit.space.core.Feature
import host.bisquit.space.oxygen.Breathability
import host.bisquit.space.oxygen.environment
import host.bisquit.space.space.Environment
import host.bisquit.space.survival.client.SurvivalHud
import host.bisquit.space.survival.test.SurvivalGameTests
import net.minecraft.core.component.DataComponentType
import net.minecraft.core.registries.Registries
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.world.effect.MobEffect
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.attachment.AttachmentType
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.tick.EntityTickEvent
import net.neoforged.neoforge.event.tick.PlayerTickEvent
import net.neoforged.neoforge.registries.DeferredRegister
import net.neoforged.neoforge.registries.NeoForgeRegistries
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent

/** What a hostile environment does to players and mobs: suffocation, heat and cold, pressure, radiation, and the HUD for them. */
object SurvivalFeature : Feature {
    const val SHIELD_SECONDS = 600

    private val attachments = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, BisquitSpace.ID)
    private val effects = DeferredRegister.create(Registries.MOB_EFFECT, BisquitSpace.ID)
    private val components = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, BisquitSpace.ID)

    val state = attachments.register("survival") { ->
        AttachmentType.builder { -> SurvivalState() }
            .serialize(SurvivalState.CODEC)
            .sync({ holder, player -> holder === player }, SurvivalState.STREAM_CODEC)
            .build()
    }

    val radiation = effects.register<MobEffect>("radiation") { -> HazardEffect(0xBB4D1E, HazardDamage.SOLAR, 20) { 3f * AdminConfig.radiationDamageMultiplier.get().toFloat() } }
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
            if (!player.level().isClientSide && player.isAlive) {
                tick(player, player.level().environment)
                PlantFoodRules.tickPlants(player, player.level().environment)
            }
        }
        NeoForge.EVENT_BUS.addListener { event: EntityTickEvent.Post ->
            val entity = event.entity
            if (entity is LivingEntity && !entity.level().isClientSide && entity.isAlive) OxygenRules.tickMob(entity, entity.level().environment)
        }
        if (FMLEnvironment.dist.isClient) SurvivalHud.register(modBus)
    }

    /** Runs one tick of every survival rule for a player in [environment]. */
    fun tick(player: Player, environment: Environment?) {
        val before = player.getData(state)
        val air = Breathability.sourcedAir(player.level(), headBounds(player))
        var after = ThermalRules.tick(player, environment, air, before.copy(air = air))
        after = OxygenRules.tick(player, environment, air, after)
        CorrosionRules.tick(player, environment)
        after = RadiationRules.tick(player, environment, after)
        PressureRules.tick(player, environment)
        if (after != before) player.setData(state, after)
    }

    override val gameTests = listOf(SurvivalGameTests::class.java)
}
