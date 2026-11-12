package host.bisquit.space.rocket

import host.bisquit.space.BisquitSpace
import host.bisquit.space.core.Feature
import host.bisquit.space.rocket.client.RocketClient
import host.bisquit.space.rocket.test.RocketGameTests
import net.minecraft.core.particles.SimpleParticleType
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.network.codec.ByteBufCodecs
import com.mojang.serialization.Codec
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.MobCategory
import net.minecraft.world.level.block.entity.BlockEntityType
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension
import net.neoforged.neoforge.event.entity.EntityMountEvent
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent
import net.neoforged.neoforge.registries.DeferredRegister

/** Crewed rockets of all six tiers and the landing pads they launch from. */
object RocketFeature : Feature {
    private val entities = DeferredRegister.create(Registries.ENTITY_TYPE, BisquitSpace.ID)
    private val blockEntities = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, BisquitSpace.ID)
    private val menus = DeferredRegister.create(Registries.MENU, BisquitSpace.ID)
    private val components = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, BisquitSpace.ID)
    private val particles = DeferredRegister.create(Registries.PARTICLE_TYPE, BisquitSpace.ID)

    val rocket = entities.register("rocket") { ->
        EntityType.Builder.of(::RocketEntity, MobCategory.MISC).sized(1.2f, 3.5f).fireImmune()
            .clientTrackingRange(16).updateInterval(1).build("bisquitspace:rocket")
    }
    val landingPad = blockEntities.register("landing_pad") { ->
        BlockEntityType.Builder.of(::LandingPadBlockEntity, *PadKind.entries.map { it.full }.toTypedArray()).build(null)
    }
    val menu = menus.register("rocket") { ->
        IMenuTypeExtension.create { id, inventory, buffer ->
            RocketMenu(id, inventory, requireNotNull(inventory.player.level().getEntity(buffer.readVarInt()) as? RocketEntity))
        }
    }

    /** Rocket fuel in mB carried by a rocket item. */
    val fuel = components.registerComponentType("rocket_fuel") { it.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT) }
    val engine = components.registerComponentType("rocket_engine") { it.persistent(RocketEngine.CODEC).networkSynchronized(RocketEngine.STREAM_CODEC) }

    val launchFlame = particle("launch_flame")
    val launchFlameIdle = particle("launch_flame_idle")
    val blueFlame = particle("blue_flame")
    val launchSmoke = particle("launch_smoke")
    val launchSmokeIdle = particle("launch_smoke_idle")
    val launchSmokeLarge = particle("launch_smoke_large")
    val launchSmokeLargeIdle = particle("launch_smoke_large_idle")
    val landerFlame = particle("lander_flame")

    private fun particle(name: String) = particles.register(name) { -> SimpleParticleType(true) }

    val particleNames get() = particles.entries.map { it.id.path }

    override fun register(modBus: IEventBus) {
        entities.register(modBus)
        blockEntities.register(modBus)
        menus.register(modBus)
        components.register(modBus)
        particles.register(modBus)
        modBus.addListener(RocketNetwork::register)
        modBus.addListener(::registerCapabilities)
        modBus.addListener(RocketData::gather)
        NeoForge.EVENT_BUS.addListener(::keepRiders)
        NeoForge.EVENT_BUS.addListener(::protectRiders)
        if (FMLEnvironment.dist.isClient) RocketClient.register(modBus)
    }

    /** The full pad and its parts hand the docked rocket's fuel tank to whatever fills them. */
    private fun registerCapabilities(event: RegisterCapabilitiesEvent) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, landingPad.get()) { pad, _ -> pad.fuel }
        val parts = listOf("multiblock_part", "advanced_landing_pad_part").map { BuiltInRegistries.BLOCK.get(BisquitSpace.id(it)) }
        event.registerBlock(Capabilities.FluidHandler.BLOCK, { level, pos, state, _, _ ->
            PadKind.entries.firstOrNull { it.isPart(state) }?.centerOf(level, pos)?.let { (level.getBlockEntity(it) as? LandingPadBlockEntity)?.fuel }
        }, *parts.toTypedArray())
    }

    /** No stepping out of a rocket in flight. */
    private fun keepRiders(event: EntityMountEvent) {
        val rocket = event.entityBeingMounted as? RocketEntity ?: return
        if (event.isDismounting && rocket.isAlive && rocket.launched && event.entityMounting.isShiftKeyDown) event.isCanceled = true
    }

    private fun protectRiders(event: LivingIncomingDamageEvent) {
        val rocket = event.entity.vehicle as? RocketEntity ?: return
        if (rocket.phase == RocketEntity.Phase.EXITED) event.isCanceled = true
    }

    override val gameTests = listOf(RocketGameTests::class.java)
}
