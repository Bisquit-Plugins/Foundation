package host.bisquit.foundation.gsmachine

import com.mojang.serialization.Codec
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import host.bisquit.foundation.machine.MachineFamily
import host.bisquit.foundation.machine.MachineRecipe
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.crafting.RecipeInput
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.state.BlockState
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.FluidStackTemplate

class FluidMachineInput(val fluid: FluidStack = FluidStack.EMPTY, val block: BlockState? = null) : RecipeInput {
    override fun size() = 0
    override fun getItem(index: Int): ItemStack = throw IndexOutOfBoundsException(index)
}

class GeneratorFuelRecipe(
    val fuelTemplate: FluidStackTemplate,
    val gas: Boolean,
    val duration: Int,
    val multiplier: Float,
    val alternativeTemplates: List<FluidStackTemplate>,
) : MachineRecipe<FluidMachineInput>() {
    val fuel: FluidStack get() = fuelTemplate.create()
    val alternatives: List<FluidStack> get() = alternativeTemplates.map(FluidStackTemplate::create)

    override fun matches(input: FluidMachineInput, level: Level) = FluidStack.isSameFluidSameComponents(input.fluid, fuelTemplate) ||
        alternativeTemplates.any { FluidStack.isSameFluidSameComponents(input.fluid, it) }
    override fun getType() = GsFluidRecipes.GENERATOR_FUEL.get()
    override fun getSerializer() = GsFluidRecipes.GENERATOR_SERIALIZER.get()

    companion object {
        val CODEC: MapCodec<GeneratorFuelRecipe> = RecordCodecBuilder.mapCodec { i ->
            i.group(
                FluidStackTemplate.CODEC.fieldOf("fuel").forGetter(GeneratorFuelRecipe::fuelTemplate),
                Codec.BOOL.fieldOf("gas").forGetter(GeneratorFuelRecipe::gas),
                Codec.intRange(1, Int.MAX_VALUE).fieldOf("duration").forGetter(GeneratorFuelRecipe::duration),
                Codec.FLOAT.fieldOf("multiplier").forGetter(GeneratorFuelRecipe::multiplier),
                FluidStackTemplate.CODEC.listOf().optionalFieldOf("alternatives", emptyList()).forGetter(GeneratorFuelRecipe::alternativeTemplates),
            ).apply(i, ::GeneratorFuelRecipe)
        }
        val STREAM_CODEC: StreamCodec<RegistryFriendlyByteBuf, GeneratorFuelRecipe> = StreamCodec.composite(
            FluidStackTemplate.STREAM_CODEC, GeneratorFuelRecipe::fuelTemplate,
            ByteBufCodecs.BOOL, GeneratorFuelRecipe::gas,
            ByteBufCodecs.VAR_INT, GeneratorFuelRecipe::duration,
            ByteBufCodecs.FLOAT, GeneratorFuelRecipe::multiplier,
            FluidStackTemplate.STREAM_CODEC.apply(ByteBufCodecs.list()), GeneratorFuelRecipe::alternativeTemplates,
            ::GeneratorFuelRecipe,
        )
    }
}

/** The extractor maps blocks to a renewable fluid source. */
class LiquidExtractingRecipe(val blocks: List<Block>, val fluidTemplate: FluidStackTemplate) :
    MachineRecipe<FluidMachineInput>() {
    val fluid: FluidStack get() = fluidTemplate.create()

    override fun matches(input: FluidMachineInput, level: Level) = input.block?.block in blocks
    override fun getType() = GsFluidRecipes.LIQUID_EXTRACTING.get()
    override fun getSerializer() = GsFluidRecipes.EXTRACTING_SERIALIZER.get()

    companion object {
        val CODEC: MapCodec<LiquidExtractingRecipe> = RecordCodecBuilder.mapCodec { i ->
            i.group(
                BuiltInRegistries.BLOCK.byNameCodec().listOf().fieldOf("blocks").forGetter(LiquidExtractingRecipe::blocks),
                FluidStackTemplate.CODEC.fieldOf("fluid").forGetter(LiquidExtractingRecipe::fluidTemplate),
            ).apply(i, ::LiquidExtractingRecipe)
        }
        val STREAM_CODEC: StreamCodec<RegistryFriendlyByteBuf, LiquidExtractingRecipe> = StreamCodec.composite(
            ByteBufCodecs.registry(Registries.BLOCK).apply(ByteBufCodecs.list()), LiquidExtractingRecipe::blocks,
            FluidStackTemplate.STREAM_CODEC, LiquidExtractingRecipe::fluidTemplate,
            ::LiquidExtractingRecipe,
        )
    }
}

class LiquidSeparatingRecipe(
    val inputTemplate: FluidStackTemplate,
    val firstTemplate: FluidStackTemplate,
    val secondTemplate: FluidStackTemplate,
) : MachineRecipe<FluidMachineInput>() {
    val input: FluidStack get() = inputTemplate.create()
    val first: FluidStack get() = firstTemplate.create()
    val second: FluidStack get() = secondTemplate.create()

    override fun matches(input: FluidMachineInput, level: Level) = FluidStack.isSameFluidSameComponents(input.fluid, inputTemplate)
    override fun getType() = GsFluidRecipes.LIQUID_SEPARATING.get()
    override fun getSerializer() = GsFluidRecipes.SEPARATING_SERIALIZER.get()

    companion object {
        val CODEC: MapCodec<LiquidSeparatingRecipe> = RecordCodecBuilder.mapCodec { i ->
            i.group(
                FluidStackTemplate.CODEC.fieldOf("input").forGetter(LiquidSeparatingRecipe::inputTemplate),
                FluidStackTemplate.CODEC.fieldOf("first").forGetter(LiquidSeparatingRecipe::firstTemplate),
                FluidStackTemplate.CODEC.fieldOf("second").forGetter(LiquidSeparatingRecipe::secondTemplate),
            ).apply(i, ::LiquidSeparatingRecipe)
        }
        val STREAM_CODEC: StreamCodec<RegistryFriendlyByteBuf, LiquidSeparatingRecipe> = StreamCodec.composite(
            FluidStackTemplate.STREAM_CODEC, LiquidSeparatingRecipe::inputTemplate,
            FluidStackTemplate.STREAM_CODEC, LiquidSeparatingRecipe::firstTemplate,
            FluidStackTemplate.STREAM_CODEC, LiquidSeparatingRecipe::secondTemplate,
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
