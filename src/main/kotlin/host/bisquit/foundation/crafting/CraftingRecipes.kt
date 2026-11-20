package host.bisquit.foundation.crafting

import com.mojang.serialization.Codec
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import host.bisquit.foundation.machine.MachineRecipe
import net.minecraft.core.NonNullList
import net.minecraft.core.component.DataComponents
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.crafting.Ingredient
import net.minecraft.world.item.crafting.RecipeInput
import net.minecraft.world.level.Level

data class CircuitInput(val stacks: List<ItemStack>) : RecipeInput {
    override fun getItem(index: Int) = stacks[index]
    override fun size() = stacks.size
}

class CircuitFabricatingRecipe(val inputs: List<Ingredient>, result: ItemStack) : MachineRecipe<CircuitInput>(result) {
    init { require(inputs.size == 5) { "A circuit fabricating recipe needs five ingredients" } }

    override fun matches(input: CircuitInput, level: Level) = input.size() == 5 && inputs.indices.all { index ->
        val ingredient = inputs[index]
        val stack = input.getItem(index)
        if (!ingredient.test(stack)) false
        else if (ingredient.isCustom || stack.isEmpty) true
        else {
            val candidate = stack.copy()
            if (candidate.get(DataComponents.CUSTOM_DATA)?.copyTag()?.allKeys == setOf("NoPlacing")) candidate.remove(DataComponents.CUSTOM_DATA)
            ingredient.items.any { ItemStack.isSameItemSameComponents(it, candidate) }
        }
    }
    override fun getIngredients() = NonNullList.of(Ingredient.EMPTY, *inputs.toTypedArray())
    override fun getType() = Fabricators.RECIPES.get()
    override fun getSerializer() = Fabricators.SERIALIZER.get()

    companion object {
        val CODEC: MapCodec<CircuitFabricatingRecipe> = RecordCodecBuilder.mapCodec { instance ->
            instance.group(
                Ingredient.CODEC.listOf().fieldOf("ingredients").forGetter(CircuitFabricatingRecipe::inputs),
                ItemStack.STRICT_CODEC.fieldOf("result").forGetter(CircuitFabricatingRecipe::result),
            ).apply(instance, ::CircuitFabricatingRecipe)
        }
        val STREAM_CODEC: StreamCodec<RegistryFriendlyByteBuf, CircuitFabricatingRecipe> = StreamCodec.composite(
            Ingredient.CONTENTS_STREAM_CODEC.apply(ByteBufCodecs.list()), CircuitFabricatingRecipe::inputs,
            ItemStack.STREAM_CODEC, CircuitFabricatingRecipe::result,
            ::CircuitFabricatingRecipe,
        )
    }
}

data class WorkbenchInput(val page: ResourceLocation, val stacks: List<ItemStack>) : RecipeInput {
    override fun getItem(index: Int) = stacks[index]
    override fun size() = stacks.size
}

/** Slot numbers are the workbench matrix numbers, starting at one. Unspecified slots must be empty. */
class RocketAssemblerRecipe(val page: ResourceLocation, val inputs: Map<Int, Ingredient>, result: ItemStack) :
    MachineRecipe<WorkbenchInput>(result) {
    init {
        require(inputs.isNotEmpty() && inputs.keys.all { it in 1..25 }) { "Invalid workbench slot numbers" }
    }

    override fun matches(input: WorkbenchInput, level: Level) = page == input.page &&
        inputs.keys.all { it < input.size() } &&
        (1 until input.size()).all { (inputs[it] ?: Ingredient.EMPTY).test(input.getItem(it)) }

    override fun getIngredients() = NonNullList.of(Ingredient.EMPTY, *inputs.toSortedMap().values.toTypedArray())
    override fun getType() = Workbenches.RECIPES.get()
    override fun getSerializer() = Workbenches.SERIALIZER.get()

    companion object {
        private val INPUTS = Codec.unboundedMap(Codec.STRING, Ingredient.CODEC).xmap(
            { entries -> entries.mapKeys { it.key.toInt() } },
            { entries: Map<Int, Ingredient> -> entries.mapKeys { it.key.toString() } },
        )
        val CODEC: MapCodec<RocketAssemblerRecipe> = RecordCodecBuilder.mapCodec { instance ->
            instance.group(
                ResourceLocation.CODEC.fieldOf("page").forGetter(RocketAssemblerRecipe::page),
                INPUTS.fieldOf("ingredients").forGetter(RocketAssemblerRecipe::inputs),
                ItemStack.STRICT_CODEC.fieldOf("result").forGetter(RocketAssemblerRecipe::result),
            ).apply(instance, ::RocketAssemblerRecipe)
        }
        val STREAM_CODEC = object : StreamCodec<RegistryFriendlyByteBuf, RocketAssemblerRecipe> {
            override fun decode(buffer: RegistryFriendlyByteBuf): RocketAssemblerRecipe {
                val page = buffer.readResourceLocation()
                val size = buffer.readVarInt()
                require(size in 1..25)
                val inputs = buildMap {
                    repeat(size) { put(buffer.readVarInt(), Ingredient.CONTENTS_STREAM_CODEC.decode(buffer)) }
                }
                return RocketAssemblerRecipe(page, inputs, ItemStack.STREAM_CODEC.decode(buffer))
            }

            override fun encode(buffer: RegistryFriendlyByteBuf, value: RocketAssemblerRecipe) {
                buffer.writeResourceLocation(value.page)
                buffer.writeVarInt(value.inputs.size)
                value.inputs.forEach { (slot, ingredient) ->
                    buffer.writeVarInt(slot)
                    Ingredient.CONTENTS_STREAM_CODEC.encode(buffer, ingredient)
                }
                ItemStack.STREAM_CODEC.encode(buffer, value.result)
            }
        }
    }
}
