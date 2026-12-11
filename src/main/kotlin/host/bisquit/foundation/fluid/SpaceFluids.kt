package host.bisquit.foundation.fluid

import host.bisquit.foundation.Foundation
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceKey
import net.minecraft.sounds.SoundEvents
import net.minecraft.world.item.BucketItem
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.state.BlockBehaviour
import net.minecraft.world.level.material.Fluid
import net.minecraft.world.level.material.MapColor
import net.minecraft.world.level.material.PushReaction
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.common.SoundActions
import net.neoforged.neoforge.registries.DeferredHolder
import net.neoforged.neoforge.registries.DeferredRegister
import net.neoforged.neoforge.transfer.ResourceHandler
import net.neoforged.neoforge.transfer.access.ItemAccess
import net.neoforged.neoforge.transfer.fluid.FluidResource
import java.util.function.Supplier

object SpaceFluids {
    private val fluids = DeferredRegister.create(Registries.FLUID, Foundation.ID)
    private val blocks = DeferredRegister.createBlocks(Foundation.ID)
    private val buckets = DeferredRegister.createItems(Foundation.ID)

    /**
     * One fluid, with its source and flowing states in one [source] fluid, and optionally its liquid block and bucket. A fluid of
     * negative [density] does not push entities; gas drowns no one unless it is [finite].
     */
    class Entry(
        val id: String,
        density: Int,
        val gaseous: Boolean = false,
        val still: String = "block/fluids/$id",
        val flowingTexture: String = still,
        hasBlock: Boolean = false,
        val bucketId: String? = null,
        val canisterId: String? = null,
        ownBucket: Boolean = false,
        val effect: FluidEffect = FluidEffect.NONE,
        val blockLight: Int = 0,
        val dropOff: Int = 1,
        val gasQuanta: Int = 8,
        val finite: Boolean = false,
    ) {
        val source: DeferredHolder<Fluid, SpaceFluid> = fluids.register(id) { ->
            val properties = Fluid.Properties.of().soundEvent(SoundEvents.BUCKET_FILL).sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY)
                .explosionResistance(1f).drag(0.91f).fallDistanceMultiplier(0.5f).pathfindable()
                .canDrown(!gaseous || finite).canExtinguish(false).canPushEntity(density >= 0).supportsBoating(!gaseous)
                .apply { bucketId?.let { bucketItem(ResourceKey.create(Registries.ITEM, Foundation.id(it))) } }
            val liquid = block?.let { Supplier { it.get() } }
            if (gaseous) GasFluid(properties, liquid, dropOff, gasQuanta, finite) else SpaceFluid(properties, liquid, false, dropOff)
        }
        val block = if (hasBlock) blocks.registerBlock(id, { properties: BlockBehaviour.Properties ->
            SpaceLiquidBlock(source.get(), this, properties.mapColor(MapColor.WATER).replaceable().noCollision().strength(100f)
                .pushReaction(PushReaction.POPPED).noLootTable().liquid().noSound().lightLevel { blockLight })
        }) else null
        val bucket = if (ownBucket) buckets.registerItem(requireNotNull(bucketId), { properties: Item.Properties ->
            BucketItem(source.get(), properties.stacksTo(1).craftRemainder(Items.BUCKET))
        }) else null
    }

    val OIL = Entry("oil", 800, still = "block/fluids/oil_still", flowingTexture = "block/fluids/oil_flow", hasBlock = true, bucketId = "oil_bucket",
        canisterId = "oil_canister", effect = FluidEffect.OIL)
    val FUEL = Entry("fuel", 400, still = "block/fluids/fuel_still", flowingTexture = "block/fluids/fuel_flow", hasBlock = true,
        bucketId = "fuel_bucket", canisterId = "fuel_canister", effect = FluidEffect.FUEL)
    val OIL_GC = Entry("oil_gc", 800, still = OIL.still, flowingTexture = OIL.flowingTexture)
    val FUEL_GC = Entry("fuel_gc", 400, still = FUEL.still, flowingTexture = FUEL.flowingTexture)
    val OXYGEN = Entry("oxygen", 1, true, "block/fluids/oxygen_gas")
    val HYDROGEN = Entry("hydrogen", 1, true, "block/fluids/hydrogen_gas", canisterId = "hydrogen_canister")
    val BACTERIAL_SLUDGE = Entry("bacterial_sludge", 800, still = "block/fluids/sludge_still", flowingTexture = "block/fluids/sludge_flow",
        hasBlock = true, bucketId = "bacterial_sludge_bucket", effect = FluidEffect.SLUDGE, blockLight = 15, dropOff = 3)
    val METHANE = Entry("methane", 1, true, canisterId = "methane_canister")
    val ATMOSPHERIC_GASES = Entry("atmospheric_gases", 1, true, "block/fluids/atmosphericgases")
    val LIQUID_METHANE = Entry("liquid_methane", 450, still = "block/fluids/liquidmethane")
    val LIQUID_OXYGEN = Entry("liquid_oxygen", 1141, still = "block/fluids/liquidoxygen", canisterId = "liquid_oxygen_canister")
    val LIQUID_NITROGEN = Entry("liquid_nitrogen", 808, still = "block/fluids/liquidnitrogen", canisterId = "liquid_nitrogen_canister")
    val NITROGEN = Entry("nitrogen", 1, true)
    val CARBON_DIOXIDE = Entry("carbon_dioxide", 2, true, "block/fluids/carbondioxide")
    val ARGON = Entry("argon", 1, true)
    val LIQUID_ARGON = Entry("liquid_argon", 900, still = "block/fluids/liquidargon")
    val HELIUM = Entry("helium", 1, true)
    val SULPHURIC_ACID = Entry("sulphuric_acid", 6229, still = "block/fluids/sulphuric_acid_still",
        flowingTexture = "block/fluids/sulphuric_acid_flow", hasBlock = true, bucketId = "sulphuric_acid_bucket", effect = FluidEffect.ACID,
        blockLight = 1, dropOff = 2)
    val LIQUID_ETHANE_METHANE = Entry("liquid_ethane_methane", 1200, still = "fluids/liquid_ethanemethane_still",
        flowingTexture = "fluids/liquid_ethanemethane_flowing", hasBlock = true, bucketId = "liquid_ethane_methane_bucket", ownBucket = true,
        canisterId = "em_canister", effect = FluidEffect.CRYOGENIC)
    val HELIUM_3 = Entry("helium_3", -1000, true, "fluids/liquid_helium3_still", "fluids/liquid_helium3_flowing", true, "helium_3_bucket",
        "helium_canister", true, gasQuanta = 0)
    val ETHANE = Entry("ethane", -1000, true, "fluids/liquid_ethane_still", "fluids/liquid_ethane_flowing", true, "ethane_bucket",
        "ethane_canister", true, gasQuanta = 0)
    val HELIUM_HYDROGEN = Entry("helium_hydrogen", 1200, still = "fluids/liquid_heliumhydrogen_still",
        flowingTexture = "fluids/liquid_heliumhydrogen_flowing", hasBlock = true, bucketId = "helium_hydrogen_bucket", ownBucket = true,
        canisterId = "hh_canister")
    val NATURAL_GAS = Entry("natural_gas", -800, true, "fluids/liquid_naturegas_still", "fluids/liquid_naturegas_flowing", true,
        "natural_gas_bucket", "naturegas_canister", true, FluidEffect.NATURAL_GAS, finite = true)

    val all = listOf(OIL, FUEL, OIL_GC, FUEL_GC, OXYGEN, HYDROGEN, BACTERIAL_SLUDGE, METHANE, ATMOSPHERIC_GASES, LIQUID_METHANE, LIQUID_OXYGEN,
        LIQUID_NITROGEN, NITROGEN, CARBON_DIOXIDE, ARGON, LIQUID_ARGON, HELIUM, SULPHURIC_ACID, LIQUID_ETHANE_METHANE, HELIUM_3, ETHANE, HELIUM_HYDROGEN,
        NATURAL_GAS)

    fun forCanister(fluid: Fluid) = when (fluid) {
        OIL_GC.source.get() -> OIL
        FUEL_GC.source.get() -> FUEL
        else -> all.firstOrNull { it.canisterId != null && it.source.get() == fluid }
    }

    /** Whether [fluid] is one of the gases here. */
    fun gaseous(fluid: Fluid) = (fluid as? SpaceFluid)?.gaseous == true

    fun register(bus: IEventBus) {
        fluids.register(bus)
        blocks.register(bus)
        buckets.register(bus)
    }
}

/**
 * The fluid handler of this stack on its own, for reading what it holds or testing what it is. To fill or drain an item
 * that sits in an inventory, get the handler through that inventory instead (see `MachineInventory.fluidAt`).
 */
val ItemStack.fluidHandler: ResourceHandler<FluidResource>?
    get() = if (isEmpty) null else ItemAccess.forStack(this).getCapability(Capabilities.Fluid.ITEM)
