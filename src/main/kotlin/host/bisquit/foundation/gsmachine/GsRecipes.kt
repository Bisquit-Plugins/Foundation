package host.bisquit.foundation.gsmachine

import com.mojang.datafixers.util.Either
import com.mojang.serialization.Codec
import com.mojang.serialization.DataResult
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import host.bisquit.foundation.machine.MachineFamily
import host.bisquit.foundation.machine.MachineRecipe
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import net.minecraft.resources.Identifier
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.ItemStackTemplate
import net.minecraft.world.item.crafting.Ingredient
import net.minecraft.world.item.crafting.RecipeInput
import net.minecraft.world.level.Level
import net.neoforged.neoforge.common.util.RecipeMatcher
import net.neoforged.neoforge.fluids.FluidStack
import java.util.Optional
import kotlin.jvm.optionals.getOrNull

class MachineInput(val stacks: List<ItemStack>) : RecipeInput {
    override fun getItem(index: Int) = stacks[index]
    override fun size() = stacks.size
}

/**
 * Assembly uses a 3x3 grid whose empty cells are `[]`; rocket assembly matches its twelve occupied component positions
 * shapelessly.
 */
class AssemblyRecipe(val inputs: List<Optional<Ingredient>>, val shaped: Boolean, override val resultTemplate: ItemStackTemplate, val rocket: Boolean) :
    MachineRecipe<MachineInput>(resultTemplate) {
    override fun getType() = if (rocket) GsRecipes.ROCKET_ASSEMBLING.get() else GsRecipes.ASSEMBLING.get()
    override fun getSerializer() = if (rocket) GsRecipes.ROCKET_SERIALIZER.get() else GsRecipes.ASSEMBLY_SERIALIZER.get()
    override val ingredients = inputs.mapNotNull { it.getOrNull() }

    override fun matches(input: MachineInput, level: Level): Boolean {
        if (!shaped) {
            val stacks = input.stacks.filterNot(ItemStack::isEmpty)
            return stacks.size == ingredients.size && RecipeMatcher.findMatches(stacks, ingredients) != null
        }
        if (input.size() != 9 || inputs.size != 9) return false
        return inputs.indices.all { Ingredient.testOptionalIngredient(inputs[it], input.getItem(it)) } ||
            inputs.indices.all { Ingredient.testOptionalIngredient(inputs[it / 3 * 3 + 2 - it % 3], input.getItem(it)) }
    }

    companion object {
        private val EMPTY_CELL: Codec<List<String>> = Codec.STRING.listOf().validate { cell ->
            if (cell.isEmpty()) DataResult.success(cell) else DataResult.error { "An empty assembling cell is written []" }
        }
        private val CELL: Codec<Optional<Ingredient>> = Codec.either(Ingredient.CODEC, EMPTY_CELL).xmap(
            { it.left() },
            { cell -> cell.map { Either.left<Ingredient, List<String>>(it) }.orElseGet { Either.right(emptyList()) } },
        )

        fun codec(rocket: Boolean): MapCodec<AssemblyRecipe> = RecordCodecBuilder.mapCodec { instance ->
            instance.group(
                CELL.listOf().fieldOf("ingredients").forGetter(AssemblyRecipe::inputs),
                Codec.BOOL.optionalFieldOf("shaped", false).forGetter(AssemblyRecipe::shaped),
                ItemStackTemplate.CODEC.fieldOf("result").forGetter(AssemblyRecipe::resultTemplate),
            ).apply(instance) { ingredients, shaped, result -> AssemblyRecipe(ingredients, shaped, result, rocket) }
        }

        fun streamCodec(rocket: Boolean): StreamCodec<RegistryFriendlyByteBuf, AssemblyRecipe> = StreamCodec.composite(
            Ingredient.OPTIONAL_CONTENTS_STREAM_CODEC.apply(ByteBufCodecs.list()), AssemblyRecipe::inputs,
            ByteBufCodecs.BOOL, AssemblyRecipe::shaped,
            ItemStackTemplate.STREAM_CODEC, AssemblyRecipe::resultTemplate,
        ) { ingredients, shaped, result -> AssemblyRecipe(ingredients, shaped, result, rocket) }
    }
}

data class RecyclingOutput(val template: ItemStackTemplate, val chance: Int) {
    val stack: ItemStack get() = template.create()

