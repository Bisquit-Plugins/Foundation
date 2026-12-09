package host.bisquit.foundation.machine

import com.mojang.serialization.MapCodec
import host.bisquit.foundation.Foundation
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.world.item.crafting.Recipe
import net.minecraft.world.item.crafting.RecipeSerializer
import net.minecraft.world.item.crafting.RecipeType
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockState
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension
import net.neoforged.neoforge.registries.DeferredHolder
import net.neoforged.neoforge.registries.DeferredRegister

/**
 * The registrations of one family of machines: block entity types, menus and recipe types. Subclass it as an
 * `object` in the family's package and list it in [MachineFeature.families]. Every block entity type registered
 * here gets the FE and item capabilities of [MachineBlockEntity] on its sides.
 */
abstract class MachineFamily {
    private val blockEntityTypes = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Foundation.ID)
    private val menuTypes = DeferredRegister.create(Registries.MENU, Foundation.ID)
    private val recipeTypes = DeferredRegister.create(Registries.RECIPE_TYPE, Foundation.ID)
    private val recipeSerializers = DeferredRegister.create(Registries.RECIPE_SERIALIZER, Foundation.ID)
    private val capabilities = mutableListOf<(RegisterCapabilitiesEvent) -> Unit>()

    /** A block entity type for the blocks with ids [blocks], by default the block with the same id. */
    protected fun <T : MachineBlockEntity> blockEntity(
        id: String,
        factory: (BlockPos, BlockState) -> T,
        vararg blocks: String = arrayOf(id),
    ): DeferredHolder<BlockEntityType<*>, BlockEntityType<T>> {
        @Suppress("TYPE_MISMATCH_BASED_ON_JAVA_ANNOTATIONS")
        val holder = blockEntityTypes.register(id) { ->
            val valid = blocks.map { block ->
                BuiltInRegistries.BLOCK.getValue(Foundation.id(block)).also { check(it !== Blocks.AIR) { "No block $block for $id" } }
            }
            BlockEntityType.Builder.of(factory, *valid.toTypedArray()).build(null)
        }
        capabilities += { event ->
            event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, holder.get()) { machine, side -> machine.energyFor(side) }
            event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, holder.get()) { machine, side -> machine.itemsFor(side) }
        }
        return holder
    }

    /** A menu for machines of class [T]; [layout] places its slots, see [MachineMenu]. */
    protected inline fun <reified T : MachineBlockEntity> menu(id: String, noinline layout: MachineMenu<T>.() -> Unit) =
        menu(id, T::class.java, layout)

    @PublishedApi
    internal fun <T : MachineBlockEntity> menu(id: String, machine: Class<T>, layout: MachineMenu<T>.() -> Unit) =
        MachineMenuType(machine, layout).also { type ->
            type.holder = menuTypes.register(id) { -> IMenuTypeExtension.create(type::fromNetwork) }
        }

    protected fun <R : Recipe<*>> recipeType(id: String): DeferredHolder<RecipeType<*>, RecipeType<R>> =
        recipeTypes.register(id) { -> RecipeType.simple(Foundation.id(id)) }

    protected fun <R : Recipe<*>> recipeSerializer(
        id: String,
        codec: MapCodec<R>,
        streamCodec: StreamCodec<RegistryFriendlyByteBuf, R>,
    ): DeferredHolder<RecipeSerializer<*>, RecipeSerializer<R>> = recipeSerializers.register(id) { ->
        object : RecipeSerializer<R> {
            override fun codec() = codec
            override fun streamCodec() = streamCodec
        }
    }

    fun register(bus: IEventBus) {
        listOf(blockEntityTypes, menuTypes, recipeTypes, recipeSerializers).forEach { it.register(bus) }
    }

    fun registerCapabilities(event: RegisterCapabilitiesEvent) = capabilities.forEach { it(event) }
}
