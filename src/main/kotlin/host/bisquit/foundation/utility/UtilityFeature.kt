package host.bisquit.foundation.utility

import com.mojang.serialization.Codec
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.Feature
import host.bisquit.foundation.utility.client.UtilityClient
import host.bisquit.foundation.utility.test.UtilityGameTests
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.world.level.Level
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.attachment.AttachmentType
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent
import net.neoforged.neoforge.event.level.LevelEvent
import net.neoforged.neoforge.registries.DeferredRegister
import net.neoforged.neoforge.registries.NeoForgeRegistries

object UtilityFeature : Feature {
    private val attachments = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Foundation.ID)
    val cryoCooldown = attachments.register("cryogenic_cooldown") { ->
        AttachmentType.builder { -> 0 }.serialize(Codec.INT.fieldOf("ticks")).copyOnDeath().build()
    }

    /** The lighting panel color a player last painted, synced to that player for the tint of their panels. */
    val panelColor = attachments.register("lighting_panel_color") { ->
        AttachmentType.builder { -> 0xF0F0E0 }.serialize(Codec.INT.fieldOf("color")).copyOnDeath()
            .sync({ holder, player -> holder === player }, ByteBufCodecs.INT).build()
    }

    override fun register(modBus: IEventBus) {
        UtilityRegistries.entities.register(modBus)
        UtilityRegistries.menus.register(modBus)
        attachments.register(modBus)
        UtilityMachines.register(modBus)
        modBus.addListener { event: RegisterCapabilitiesEvent ->
            event.registerBlockEntity(Capabilities.Item.BLOCK, UtilityRegistries.CRAFTING_TABLE.get()) { table, _ -> table.automation }
            UtilityMachines.registerCapabilities(event)
        }
        modBus.addListener(UtilityNetwork::register)
        modBus.addListener { event: BuildCreativeModeTabContentsEvent ->
            if (event.tabKey.identifier() == Foundation.id("machines")) event.accept(EmergencyPostBlock.filledStack())
        }
        NeoForge.EVENT_BUS.addListener(CryogenicSleep::onTick)
        NeoForge.EVENT_BUS.addListener(CryogenicSleep::onContinue)
        NeoForge.EVENT_BUS.addListener(CryogenicSleep::onWake)
        NeoForge.EVENT_BUS.addListener { event: LevelEvent.Unload -> (event.level as? Level)?.let(PainterBlockEntity::unload) }
        NeoForge.EVENT_BUS.addListener(TelemetryLinks::onEntityClick)
        NeoForge.EVENT_BUS.addListener(TelemetryLinks::onGearChanged)
        if (FMLEnvironment.getDist().isClient) UtilityClient.register(modBus)
    }

    override val gameTests = listOf(UtilityGameTests::class.java)
}
