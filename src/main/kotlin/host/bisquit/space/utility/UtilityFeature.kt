package host.bisquit.space.utility

import host.bisquit.space.core.Feature
import host.bisquit.space.BisquitSpace
import host.bisquit.space.utility.client.UtilityClient
import host.bisquit.space.utility.test.UtilityGameTests
import com.mojang.serialization.Codec
import net.minecraft.core.Direction
import net.minecraft.world.item.ItemStack
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.attachment.AttachmentType
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent
import net.neoforged.neoforge.event.entity.player.PlayerEvent
import net.neoforged.neoforge.items.IItemHandler
import net.neoforged.neoforge.registries.DeferredRegister
import net.neoforged.neoforge.registries.NeoForgeRegistries

/** Utility blocks from Galacticraft core: arc lamp, emergency post, hydraulic platform, deconstructor, painter, magnetic crafting table, player detector, concealed redstone blocks, cryogenic chamber. */
object UtilityFeature : Feature {
    private val attachments = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, BisquitSpace.ID)
    val cryoCooldown = attachments.register("cryogenic_cooldown") { -> AttachmentType.builder { -> 0 }.serialize(Codec.INT).copyOnDeath().build() }
    val panelColor = attachments.register("lighting_panel_color") { -> AttachmentType.builder { -> 0xF0F0E0 }.serialize(Codec.INT).copyOnDeath().build() }

    override fun register(modBus: IEventBus) {
        UtilityRegistries.entities.register(modBus)
        UtilityRegistries.menus.register(modBus)
        attachments.register(modBus)
        UtilityMachines.register(modBus)
        modBus.addListener { event: RegisterCapabilitiesEvent ->
            event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, UtilityRegistries.CRAFTING_TABLE.get()) { table, _ -> table.automation }
            event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, UtilityMachines.DECONSTRUCTOR.get()) { machine, side ->
                if (side == null) machine.inventory.automation else DeconstructorItems(machine, side == Direction.DOWN)
            }
            UtilityMachines.registerCapabilities(event)
        }
        modBus.addListener(UtilityNetwork::register)
        modBus.addListener { event: BuildCreativeModeTabContentsEvent ->
            if (event.tabKey.location() == BisquitSpace.id("machines")) event.accept(EmergencyPostBlock.filledStack())
        }
        NeoForge.EVENT_BUS.addListener(CryogenicSleep::onTick)
        NeoForge.EVENT_BUS.addListener(CryogenicSleep::onContinue)
        NeoForge.EVENT_BUS.addListener(CryogenicSleep::onStart)
        NeoForge.EVENT_BUS.addListener(CryogenicSleep::onWake)
        NeoForge.EVENT_BUS.addListener(CryogenicSleep::onMorning)
        NeoForge.EVENT_BUS.addListener(TelemetryLinks::onEntityClick)
        NeoForge.EVENT_BUS.addListener(TelemetryLinks::onGearChanged)
        NeoForge.EVENT_BUS.addListener { event: PlayerEvent.PlayerLoggedInEvent -> UtilityNetwork.syncPaint(event.entity) }
        NeoForge.EVENT_BUS.addListener { event: PlayerEvent.PlayerRespawnEvent -> UtilityNetwork.syncPaint(event.entity) }
        NeoForge.EVENT_BUS.addListener { event: PlayerEvent.PlayerChangedDimensionEvent -> UtilityNetwork.syncPaint(event.entity) }
        if (FMLEnvironment.dist.isClient) UtilityClient.register(modBus)
    }

    override val gameTests = listOf(UtilityGameTests::class.java)
}

private class DeconstructorItems(private val machine: DeconstructorBlockEntity, private val output: Boolean) : IItemHandler {
    private val items get() = machine.inventory.automation
    private fun index(slot: Int) = slot + if (output) 2 else 1
    override fun getSlots() = if (output) 9 else 1
    override fun getStackInSlot(slot: Int): ItemStack = items.getStackInSlot(index(slot))
    override fun getSlotLimit(slot: Int) = items.getSlotLimit(index(slot))
    override fun isItemValid(slot: Int, stack: ItemStack) = !output && items.isItemValid(index(slot), stack)
    override fun insertItem(slot: Int, stack: ItemStack, simulate: Boolean) = if (output) stack else items.insertItem(index(slot), stack, simulate)
    override fun extractItem(slot: Int, amount: Int, simulate: Boolean): ItemStack = if (output) items.extractItem(index(slot), amount, simulate) else ItemStack.EMPTY
}
