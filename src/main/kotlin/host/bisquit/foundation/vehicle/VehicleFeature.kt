package host.bisquit.foundation.vehicle

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.content.core.blocks.CoreMachines
import host.bisquit.foundation.core.Feature
import host.bisquit.foundation.vehicle.client.VehicleClient
import host.bisquit.foundation.vehicle.test.VehicleGameTests
import net.minecraft.core.registries.Registries
import net.minecraft.world.entity.MobCategory
import net.minecraft.world.level.block.entity.BlockEntityType
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent
import net.neoforged.neoforge.event.level.block.BreakBlockEvent
import net.neoforged.neoforge.registries.DeferredRegister
import net.neoforged.neoforge.transfer.item.VanillaContainerWrapper

object VehicleFeature : Feature {
    private val entities = DeferredRegister.createEntities(Foundation.ID)
    private val blockEntities = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Foundation.ID)
    private val menus = DeferredRegister.create(Registries.MENU, Foundation.ID)
    val buggy = entities.registerEntityType("buggy", ::Buggy, MobCategory.MISC) { it.sized(1.4f, 0.6f).fireImmune().updateInterval(5) }
    val rover = entities.registerEntityType("mars_rover", ::MarsRover, MobCategory.MISC) { it.sized(1.9f, 1.6f).fireImmune().updateInterval(5) }
    val pad = blockEntities.register("buggy_fueling_pad") { -> BlockEntityType(::BuggyFuelingPadEntity, CoreMachines.BUGGY_FUELING_PAD.get()) }
    val buggyMenu = menus.register("buggy_inventory") { -> menuType() }
    val roverMenu = menus.register("mars_rover_inventory") { -> menuType() }

    private fun menuType() = IMenuTypeExtension.create { id, inventory, buffer ->
        val vehicle = requireNotNull(inventory.player.level().getEntity(buffer.readVarInt()) as? GroundVehicle)
        VehicleMenu(id, inventory, vehicle)
    }

    override fun register(modBus: IEventBus) {
        entities.register(modBus)
        blockEntities.register(modBus)
        menus.register(modBus)
        modBus.addListener(VehicleNetwork::register)
        modBus.addListener { event: RegisterCapabilitiesEvent ->
            event.registerBlockEntity(Capabilities.Fluid.BLOCK, pad.get()) { entity, _ -> entity.handler }
            event.registerEntity(Capabilities.Item.ENTITY, buggy.get()) { entity, _ -> VanillaContainerWrapper.of(entity.cargo) }
            event.registerEntity(Capabilities.Item.ENTITY, rover.get()) { entity, _ -> VanillaContainerWrapper.of(entity.cargo) }
        }
        NeoForge.EVENT_BUS.addListener { event: PlayerInteractEvent.LeftClickBlock ->
            if (event.entity.vehicle is MarsRover) event.isCanceled = true
        }
        NeoForge.EVENT_BUS.addListener { event: BreakBlockEvent ->
            if (event.player.vehicle is MarsRover) event.isCanceled = true
        }
        if (FMLEnvironment.getDist().isClient) VehicleClient.register(modBus)
    }

    override val gameTests = listOf(VehicleGameTests::class.java)
}
