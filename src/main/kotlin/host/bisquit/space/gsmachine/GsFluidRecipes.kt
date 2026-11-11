package host.bisquit.space.gsmachine

import com.mojang.serialization.Codec
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import host.bisquit.space.machine.MachineFamily
import host.bisquit.space.machine.MachineRecipe
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.crafting.RecipeInput
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.state.BlockState
import net.neoforged.neoforge.fluids.FluidStack

class FluidMachineInput(val fluid: FluidStack = FluidStack.EMPTY, val block: BlockState? = null) : RecipeInput {
    override fun size() = 0
    override fun getItem(index: Int): ItemStack = throw IndexOutOfBoundsException(index)
}

class GeneratorFuelRecipe(val fuel: FluidStack, val gas: Boolean, val duration: Int, val multiplier: Float, val alternatives: List<FluidStack>) :
    MachineRecipe<FluidMachineInput>(ItemStack.EMPTY) {
    override fun matches(input: FluidMachineInput, level: Level) = FluidStack.isSameFluidSameComponents(fuel, input.fluid) ||
        alternatives.any { FluidStack.isSameFluidSameComponents(it, input.fluid) }
    override fun getType() = GsFluidRecipes.GENERATOR_FUEL.get()
    override fun getSerializer() = GsFluidRecipes.GENERATOR_SERIALIZER.get()

    companion object {
        val CODEC: MapCodec<GeneratorFuelRecipe> = RecordCodecBuilder.mapCodec { i ->
            i.group(
                FluidStack.CODEC.fieldOf("fuel").forGetter(GeneratorFuelRecipe::fuel),
                Codec.BOOL.fieldOf("gas").forGetter(GeneratorFuelRecipe::gas),
                Codec.intRange(1, Int.MAX_VALUE).fieldOf("duration").forGetter(GeneratorFuelRecipe::duration),
                Codec.FLOAT.fieldOf("multiplier").forGetter(GeneratorFuelRecipe::multiplier),
                FluidStack.CODEC.listOf().optionalFieldOf("alternatives", emptyList()).forGetter(GeneratorFuelRecipe::alternatives),
            ).apply(i, ::GeneratorFuelRecipe)
        }
        val STREAM_CODEC: StreamCodec<RegistryFriendlyByteBuf, GeneratorFuelRecipe> = StreamCodec.composite(
            FluidStack.STREAM_CODEC, GeneratorFuelRecipe::fuel,
            ByteBufCodecs.BOOL, GeneratorFuelRecipe::gas,
            ByteBufCodecs.VAR_INT, GeneratorFuelRecipe::duration,
            ByteBufCodecs.FLOAT, GeneratorFuelRecipe::multiplier,
            FluidStack.STREAM_CODEC.apply(ByteBufCodecs.list()), GeneratorFuelRecipe::alternatives,
            ::GeneratorFuelRecipe,
        )
    }
}

/** The old extractor maps blocks, including every metadata variant, to a renewable fluid source. */
class LiquidExtractingRecipe(val blocks: List<Block>, val fluid: FluidStack) :
    MachineRecipe<FluidMachineInput>(ItemStack.EMPTY) {
    override fun matches(input: FluidMachineInput, level: Level) = input.block?.block in blocks
    override fun getType() = GsFluidRecipes.LIQUID_EXTRACTING.get()
    override fun getSerializer() = GsFluidRecipes.EXTRACTING_SERIALIZER.get()

    companion object {
        val CODEC: MapCodec<LiquidExtractingRecipe> = RecordCodecBuilder.mapCodec { i ->
            i.group(
                BuiltInRegistries.BLOCK.byNameCodec().listOf().fieldOf("blocks").forGetter(LiquidExtractingRecipe::blocks),
                FluidStack.CODEC.fieldOf("fluid").forGetter(LiquidExtractingRecipe::fluid),
            ).apply(i, ::LiquidExtractingRecipe)
        }
        val STREAM_CODEC: StreamCodec<RegistryFriendlyByteBuf, LiquidExtractingRecipe> = StreamCodec.composite(
            ByteBufCodecs.registry(net.minecraft.core.registries.Registries.BLOCK).apply(ByteBufCodecs.list()), LiquidExtractingRecipe::blocks,
            FluidStack.STREAM_CODEC, LiquidExtractingRecipe::fluid,
            ::LiquidExtractingRecipe,
        )
    }
}

class LiquidSeparatingRecipe(val input: FluidStack, val first: FluidStack, val second: FluidStack) :
    MachineRecipe<FluidMachineInput>(ItemStack.EMPTY) {
    override fun matches(input: FluidMachineInput, level: Level) = FluidStack.isSameFluidSameComponents(this.input, input.fluid)
    override fun getType() = GsFluidRecipes.LIQUID_SEPARATING.get()
    override fun getSerializer() = GsFluidRecipes.SEPARATING_SERIALIZER.get()

    companion object {
        val CODEC: MapCodec<LiquidSeparatingRecipe> = RecordCodecBuilder.mapCodec { i ->
            i.group(
                FluidStack.CODEC.fieldOf("input").forGetter(LiquidSeparatingRecipe::input),
                FluidStack.CODEC.fieldOf("first").forGetter(LiquidSeparatingRecipe::first),
                FluidStack.CODEC.fieldOf("second").forGetter(LiquidSeparatingRecipe::second),
            ).apply(i, ::LiquidSeparatingRecipe)
        }
        val STREAM_CODEC: StreamCodec<RegistryFriendlyByteBuf, LiquidSeparatingRecipe> = StreamCodec.composite(
            FluidStack.STREAM_CODEC, LiquidSeparatingRecipe::input,
            FluidStack.STREAM_CODEC, LiquidSeparatingRecipe::first,
            FluidStack.STREAM_CODEC, LiquidSeparatingRecipe::second,
            ::LiquidSeparatingRecipe,
        )
    }
}

object GsFluidRecipes : MachineFamily() {
    val GENERATOR_FUEL = recipeType<GeneratorFuelRecipe>("generator_fuel")
    val LIQUID_EXTRACTING = recipeType<LiquidExtractingRecipe>("liquid_extracting")
    val LIQUID_SEPARATING = recipeType<LiquidSeparatingRecipe>("liquid_separating")
    val GENERATOR_SERIALIZER = recipeSerializer("generator_fuel", GeneratorFuelRecipe.CODEC, GeneratorFuelRecipe.STREAM_CODEC)
    val EXTRACTING_SERIALIZER = recipeSerializer("liquid_extracting", LiquidExtractingRecipe.CODEC, LiquidExtractingRecipe.STREAM_CODEC)
    val SEPARATING_SERIALIZER = recipeSerializer("liquid_separating", LiquidSeparatingRecipe.CODEC, LiquidSeparatingRecipe.STREAM_CODEC)
}
