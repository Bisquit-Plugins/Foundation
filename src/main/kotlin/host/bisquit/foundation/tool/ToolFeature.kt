package host.bisquit.foundation.tool

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.content.Modules
import host.bisquit.foundation.core.Feature
import host.bisquit.foundation.core.datagen.ExtraTags
import host.bisquit.foundation.tool.client.ToolClient
import host.bisquit.foundation.tool.client.ToolClientConfig
import host.bisquit.foundation.tool.test.ToolGameTests
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.resources.Identifier
import net.minecraft.tags.TagKey
import net.minecraft.world.item.crafting.RecipeType
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.ModLoadingContext
import net.neoforged.fml.config.ModConfig
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.OnDatapackSyncEvent

object ToolFeature : Feature {
    val sensorDetectable = TagKey.create(Registries.BLOCK, Foundation.id("sensor_detectable"))

    override fun register(modBus: IEventBus) {
        modBus.addListener(::registerToolPayloads)
        modBus.addListener { event: RegisterCapabilitiesEvent ->
            BuiltInRegistries.ITEM.filterIsInstance<AtomicBatteryItem>().forEach { battery ->
                event.registerItem(Capabilities.Energy.ITEM, { stack, _ -> battery.storage(stack) }, battery)
            }
        }
        ExtraTags.block(sensorDetectable, "minecraft:coal_ore", "minecraft:diamond_ore", "minecraft:gold_ore", "minecraft:iron_ore", "minecraft:lapis_ore",
            "minecraft:redstone_ore")
        ExtraTags.block(sensorDetectable, *Modules.all.flatMap { it.blocks }.map { it.id.path }.filter { it.endsWith("_ore") }.toTypedArray())
        NeoForge.EVENT_BUS.addListener { event: OnDatapackSyncEvent ->
            event.sendRecipes(guidePages.mapNotNull { it.recipeType }.distinct().mapNotNull<String, RecipeType<*>> {
                BuiltInRegistries.RECIPE_TYPE.getValue(Identifier.parse(it))
            })
        }
        NeoForge.EVENT_BUS.addListener(Footprints::onPlayerTick)
        NeoForge.EVENT_BUS.addListener(Footprints::onLevelTick)
        NeoForge.EVENT_BUS.addListener(Footprints::onChunkSent)
        NeoForge.EVENT_BUS.addListener(Footprints::onBlockChanged)
        if (FMLEnvironment.getDist().isClient) {
            ModLoadingContext.get().activeContainer.registerConfig(ModConfig.Type.CLIENT, ToolClientConfig.SPEC, "foundation-tool-client.toml")
            ToolClient.register(modBus)
        }
    }

    override val gameTests = listOf(ToolGameTests::class.java)
}
