package host.bisquit.foundation.world.travel

import com.mojang.serialization.Codec
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.Feature
import host.bisquit.foundation.world.travel.client.TravelClient
import host.bisquit.foundation.world.travel.test.TravelGameTests
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.resources.ResourceKey
import net.minecraft.world.SimpleContainer
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.MobCategory
import net.minecraft.world.inventory.SimpleContainerData
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.entity.BlockEntityType
import net.neoforged.bus.api.EventPriority
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.attachment.AttachmentType
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension
import net.neoforged.neoforge.registries.DeferredRegister
import net.neoforged.neoforge.registries.NeoForgeRegistries

/**
 * Getting from one world to another: the celestial map opens when a rocket leaves the atmosphere, and the chosen
 * body receives the player in its arrival vehicle with their rocket handed back. See [Journeys] for the pipeline.
 */
object Travel : Feature {
    private val entities = DeferredRegister.create(Registries.ENTITY_TYPE, Foundation.ID)
    private val blockEntities = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Foundation.ID)
    private val menus = DeferredRegister.create(Registries.MENU, Foundation.ID)
    private val attachments = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Foundation.ID)

    val lander = vehicle("lander", 2.2f, 3.5f, ::Lander)
    val landingBalloons = vehicle("landing_balloons", 2f, 2f, ::LandingBalloons)
    val entryPod = vehicle("entry_pod", 1.5f, 3f, ::EntryPod)
    val venusEntryPod = vehicle("venus_entry_pod", 1.5f, 3f, ::EntryPod)
    val parachest = entities.register("parachest") { ->
        EntityType.Builder.of(::Parachest, MobCategory.MISC).sized(1f, 1f).clientTrackingRange(8).updateInterval(1).build("${Foundation.ID}:parachest")
    }
    @Suppress("TYPE_MISMATCH_BASED_ON_JAVA_ANNOTATIONS")
    val parachestBlock = blockEntities.register("parachest") { ->
        BlockEntityType.Builder.of(::ParachestBlockEntity, BuiltInRegistries.BLOCK.getValue(Foundation.id("parachest"))).build(null)
    }
    val cargoMenu = menus.register("cargo") { ->
        IMenuTypeExtension.create { id, inventory, buffer -> CargoMenu(id, inventory, SimpleContainer(buffer.readVarInt()), SimpleContainerData(1)) { true } }
    }

    /** Whether a player hangs under their parachute, synced to everyone who sees them. */
    val parachute = attachments.register("parachute") { ->
        AttachmentType.builder { -> false }.serialize(Codec.BOOL).sync(ByteBufCodecs.BOOL).build()
    }

    /** Where a player respawns after dying in each space dimension. */
    val spawnPoints = attachments.register("space_spawn_points") { ->
        AttachmentType.builder { -> mapOf<ResourceKey<Level>, BlockPos>() }
            .serialize(Codec.unboundedMap(ResourceKey.codec(Registries.DIMENSION), BlockPos.CODEC)).copyOnDeath().build()
    }
    val bedSpawns = attachments.register("space_bed_spawns") { ->
        AttachmentType.builder { -> setOf<ResourceKey<Level>>() }
            .serialize(ResourceKey.codec(Registries.DIMENSION).listOf().xmap({ it.toSet() }, { it.toList() })).copyOnDeath().build()
    }
    val bedWarning = attachments.register("space_bed_warning") { ->
        AttachmentType.builder { -> false }.serialize(Codec.BOOL).copyOnDeath().build()
    }
    val justLanded = attachments.register("just_landed") { -> AttachmentType.builder { -> false }.build() }

    private fun <T : ArrivalVehicle> vehicle(name: String, width: Float, height: Float, factory: EntityType.EntityFactory<T>) =
        entities.register(name) { ->
            EntityType.Builder.of(factory, MobCategory.MISC).sized(width, height).fireImmune()
                .clientTrackingRange(16).updateInterval(1).build("${Foundation.ID}:$name")
        }

    override fun register(modBus: IEventBus) {
        entities.register(modBus)
        blockEntities.register(modBus)
        menus.register(modBus)
        attachments.register(modBus)
        modBus.addListener(TravelNetwork::register)
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, Journeys::onLeftAtmosphere)
        NeoForge.EVENT_BUS.addListener(Journeys::onDestinationChosen)
        NeoForge.EVENT_BUS.addListener(Journeys::onPlayerTick)
        NeoForge.EVENT_BUS.addListener(Parachutes::tick)
        NeoForge.EVENT_BUS.addListener(Journeys::onMount)
        NeoForge.EVENT_BUS.addListener(Respawns::onSetSpawn)
        NeoForge.EVENT_BUS.addListener(Respawns::onRespawn)
        NeoForge.EVENT_BUS.addListener(Respawns::onBedUse)
        NeoForge.EVENT_BUS.addListener(Respawns::onSleep)
        NeoForge.EVENT_BUS.addListener(Respawns::onPlayerTick)
        if (FMLEnvironment.getDist().isClient) TravelClient.register(modBus)
    }

    override val gameTests = listOf(TravelGameTests::class.java)
}
