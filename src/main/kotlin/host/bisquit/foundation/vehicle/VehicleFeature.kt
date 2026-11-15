package host.bisquit.foundation.vehicle

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.content.core.blocks.CoreMachines
import host.bisquit.foundation.core.Feature
import host.bisquit.foundation.vehicle.client.VehicleClient
import host.bisquit.foundation.vehicle.test.VehicleGameTests
import net.minecraft.core.registries.Registries
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.MobCategory
import net.minecraft.world.level.block.entity.BlockEntityType
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent
import net.neoforged.neoforge.event.level.BlockEvent
import net.neoforged.neoforge.items.wrapper.InvWrapper
import net.neoforged.neoforge.registries.DeferredRegister

object VehicleFeature : Feature {
    private val entities = DeferredRegister.create(Registries.ENTITY_TYPE, Foundation.ID)
    private val blockEntities = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Foundation.ID)
    private val menus = DeferredRegister.create(Registries.MENU, Foundation.ID)
    val buggy = entities.register("buggy") { ->
        EntityType.Builder.of(::Buggy, MobCategory.MISC).sized(1.4f, 0.6f).fireImmune()
            .updateInterval(5).build("foundation:buggy")
    }
    val rover = entities.register("mars_rover") { ->
        EntityType.Builder.of(::MarsRover, MobCategory.MISC).sized(1.9f, 1.6f).fireImmune()
            .updateInterval(5).build("foundation:mars_rover")
    }
    @Suppress("TYPE_MISMATCH_BASED_ON_JAVA_ANNOTATIONS")
    val pad = blockEntities.register("buggy_fueling_pad") { ->
        BlockEntityType.Builder.of(::BuggyFuelingPadEntity, CoreMachines.BUGGY_FUELING_PAD.get()).build(null)
    }
    val buggyMenu = menus.register("buggy_inventory") { -> menuType() }
    val roverMenu = menus.register("mars_rover_inventory") { -> menuType() }

    private fun menuType() = IMenuTypeExtension.create { id, inventory, buffer ->
        val vehicle = requireNotNull(inventory.player.level().getEntity(buffer.readVarInt()) as? GroundVehicle)
        vehicle.variant = buffer.readVarInt()
        VehicleMenu(id, inventory, vehicle)
    }

    override fun register(modBus: IEventBus) {
        entities.register(modBus)
        blockEntities.register(modBus)
        menus.register(modBus)
        modBus.addListener(VehicleNetwork::register)
        modBus.addListener { event: RegisterCapabilitiesEvent ->
            event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, pad.get()) { entity, _ -> entity.handler }
            event.registerEntity(Capabilities.ItemHandler.ENTITY, buggy.get()) { entity, _ -> InvWrapper(entity.cargo) }
            event.registerEntity(Capabilities.ItemHandler.ENTITY, rover.get()) { entity, _ -> InvWrapper(entity.cargo) }
        }
        NeoForge.EVENT_BUS.addListener { event: PlayerInteractEvent.LeftClickBlock ->
            if (event.entity.vehicle is MarsRover) event.isCanceled = true
        }
        NeoForge.EVENT_BUS.addListener { event: BlockEvent.BreakEvent ->
            if (event.player.vehicle is MarsRover) event.isCanceled = true
        }
        if (FMLEnvironment.dist.isClient) VehicleClient.register(modBus)
    }

    override val gameTests = listOf(VehicleGameTests::class.java)
}
