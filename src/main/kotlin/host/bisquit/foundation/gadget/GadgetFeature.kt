package host.bisquit.foundation.gadget

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.Feature
import host.bisquit.foundation.core.datagen.ExtraTags
import host.bisquit.foundation.gadget.client.GadgetClient
import host.bisquit.foundation.gadget.test.GadgetGameTests
import net.minecraft.core.dispenser.ProjectileDispenseBehavior
import com.mojang.serialization.Codec
import net.minecraft.core.registries.Registries
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.MobCategory
import net.minecraft.world.level.block.DispenserBlock
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.registries.DeferredRegister

object GadgetFeature : Feature {
    private val entities = DeferredRegister.create(Registries.ENTITY_TYPE, Foundation.ID)
    val flag = entities.register("flag") { ->
        EntityType.Builder.of(::Flag, MobCategory.MISC).sized(0.4f, 3f)
            .clientTrackingRange((150 + 15) / 16).updateInterval(5).build("foundation:flag")
    }
    val hangingSchematic = entities.register("hanging_schematic") { ->
        EntityType.Builder.of(::HangingSchematic, MobCategory.MISC).sized(0.5f, 0.5f)
            .clientTrackingRange((150 + 15) / 16).updateInterval(5).setShouldReceiveVelocityUpdates(false)
            .build("foundation:hanging_schematic")
    }
    val meteorChunk = entities.register("meteor_chunk") { ->
        EntityType.Builder.of(::MeteorChunk, MobCategory.MISC).sized(0.25f, 0.25f)
            .clientTrackingRange((150 + 15) / 16).updateInterval(5).build("foundation:meteor_chunk")
    }
    val grapple = entities.register("grapple") { ->
        EntityType.Builder.of(::Grapple, MobCategory.MISC).sized(0.75f, 0.75f)
            .clientTrackingRange((150 + 15) / 16).updateInterval(1).build("foundation:grapple")
    }
    val smallAsteroid = entities.register("small_asteroid") { ->
        EntityType.Builder.of(::SmallAsteroid, MobCategory.MISC).sized(1f, 1f).fireImmune().noSave()
            .clientTrackingRange((150 + 15) / 16).updateInterval(3).build("foundation:small_asteroid")
    }

    private val components = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Foundation.ID)

    /** The game time at which a hot meteor chunk in an inventory turns cold. */
    val meteorCoolsAt = components.registerComponentType<Long>("meteor_cools_at") {
        it.persistent(Codec.LONG).networkSynchronized(ByteBufCodecs.VAR_LONG)
    }

    override fun register(modBus: IEventBus) {
        entities.register(modBus)
        components.register(modBus)
        ExtraTags.item(Schematics.HANGABLE, *Schematics.items.keys.toTypedArray())
        NeoForge.EVENT_BUS.addListener(Schematics::onUse)
        NeoForge.EVENT_BUS.addListener(AsteroidSpawning::onTick)
        modBus.addListener { event: FMLCommonSetupEvent ->
            event.enqueueWork {
                for (id in listOf("meteor_chunk", "hot_meteor_chunk")) {
                    val item = gadgetItem(id)
                    DispenserBlock.registerBehavior(item, ProjectileDispenseBehavior(item))
                }
            }
        }
        if (FMLEnvironment.dist.isClient) GadgetClient.register(modBus)
    }

    override val gameTests = listOf(GadgetGameTests::class.java)
}
