package host.bisquit.foundation.world.physics

import com.mojang.serialization.Codec
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.Feature
import host.bisquit.foundation.world.physics.test.GravityGameTests
import net.minecraft.network.codec.ByteBufCodecs
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.attachment.AttachmentType
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.registries.DeferredRegister
import net.neoforged.neoforge.registries.NeoForgeRegistries

/** Applying a body's gravity and other physical properties to entities in its dimension. */
object Physics : Feature {
    private val attachments = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Foundation.ID)

    /** Whether a player keeps Overworld gravity on every body, set with `/gravity earth`; synced so their client stops drifting. */
    val earthGravity = attachments.register("earth_gravity") { ->
        AttachmentType.builder { -> false }.serialize(Codec.BOOL.fieldOf("earth_gravity")).sync(ByteBufCodecs.BOOL).copyOnDeath().build()
    }

    override fun register(modBus: IEventBus) {
        attachments.register(modBus)
        NeoForge.EVENT_BUS.addListener(GravityEvents::onJoin)
        NeoForge.EVENT_BUS.addListener(GravityEvents::onDimensionChange)
        NeoForge.EVENT_BUS.addListener(GravityEvents::onTick)
        NeoForge.EVENT_BUS.addListener(GravityEvents::onFall)
        NeoForge.EVENT_BUS.addListener(GravityCommand::register)
    }

    override val gameTests = listOf(GravityGameTests::class.java)
}
