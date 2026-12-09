package host.bisquit.foundation.player

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.Feature
import host.bisquit.foundation.player.client.GearClient
import host.bisquit.foundation.player.test.GearGameTests
import host.bisquit.foundation.player.test.GearRenderGameTests
import net.minecraft.core.registries.Registries
import net.minecraft.world.entity.player.Player
import net.minecraft.world.flag.FeatureFlags
import net.minecraft.world.inventory.MenuType
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.attachment.AttachmentType
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.registries.DeferredRegister
import net.neoforged.neoforge.registries.NeoForgeRegistries

object PlayerFeature : Feature {
    private val attachments = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Foundation.ID)
    private val menus = DeferredRegister.create(Registries.MENU, Foundation.ID)
    internal val gear = attachments.register("player_gear") { ->
        AttachmentType.builder { holder -> GearInventory(holder as? Player) }
            .serialize(GearInventory.Serializer).build()
    }
    internal val glassPalette = attachments.register("glass_palette") { ->
        AttachmentType.builder { -> GlassPalette() }.serialize(GlassPalette.CODEC).copyOnDeath()
            .sync({ holder, player -> holder === player }, GlassPalette.STREAM_CODEC).build()
    }
    internal val menu = menus.register("player_gear") { ->
        MenuType({ id, inventory -> GearMenu(id, inventory, GearInventory()) }, FeatureFlags.VANILLA_SET)
    }

    override fun register(modBus: IEventBus) {
        attachments.register(modBus)
        menus.register(modBus)
        modBus.addListener(GearNetwork::register)
        NeoForge.EVENT_BUS.addListener(PlayerGear::onDrops)
        NeoForge.EVENT_BUS.addListener(PlayerGear::onClone)
        NeoForge.EVENT_BUS.addListener(PlayerGear::onTick)
        NeoForge.EVENT_BUS.addListener(PlayerGear::onLogin)
        NeoForge.EVENT_BUS.addListener(PlayerGear::onTracking)
        NeoForge.EVENT_BUS.addListener(PlayerGear::onRespawn)
        NeoForge.EVENT_BUS.addListener(PlayerGear::onDimensionChange)
        if (FMLEnvironment.getDist().isClient) GearClient.register(modBus)
    }

    override val gameTests = listOf(GearGameTests::class.java, GearRenderGameTests::class.java)
}
