package host.bisquit.foundation.fluid

import host.bisquit.foundation.Foundation
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.sounds.SoundEvents
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.item.BucketItem
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.sounds.BlockSoundSets
import net.minecraft.world.level.block.state.BlockBehaviour
import net.minecraft.world.level.material.Fluid
import net.minecraft.world.level.material.MapColor
import net.minecraft.world.level.material.PushReaction
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.common.NeoForgeMod
import net.neoforged.neoforge.common.SoundActions
import net.neoforged.neoforge.fluids.BaseFlowingFluid
import net.neoforged.neoforge.fluids.FluidType
import net.neoforged.neoforge.registries.DeferredHolder
import net.neoforged.neoforge.registries.DeferredRegister
import net.neoforged.neoforge.registries.NeoForgeRegistries
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.transfer.ResourceHandler
import net.neoforged.neoforge.transfer.access.ItemAccess
import net.neoforged.neoforge.transfer.fluid.FluidResource

class SpaceFluidType(properties: Properties, val gaseous: Boolean) : FluidType(properties) {
    companion object {
        /**
         * The fluid a jumping entity jumps in. Gas gives way to an ordinary jump for an entity on the ground, since vanilla would
         * otherwise swim it up with too little force to leave the floor when gas fills the space above its feet.
         */
        @JvmStatic
        fun jumpFluid(entity: LivingEntity, type: FluidType): FluidType =
            if (entity.onGround() && type is SpaceFluidType && type.gaseous) NeoForgeMod.EMPTY_TYPE.value() else type
    }
}

