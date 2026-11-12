package host.bisquit.foundation.beam.client

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.beam.BeamMachines
import net.minecraft.client.resources.model.ModelResourceLocation
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.EntityRenderersEvent
import net.neoforged.neoforge.client.event.ModelEvent
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent

internal object BeamClient {
    val models = listOf("reflector_base", "reflector_axle", "reflector_head", "reflector_ring", "receiver_main", "receiver_face", "receiver_ring",
        "telepad_bottom", "telepad_top", "laser_base", "laser_arm", "laser_axle", "laser_on", "laser_off", "orb_inner", "orb_outer")
        .associateWith { ModelResourceLocation.standalone(Foundation.id("block/beam/$it")) }

    fun register(bus: IEventBus) {
        bus.addListener { event: RegisterMenuScreensEvent ->
            event.register(BeamMachines.TELEPAD_MENU.get(), ::TelepadScreen)
            event.register(BeamMachines.TURRET_MENU.get(), ::TurretScreen)
        }
        bus.addListener { event: EntityRenderersEvent.RegisterRenderers ->
            event.registerBlockEntityRenderer(BeamMachines.REFLECTOR.get()) { BeamNodeRenderer() }
            event.registerBlockEntityRenderer(BeamMachines.RECEIVER.get()) { BeamNodeRenderer() }
            event.registerBlockEntityRenderer(BeamMachines.TELEPAD.get()) { TelepadRenderer() }
            event.registerBlockEntityRenderer(BeamMachines.TURRET.get()) { TurretRenderer() }
        }
        bus.addListener { event: ModelEvent.RegisterAdditional -> models.values.forEach(event::register) }
    }
}
