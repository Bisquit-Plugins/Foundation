package host.bisquit.foundation.creature.client

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.creature.CreatureEggs
import host.bisquit.foundation.creature.CreatureFeature
import host.bisquit.foundation.creature.Slimeling
import host.bisquit.foundation.creature.SlimelingScreenPayload
import net.minecraft.client.Minecraft
import net.minecraft.client.model.geom.ModelLayerLocation
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.EntityRenderersEvent
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent

internal object CreatureClient {
    val ALIEN = ModelLayerLocation(Foundation.id("alien_villager"), "main")
    val SLIMELING = ModelLayerLocation(Foundation.id("slimeling"), "main")
    val WOLF = ModelLayerLocation(Foundation.id("astro_wolf"), "main")
    val WOLF_GEAR = ModelLayerLocation(Foundation.id("astro_wolf"), "gear")

    fun register(bus: IEventBus) {
        bus.addListener { event: EntityRenderersEvent.RegisterLayerDefinitions ->
            event.registerLayerDefinition(ALIEN, AlienVillagerModel::layer)
            event.registerLayerDefinition(SLIMELING, SlimelingModel::layer)
            event.registerLayerDefinition(WOLF, AstroWolfModel::layer)
            event.registerLayerDefinition(WOLF_GEAR, AstroWolfGearModel::layer)
        }
        bus.addListener { event: EntityRenderersEvent.RegisterRenderers ->
            event.registerEntityRenderer(CreatureFeature.alienVillager.get(), ::AlienVillagerRenderer)
            event.registerEntityRenderer(CreatureFeature.slimeling.get(), ::SlimelingRenderer)
            event.registerEntityRenderer(CreatureFeature.astroWolf.get(), ::AstroWolfRenderer)
        }
        bus.addListener { event: RegisterMenuScreensEvent ->
            event.register(CreatureFeature.slimelingMenu.get(), ::CreatureInventoryScreen)
            event.register(CreatureFeature.wolfMenu.get(), ::CreatureInventoryScreen)
        }
        bus.addListener { event: RegisterColorHandlersEvent.Item ->
            for (entry in listOf(CreatureEggs.ALIEN_VILLAGER, CreatureEggs.SLIMELING, CreatureEggs.ASTRO_WOLF)) {
                event.register({ _, layer -> -0x1000000 or entry.get().getColor(layer) }, entry.get())
            }
        }
    }

    fun openStats(payload: SlimelingScreenPayload) {
        val client = Minecraft.getInstance()
        val slimeling = client.level?.getEntity(payload.entity) as? Slimeling ?: return
        client.setScreen(SlimelingScreen(slimeling, payload.feeding))
    }
}
