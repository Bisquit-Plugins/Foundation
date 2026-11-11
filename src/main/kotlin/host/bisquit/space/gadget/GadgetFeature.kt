package host.bisquit.space.gadget

import host.bisquit.space.core.Feature
import host.bisquit.space.BisquitSpace
import host.bisquit.space.core.datagen.ExtraTags
import host.bisquit.space.gadget.client.GadgetClient
import host.bisquit.space.gadget.test.GadgetGameTests
import net.minecraft.core.registries.Registries
import net.minecraft.core.dispenser.ProjectileDispenseBehavior
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.MobCategory
import net.minecraft.world.level.block.DispenserBlock
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.registries.DeferredRegister

/** Small entities and the items that use them: flags, hanging schematics, the grapple, meteor chunks, small asteroids. */
object GadgetFeature : Feature {
    private val entities = DeferredRegister.create(Registries.ENTITY_TYPE, BisquitSpace.ID)
    val flag = entities.register("flag") { ->
        EntityType.Builder.of(::Flag, MobCategory.MISC).sized(0.4f, 3f)
            .clientTrackingRange((150 + 15) / 16).updateInterval(5).build("bisquitspace:flag")
    }
    val hangingSchematic = entities.register("hanging_schematic") { ->
        EntityType.Builder.of(::HangingSchematic, MobCategory.MISC).sized(0.5f, 0.5f)
            .clientTrackingRange((150 + 15) / 16).updateInterval(5).setShouldReceiveVelocityUpdates(false)
            .build("bisquitspace:hanging_schematic")
    }
    val meteorChunk = entities.register("meteor_chunk") { ->
        EntityType.Builder.of(::MeteorChunk, MobCategory.MISC).sized(0.25f, 0.25f)
            .clientTrackingRange((150 + 15) / 16).updateInterval(5).build("bisquitspace:meteor_chunk")
    }
    val grapple = entities.register("grapple") { ->
        EntityType.Builder.of(::Grapple, MobCategory.MISC).sized(0.75f, 0.75f)
            .clientTrackingRange((150 + 15) / 16).updateInterval(1).build("bisquitspace:grapple")
    }
    val smallAsteroid = entities.register("small_asteroid") { ->
        EntityType.Builder.of(::SmallAsteroid, MobCategory.MISC).sized(1f, 1f).fireImmune().noSave()
            .clientTrackingRange((150 + 15) / 16).updateInterval(3).build("bisquitspace:small_asteroid")
    }

    override fun register(modBus: IEventBus) {
        entities.register(modBus)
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