    companion object {
        val CODEC: Codec<RecyclingOutput> = RecordCodecBuilder.create { instance ->
            instance.group(
                ItemStackTemplate.CODEC.fieldOf("stack").forGetter(RecyclingOutput::template),
                Codec.intRange(0, 100).fieldOf("chance").forGetter(RecyclingOutput::chance),
            ).apply(instance, ::RecyclingOutput)
        }
        val STREAM_CODEC: StreamCodec<RegistryFriendlyByteBuf, RecyclingOutput> = StreamCodec.composite(
            ItemStackTemplate.STREAM_CODEC, RecyclingOutput::template, ByteBufCodecs.VAR_INT, RecyclingOutput::chance, ::RecyclingOutput,
        )
    }
}

data class RecyclingFluid(val id: String, val amount: Int) {
    fun stack() = if (amount <= 0) FluidStack.EMPTY else FluidStack(BuiltInRegistries.FLUID.getValue(Identifier.parse(id)), amount)
    companion object {
        val EMPTY = RecyclingFluid("", 0)
        val CODEC: Codec<RecyclingFluid> = RecordCodecBuilder.create { instance ->
            instance.group(
                Codec.STRING.fieldOf("id").forGetter(RecyclingFluid::id),
                Codec.INT.fieldOf("amount").forGetter(RecyclingFluid::amount),
            ).apply(instance, ::RecyclingFluid)
        }
        val STREAM_CODEC: StreamCodec<RegistryFriendlyByteBuf, RecyclingFluid> = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, RecyclingFluid::id, ByteBufCodecs.VAR_INT, RecyclingFluid::amount, ::RecyclingFluid,
        )
    }
}

class RecyclingRecipe(val input: Ingredient, val count: Int, val outputs: List<RecyclingOutput>, val fluid: RecyclingFluid) :
    MachineRecipe<MachineInput>(outputs.firstOrNull()?.template) {
    override fun matches(input: MachineInput, level: Level) = input.size() == 1 && this.input.test(input.getItem(0)) && input.getItem(0).count >= count
    override val ingredients = listOf(input)
    override fun getType() = GsRecipes.RECYCLING.get()
    override fun getSerializer() = GsRecipes.RECYCLING_SERIALIZER.get()

    companion object {
        val CODEC: MapCodec<RecyclingRecipe> = RecordCodecBuilder.mapCodec { instance ->
            instance.group(
                Ingredient.CODEC.fieldOf("ingredient").forGetter(RecyclingRecipe::input),
                Codec.intRange(1, 64).optionalFieldOf("count", 1).forGetter(RecyclingRecipe::count),
                RecyclingOutput.CODEC.listOf().fieldOf("outputs").forGetter(RecyclingRecipe::outputs),
                RecyclingFluid.CODEC.optionalFieldOf("fluid", RecyclingFluid.EMPTY).forGetter(RecyclingRecipe::fluid),
            ).apply(instance, ::RecyclingRecipe)
        }
        val STREAM_CODEC: StreamCodec<RegistryFriendlyByteBuf, RecyclingRecipe> = StreamCodec.composite(
            Ingredient.CONTENTS_STREAM_CODEC, RecyclingRecipe::input,
            ByteBufCodecs.VAR_INT, RecyclingRecipe::count,
            RecyclingOutput.STREAM_CODEC.apply(ByteBufCodecs.list()), RecyclingRecipe::outputs,
            RecyclingFluid.STREAM_CODEC, RecyclingRecipe::fluid,
            ::RecyclingRecipe,
        )
    }
}

object GsRecipes : MachineFamily() {
    val ASSEMBLING = recipeType<AssemblyRecipe>("assembling")
    val ROCKET_ASSEMBLING = recipeType<AssemblyRecipe>("rocket_assembling")
    val RECYCLING = recipeType<RecyclingRecipe>("recycling")
    val ASSEMBLY_SERIALIZER = recipeSerializer("assembling", AssemblyRecipe.codec(false), AssemblyRecipe.streamCodec(false))
    val ROCKET_SERIALIZER = recipeSerializer("rocket_assembling", AssemblyRecipe.codec(true), AssemblyRecipe.streamCodec(true))
    val RECYCLING_SERIALIZER = recipeSerializer("recycling", RecyclingRecipe.CODEC, RecyclingRecipe.STREAM_CODEC)
}
