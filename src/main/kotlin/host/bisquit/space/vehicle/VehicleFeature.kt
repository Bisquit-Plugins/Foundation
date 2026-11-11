package host.bisquit.space.vehicle

import host.bisquit.space.BisquitSpace
import host.bisquit.space.content.core.blocks.CoreMachines
import host.bisquit.space.core.Feature
import host.bisquit.space.vehicle.client.VehicleClient
import host.bisquit.space.vehicle.test.VehicleGameTests
import net.minecraft.core.registries.Registries
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.MobCategory
import net.minecraft.world.level.block.entity.BlockEntityType
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension
import net.neoforged.neoforge.items.wrapper.InvWrapper
import net.neoforged.neoforge.registries.DeferredRegister

/** Ground vehicles: the buggy and the Mars rover, with their fueling pads. */
object VehicleFeature : Feature {
    private val entities = DeferredRegister.create(Registries.ENTITY_TYPE, BisquitSpace.ID)
    private val blockEntities = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, BisquitSpace.ID)
    private val menus = DeferredRegister.create(Registries.MENU, BisquitSpace.ID)
    val buggy = entities.register("buggy") { ->
        EntityType.Builder.of(::Buggy, MobCategory.MISC).sized(1.4f, 0.6f).fireImmune()
            .updateInterval(5).build("bisquitspace:buggy")
    }
    val rover = entities.register("mars_rover") { ->
        EntityType.Builder.of(::MarsRover, MobCategory.MISC).sized(1.9f, 1.6f).fireImmune()
            .updateInterval(5).build("bisquitspace:mars_rover")
    }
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
        if (FMLEnvironment.dist.isClient) VehicleClient.register(modBus)
    }

    override val gameTests = listOf(VehicleGameTests::class.java)
}