object SpaceFluids {
    private val types = DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, Foundation.ID)
    private val fluids = DeferredRegister.create(Registries.FLUID, Foundation.ID)
    private val blocks = DeferredRegister.createBlocks(Foundation.ID)
    private val buckets = DeferredRegister.createItems(Foundation.ID)

    class Entry(
        val id: String,
        density: Int,
        viscosity: Int,
        temperature: Int = 300,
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
        val type = types.register(id) { ->
            SpaceFluidType(
                FluidType.Properties.create().density(density).viscosity(viscosity).temperature(temperature)
                    .lightLevel(0).canSwim(!gaseous || finite).canDrown(!gaseous || finite).canExtinguish(false)
                    .canPushEntity(density >= 0)
                    .supportsBoating(!gaseous).canConvertToSource(false)
                    .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
                    .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY),
                gaseous,
            )
        }
        val source: DeferredHolder<Fluid, BaseFlowingFluid> = fluids.register(id) { ->
            if (gaseous) GasFluid(properties(dropOff), true, gasQuanta, finite) else FluidSource(properties(dropOff))
        }
        val flowing: DeferredHolder<Fluid, BaseFlowingFluid> = fluids.register("flowing_$id") { ->
            if (gaseous) GasFluid(properties(dropOff), false, gasQuanta, finite) else FluidFlowing(properties(dropOff))
        }
        val block = if (hasBlock) blocks.registerBlock(id, { properties: BlockBehaviour.Properties ->
            SpaceLiquidBlock(source.get(), this, properties.mapColor(MapColor.WATER).replaceable().noCollision().strength(100f)
                .pushReaction(PushReaction.POPPED).noLootTable().liquid().sound(BlockSoundSets.EMPTY).lightLevel { blockLight })
        }) else null
        val bucket = if (ownBucket) buckets.registerItem(requireNotNull(bucketId), { properties: Item.Properties ->
            BucketItem(source.get(), properties.stacksTo(1).craftRemainder(Items.BUCKET))
        }) else null

        private fun properties(dropOff: Int) = BaseFlowingFluid.Properties(type, { source.get() }, { flowing.get() })
            .levelDecreasePerBlock(dropOff).tickRate(5).apply {
                block?.let { block(it) }
                bucketId?.let { id -> bucket { BuiltInRegistries.ITEM.getValue(Foundation.id(id)) } }
            }
    }

    val OIL = Entry("oil", 800, 1500, still = "block/fluids/oil_still", flowingTexture = "block/fluids/oil_flow", hasBlock = true, bucketId = "oil_bucket",
        canisterId = "oil_canister", effect = FluidEffect.OIL)
    val FUEL = Entry("fuel", 400, 900, still = "block/fluids/fuel_still", flowingTexture = "block/fluids/fuel_flow", hasBlock = true,
        bucketId = "fuel_bucket", canisterId = "fuel_canister", effect = FluidEffect.FUEL)
    val OIL_GC = Entry("oil_gc", 800, 1500, still = OIL.still, flowingTexture = OIL.flowingTexture)
    val FUEL_GC = Entry("fuel_gc", 400, 900, still = FUEL.still, flowingTexture = FUEL.flowingTexture)
    val OXYGEN = Entry("oxygen", 1, 13, 295, true, "block/fluids/oxygen_gas")
    val HYDROGEN = Entry("hydrogen", 1, 1, 295, true, "block/fluids/hydrogen_gas", canisterId = "hydrogen_canister")
    val BACTERIAL_SLUDGE = Entry("bacterial_sludge", 800, 1500, still = "block/fluids/sludge_still", flowingTexture = "block/fluids/sludge_flow",
        hasBlock = true, bucketId = "bacterial_sludge_bucket", effect = FluidEffect.SLUDGE, blockLight = 15, dropOff = 3)
    val METHANE = Entry("methane", 1, 11, 295, true, canisterId = "methane_canister")
    val ATMOSPHERIC_GASES = Entry("atmospheric_gases", 1, 13, 295, true, "block/fluids/atmosphericgases")
    val LIQUID_METHANE = Entry("liquid_methane", 450, 120, 109, still = "block/fluids/liquidmethane")
    val LIQUID_OXYGEN = Entry("liquid_oxygen", 1141, 140, 90, still = "block/fluids/liquidoxygen", canisterId = "liquid_oxygen_canister")
    val LIQUID_NITROGEN = Entry("liquid_nitrogen", 808, 130, 90, still = "block/fluids/liquidnitrogen", canisterId = "liquid_nitrogen_canister")
    val NITROGEN = Entry("nitrogen", 1, 12, 295, true)
    val CARBON_DIOXIDE = Entry("carbon_dioxide", 2, 20, 295, true, "block/fluids/carbondioxide")
    val ARGON = Entry("argon", 1, 4, 295, true)
    val LIQUID_ARGON = Entry("liquid_argon", 900, 100, 87, still = "block/fluids/liquidargon")
    val HELIUM = Entry("helium", 1, 1, 295, true)
    val SULPHURIC_ACID = Entry("sulphuric_acid", 6229, 1400, still = "block/fluids/sulphuric_acid_still",
        flowingTexture = "block/fluids/sulphuric_acid_flow", hasBlock = true, bucketId = "sulphuric_acid_bucket", effect = FluidEffect.ACID,
        blockLight = 1, dropOff = 2)
    val LIQUID_ETHANE_METHANE = Entry("liquid_ethane_methane", 1200, 140, 90, still = "fluids/liquid_ethanemethane_still",
        flowingTexture = "fluids/liquid_ethanemethane_flowing", hasBlock = true, bucketId = "liquid_ethane_methane_bucket", ownBucket = true,
        canisterId = "em_canister", effect = FluidEffect.CRYOGENIC)
    val HELIUM_3 = Entry("helium_3", -1000, 1000, 0, true, "fluids/liquid_helium3_still", "fluids/liquid_helium3_flowing", true, "helium_3_bucket",
        "helium_canister", true, gasQuanta = 0)
    val ETHANE = Entry("ethane", -1000, 1000, 0, true, "fluids/liquid_ethane_still", "fluids/liquid_ethane_flowing", true, "ethane_bucket",
        "ethane_canister", true, gasQuanta = 0)
    val HELIUM_HYDROGEN = Entry("helium_hydrogen", 1200, 140, 90, still = "fluids/liquid_heliumhydrogen_still",
        flowingTexture = "fluids/liquid_heliumhydrogen_flowing", hasBlock = true, bucketId = "helium_hydrogen_bucket", ownBucket = true,
        canisterId = "hh_canister")
    val NATURAL_GAS = Entry("natural_gas", -800, 1000, 10, true, "fluids/liquid_naturegas_still", "fluids/liquid_naturegas_flowing", true,
        "natural_gas_bucket", "naturegas_canister", true, FluidEffect.NATURAL_GAS, finite = true)

    val all = listOf(OIL, FUEL, OIL_GC, FUEL_GC, OXYGEN, HYDROGEN, BACTERIAL_SLUDGE, METHANE, ATMOSPHERIC_GASES, LIQUID_METHANE, LIQUID_OXYGEN,
        LIQUID_NITROGEN, NITROGEN, CARBON_DIOXIDE, ARGON, LIQUID_ARGON, HELIUM, SULPHURIC_ACID, LIQUID_ETHANE_METHANE, HELIUM_3, ETHANE, HELIUM_HYDROGEN,
        NATURAL_GAS)

    fun forCanister(fluid: Fluid) = when (fluid) {
        OIL_GC.source.get(), OIL_GC.flowing.get() -> OIL
        FUEL_GC.source.get(), FUEL_GC.flowing.get() -> FUEL
        else -> all.firstOrNull { it.canisterId != null && it.source.get().isSame(fluid) }
    }

    fun register(bus: IEventBus) {
        types.register(bus)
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
