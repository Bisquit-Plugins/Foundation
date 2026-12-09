package host.bisquit.foundation.gadget

import com.mojang.serialization.Codec
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.Feature
import host.bisquit.foundation.core.datagen.ExtraTags
import host.bisquit.foundation.gadget.client.GadgetClient
import host.bisquit.foundation.gadget.test.GadgetGameTests
import net.minecraft.core.dispenser.ProjectileDispenseBehavior
import net.minecraft.core.registries.Registries
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.world.entity.MobCategory
import net.minecraft.world.level.block.DispenserBlock
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.registries.DeferredRegister
import net.neoforged.neoforge.registries.NeoForgeRegistries

object GadgetFeature : Feature {
    private val entities = DeferredRegister.createEntities(Foundation.ID)
    private val components = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Foundation.ID)
    private val serializers = DeferredRegister.create(NeoForgeRegistries.Keys.ENTITY_DATA_SERIALIZERS, Foundation.ID)
    private const val TRACKING_RANGE = (150 + 15) / 16

    val flag = entities.registerEntityType("flag", ::Flag, MobCategory.MISC) {
        it.sized(0.4f, 3f).clientTrackingRange(TRACKING_RANGE).updateInterval(5)
    }
    val hangingSchematic = entities.registerEntityType("hanging_schematic", ::HangingSchematic, MobCategory.MISC) {
        it.sized(0.5f, 0.5f).clientTrackingRange(TRACKING_RANGE).updateInterval(5).setShouldReceiveVelocityUpdates(false)
    }
    val meteorChunk = entities.registerEntityType("meteor_chunk", ::MeteorChunk, MobCategory.MISC) {
        it.sized(0.25f, 0.25f).clientTrackingRange(TRACKING_RANGE).updateInterval(5)
    }
    val grapple = entities.registerEntityType("grapple", ::Grapple, MobCategory.MISC) {
        it.sized(0.75f, 0.75f).clientTrackingRange(TRACKING_RANGE).updateInterval(1)
    }
    val smallAsteroid = entities.registerEntityType("small_asteroid", ::SmallAsteroid, MobCategory.MISC) {
        it.sized(1f, 1f).fireImmune().noSave().clientTrackingRange(TRACKING_RANGE).updateInterval(3)
    }

    /** The game time at which a hot meteor chunk in an inventory turns cold. */
    val coolsAt = components.registerComponentType<Long>("meteor_cools_at") {
        it.persistent(Codec.LONG).networkSynchronized(ByteBufCodecs.VAR_LONG)
    }

    override fun register(modBus: IEventBus) {
        entities.register(modBus)
        components.register(modBus)
        serializers.register("flag_design") { -> FlagDesign.SERIALIZER }
        serializers.register(modBus)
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
        if (FMLEnvironment.getDist().isClient) GadgetClient.register(modBus)
    }

    override val gameTests = listOf(GadgetGameTests::class.java)
}
