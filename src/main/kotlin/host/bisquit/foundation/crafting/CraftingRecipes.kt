package host.bisquit.foundation.crafting

import com.mojang.serialization.Codec
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import host.bisquit.foundation.machine.MachineRecipe
import net.minecraft.core.component.DataComponents
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import net.minecraft.resources.Identifier
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.ItemStackTemplate
import net.minecraft.world.item.crafting.Ingredient
import net.minecraft.world.item.crafting.RecipeInput
import net.minecraft.world.level.Level

data class CircuitInput(val stacks: List<ItemStack>) : RecipeInput {
    override fun getItem(index: Int) = stacks[index]
    override fun size() = stacks.size
}

class CircuitFabricatingRecipe(val inputs: List<Ingredient>, override val resultTemplate: ItemStackTemplate) : MachineRecipe<CircuitInput>(resultTemplate) {
    init { require(inputs.size == 5) { "A circuit fabricating recipe needs five ingredients" } }

    /** Plain ingredients refuse stacks with extra components, except the NoPlacing-only custom data LevelUp left behind. */
    override fun matches(input: CircuitInput, level: Level) = input.size() == 5 && inputs.indices.all { index ->
        val ingredient = inputs[index]
        val stack = input.getItem(index)
        ingredient.test(stack) && (ingredient.isCustom || stack.isEmpty || stack.copy().apply {
            if (get(DataComponents.CUSTOM_DATA)?.copyTag()?.keySet() == setOf("NoPlacing")) remove(DataComponents.CUSTOM_DATA)
        }.isComponentsPatchEmpty)
    }

    override val ingredients get() = inputs
    override fun getType() = Fabricators.RECIPES.get()
    override fun getSerializer() = Fabricators.SERIALIZER.get()

    companion object {
        val CODEC: MapCodec<CircuitFabricatingRecipe> = RecordCodecBuilder.mapCodec { instance ->
            instance.group(
                Ingredient.CODEC.listOf().fieldOf("ingredients").forGetter(CircuitFabricatingRecipe::inputs),
                ItemStackTemplate.CODEC.fieldOf("result").forGetter(CircuitFabricatingRecipe::resultTemplate),
            ).apply(instance, ::CircuitFabricatingRecipe)
        }
        val STREAM_CODEC: StreamCodec<RegistryFriendlyByteBuf, CircuitFabricatingRecipe> = StreamCodec.composite(
            Ingredient.CONTENTS_STREAM_CODEC.apply(ByteBufCodecs.list()), CircuitFabricatingRecipe::inputs,
            ItemStackTemplate.STREAM_CODEC, CircuitFabricatingRecipe::resultTemplate,
            ::CircuitFabricatingRecipe,
        )
    }
}

data class WorkbenchInput(val page: Identifier, val stacks: List<ItemStack>) : RecipeInput {
    override fun getItem(index: Int) = stacks[index]
    override fun size() = stacks.size
}

/** Slot numbers are the workbench matrix numbers, starting at one. Unspecified slots must be empty. */
class RocketAssemblerRecipe(val page: Identifier, val inputs: Map<Int, Ingredient>, override val resultTemplate: ItemStackTemplate) :
    MachineRecipe<WorkbenchInput>(resultTemplate) {
    init {
        require(inputs.isNotEmpty() && inputs.keys.all { it in 1..25 }) { "Invalid workbench slot numbers" }
    }

    override fun matches(input: WorkbenchInput, level: Level) = page == input.page &&
        inputs.keys.all { it < input.size() } &&
        (1 until input.size()).all { slot -> inputs[slot]?.test(input.getItem(slot)) ?: input.getItem(slot).isEmpty }

    override val ingredients get() = inputs.toSortedMap().values.toList()
    override fun getType() = Workbenches.RECIPES.get()
    override fun getSerializer() = Workbenches.SERIALIZER.get()

    companion object {
        private val INPUTS = Codec.unboundedMap(Codec.STRING, Ingredient.CODEC).xmap(
            { entries -> entries.mapKeys { it.key.toInt() } },
            { entries: Map<Int, Ingredient> -> entries.mapKeys { it.key.toString() } },
        )
        val CODEC: MapCodec<RocketAssemblerRecipe> = RecordCodecBuilder.mapCodec { instance ->
            instance.group(
                Identifier.CODEC.fieldOf("page").forGetter(RocketAssemblerRecipe::page),
                INPUTS.fieldOf("ingredients").forGetter(RocketAssemblerRecipe::inputs),
                ItemStackTemplate.CODEC.fieldOf("result").forGetter(RocketAssemblerRecipe::resultTemplate),
            ).apply(instance, ::RocketAssemblerRecipe)
        }
        val STREAM_CODEC: StreamCodec<RegistryFriendlyByteBuf, RocketAssemblerRecipe> = StreamCodec.composite(
            Identifier.STREAM_CODEC, RocketAssemblerRecipe::page,
            ByteBufCodecs.map<RegistryFriendlyByteBuf, Int, Ingredient, Map<Int, Ingredient>>(::HashMap, ByteBufCodecs.VAR_INT,
                Ingredient.CONTENTS_STREAM_CODEC, 25), RocketAssemblerRecipe::inputs,
            ItemStackTemplate.STREAM_CODEC, RocketAssemblerRecipe::resultTemplate,
            ::RocketAssemblerRecipe,
        )
    }
}
