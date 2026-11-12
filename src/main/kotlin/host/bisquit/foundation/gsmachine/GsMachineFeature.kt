package host.bisquit.foundation.gsmachine

import host.bisquit.foundation.core.Feature
import host.bisquit.foundation.core.datagen.ExtraTags
import host.bisquit.foundation.gsmachine.client.GsMachineClient
import host.bisquit.foundation.gsmachine.test.GsFluidGameTests
import host.bisquit.foundation.gsmachine.test.GsMachineGameTests
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceLocation
import net.minecraft.tags.TagKey
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent
import net.neoforged.neoforge.common.NeoForge

object GsMachineFeature : Feature {
    override val gameTests = listOf(GsMachineGameTests::class.java, GsFluidGameTests::class.java)
    private val families = listOf(GsRecipes, GsProcessing, GsUtility, GsAreas, GsHydroponics, GsModification, GsFluidRecipes, GsFluidMachines)

    override fun register(modBus: IEventBus) {
        ExtraTags.item(TagKey.create(Registries.ITEM, ResourceLocation.parse("c:plates/coal")), "foundation:compressed_coal")
        families.forEach { it.register(modBus) }
        GsModification.components.register(modBus)
        modBus.addListener { event: RegisterCapabilitiesEvent ->
            event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, GsFluidMachines.FUEL.get()) { machine, side -> machine.sidedPower(side) }
            event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, GsFluidMachines.GAS.get()) { machine, side -> machine.sidedPower(side) }
            event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, GsFluidMachines.SEPARATOR.get()) { machine, side -> machine.sidedFluids(side) }
            event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, GsProcessing.ASSEMBLER.get()) { machine, side -> machine.sidedItems(side) }
            event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, GsProcessing.ROCKET.get()) { machine, side -> machine.sidedItems(side) }
            event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, GsProcessing.RECYCLER.get()) { machine, side -> machine.sidedItems(side) }
            families.forEach { it.registerCapabilities(event) }
        }
        modBus.addListener(MachineAction::register)
        NeoForge.EVENT_BUS.addListener(AreaEffects::beforeEntityTick)
        NeoForge.EVENT_BUS.addListener(AreaEffects::entityTick)
        NeoForge.EVENT_BUS.addListener(AreaEffects::unload)
        if (FMLEnvironment.dist.isClient) GsMachineClient.register(modBus)
    }
}
