package host.bisquit.space.tool

import host.bisquit.space.core.Feature
import host.bisquit.space.BisquitSpace
import host.bisquit.space.content.Modules
import host.bisquit.space.core.datagen.ExtraTags
import host.bisquit.space.tool.client.ToolClient
import host.bisquit.space.tool.client.ToolClientConfig
import host.bisquit.space.tool.test.ToolGameTests
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.tags.TagKey
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.ModLoadingContext
import net.neoforged.fml.config.ModConfig
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.attachment.AttachmentType
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.registries.DeferredRegister
import net.neoforged.neoforge.registries.NeoForgeRegistries

/** Handheld items with their own behavior, and client ambience: space music, sound in thin air, footprints, sensor glasses. */
object ToolFeature : Feature {
    private val attachments = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, BisquitSpace.ID)
    val checklist = attachments.register("prelaunch_checklist") { ->
        AttachmentType.builder { -> ChecklistState() }.serialize(ChecklistState.CODEC).copyOnDeath().build()
    }
    val sensorDetectable = TagKey.create(Registries.BLOCK, BisquitSpace.id("sensor_detectable"))

    override fun register(modBus: IEventBus) {
        attachments.register(modBus)
        modBus.addListener(::registerToolPayloads)
        modBus.addListener { event: RegisterCapabilitiesEvent ->
            BuiltInRegistries.ITEM.filterIsInstance<AtomicBatteryItem>().forEach { battery ->
                event.registerItem(Capabilities.EnergyStorage.ITEM, { stack, _ -> battery.storage(stack) }, battery)
            }
        }
        ExtraTags.block(sensorDetectable, "minecraft:coal_ore", "minecraft:diamond_ore", "minecraft:gold_ore", "minecraft:iron_ore", "minecraft:lapis_ore", "minecraft:redstone_ore")
        ExtraTags.block(sensorDetectable, *Modules.all.flatMap { it.blocks }.map { it.id.path }.filter { it.endsWith("_ore") }.toTypedArray())
        NeoForge.EVENT_BUS.addListener(::coatDeshPickaxe)
        NeoForge.EVENT_BUS.addListener(Footprints::onPlayerTick)
        NeoForge.EVENT_BUS.addListener(Footprints::onLevelTick)
        NeoForge.EVENT_BUS.addListener(Footprints::onChunkSent)
        NeoForge.EVENT_BUS.addListener(Footprints::onChunkUnwatched)
        NeoForge.EVENT_BUS.addListener(Footprints::onBlockChanged)
        if (FMLEnvironment.dist.isClient) {
            ModLoadingContext.get().activeContainer.registerConfig(ModConfig.Type.CLIENT, ToolClientConfig.SPEC, "bisquitspace-tool-client.toml")
            ToolClient.register(modBus)
        }
    }

    override val gameTests = listOf(ToolGameTests::class.java)
}
