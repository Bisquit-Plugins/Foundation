package host.bisquit.space.crafting

import host.bisquit.space.BisquitSpace
import host.bisquit.space.core.Feature
import host.bisquit.space.crafting.client.CraftingClient
import host.bisquit.space.crafting.test.CraftingGameTests
import net.minecraft.core.registries.Registries
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.attachment.AttachmentType
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension
import net.neoforged.neoforge.registries.DeferredRegister
import net.neoforged.neoforge.registries.NeoForgeRegistries

/** The circuit fabricator, the NASA workbench and schematics. */
object CraftingFeature : Feature {
    private val attachments = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, BisquitSpace.ID)
    private val menus = DeferredRegister.create(Registries.MENU, BisquitSpace.ID)
    val schematics = attachments.register("unlocked_schematics") { ->
        AttachmentType.builder { -> UnlockedSchematics() }.serialize(UnlockedSchematics.Serializer).copyOnDeath()
            .sync({ holder, player -> holder === player }, UnlockedSchematics.STREAM_CODEC).build()
    }
    val workbenchMenu = menus.register("nasa_workbench") { ->
        IMenuTypeExtension.create { id, inventory, buffer ->
            val pos = buffer.readBlockPos()
            val page = requireNotNull(SchematicPages.find(buffer.readResourceLocation()))
            WorkbenchMenu(id, inventory, pos, page)
        }
    }
    private val families = listOf(Fabricators, Workbenches)

    override fun register(modBus: IEventBus) {
        families.forEach { it.register(modBus) }
        attachments.register(modBus)
        menus.register(modBus)
        modBus.addListener { event: RegisterCapabilitiesEvent ->
            listOf(Fabricators.BASIC, Fabricators.ADVANCED).forEach { type ->
                event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, type.get()) { machine, side -> machine.sidedItems(side) }
                event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, type.get()) { machine, side -> machine.powerFor(side) }
            }
            families.forEach { it.registerCapabilities(event) }
        }
        NeoForge.EVENT_BUS.addListener(Workbenches::interactWithPart)
        NeoForge.EVENT_BUS.addListener(UnlockedSchematics::onLogin)
        NeoForge.EVENT_BUS.addListener(UnlockedSchematics::onRespawn)
        NeoForge.EVENT_BUS.addListener(UnlockedSchematics::onDimensionChange)
        if (FMLEnvironment.dist.isClient) CraftingClient.register(modBus)
    }

    override val gameTests = listOf(CraftingGameTests::class.java)
}
