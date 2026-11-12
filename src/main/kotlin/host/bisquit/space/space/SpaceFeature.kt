package host.bisquit.space.space

import com.mojang.serialization.Codec
import host.bisquit.space.BisquitSpace
import host.bisquit.space.core.Feature
import host.bisquit.space.space.test.SpaceGameTests
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.attachment.AttachmentType
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.registries.DataPackRegistryEvent
import net.neoforged.neoforge.registries.DeferredRegister
import net.neoforged.neoforge.registries.NeoForgeRegistries

object SpaceFeature : Feature {
    private val attachments = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, BisquitSpace.ID)
    val dayTime = attachments.register("day_time") { -> AttachmentType.builder { -> 0L }.serialize(Codec.LONG).build() }

    override fun register(modBus: IEventBus) {
        attachments.register(modBus)
        modBus.addListener { event: DataPackRegistryEvent.NewRegistry ->
            event.dataPackRegistry(CelestialBodies.REGISTRY, CelestialBody.CODEC, CelestialBody.CODEC)
        }
        NeoForge.EVENT_BUS.addListener(DayLength::tick)
        NeoForge.EVENT_BUS.addListener(DayLength::onSleepFinished)
    }

    override val gameTests = listOf(SpaceGameTests::class.java)
}
