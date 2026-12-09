package host.bisquit.foundation.machine.compressor

import com.mojang.serialization.Codec
import com.mojang.serialization.DataResult
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.admin.ChallengeRecipes
import host.bisquit.foundation.machine.MachineRecipe
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.crafting.CraftingInput
import net.minecraft.world.item.crafting.Ingredient
import net.minecraft.world.item.crafting.ShapedRecipePattern
import net.minecraft.world.level.Level
import net.neoforged.neoforge.common.util.RecipeMatcher
import kotlin.jvm.optionals.getOrNull

/** A compressor recipe over the 3x3 compressing grid, shaped or shapeless like crafting. */
sealed class CompressingRecipe(result: ItemStack) : MachineRecipe<CraftingInput>(result) {
    override fun getType() = Compressors.COMPRESSING.get()

    override fun assemble(input: CraftingInput): ItemStack =
        result.copyWithCount(result.count * if (AdminConfig.quickMode.get() && BuiltInRegistries.ITEM.getKey(result.item)
            .path.startsWith("compressed_")) 2 else 1)
}

class ShapedCompressingRecipe(val pattern: ShapedRecipePattern, result: ItemStack) : CompressingRecipe(result) {
    override val ingredients: List<Ingredient> = pattern.ingredients().mapNotNull { it.getOrNull() }
    override fun matches(input: CraftingInput, level: Level) = pattern.matches(input)
    override fun getSerializer() = Compressors.SHAPED.get()

    companion object {
        val CODEC: MapCodec<ShapedCompressingRecipe> = RecordCodecBuilder.mapCodec { instance ->
            instance.group(
                ShapedRecipePattern.MAP_CODEC.forGetter(ShapedCompressingRecipe::pattern),
                MachineRecipe.RESULT_CODEC.fieldOf("result").forGetter(ShapedCompressingRecipe::result),
            ).apply(instance, ::ShapedCompressingRecipe)
        }
        val STREAM_CODEC: StreamCodec<RegistryFriendlyByteBuf, ShapedCompressingRecipe> = StreamCodec.composite(
            ShapedRecipePattern.STREAM_CODEC, ShapedCompressingRecipe::pattern,
            ItemStack.STREAM_CODEC, ShapedCompressingRecipe::result,
            ::ShapedCompressingRecipe,
        )
    }
}

class ShapelessCompressingRecipe(override val ingredients: List<Ingredient>, result: ItemStack) : CompressingRecipe(result) {
    override fun matches(input: CraftingInput, level: Level) =
        ChallengeRecipes.allowSteel(input, result) &&
            input.ingredientCount() == ingredients.size && RecipeMatcher.findMatches(input.items().filterNot(ItemStack::isEmpty), ingredients) != null

    override fun getSerializer() = Compressors.SHAPELESS.get()

    companion object {
        private val INGREDIENTS: Codec<List<Ingredient>> = Ingredient.CODEC.listOf().validate { list ->
            if (list.size in 1..9) DataResult.success(list) else DataResult.error { "A shapeless compressing recipe needs 1 to 9 ingredients" }
        }

        val CODEC: MapCodec<ShapelessCompressingRecipe> = RecordCodecBuilder.mapCodec { instance ->
            instance.group(
                INGREDIENTS.fieldOf("ingredients").forGetter(ShapelessCompressingRecipe::ingredients),
                MachineRecipe.RESULT_CODEC.fieldOf("result").forGetter(ShapelessCompressingRecipe::result),
            ).apply(instance, ::ShapelessCompressingRecipe)
        }
        val STREAM_CODEC: StreamCodec<RegistryFriendlyByteBuf, ShapelessCompressingRecipe> = StreamCodec.composite(
            Ingredient.CONTENTS_STREAM_CODEC.apply(ByteBufCodecs.list()), ShapelessCompressingRecipe::ingredients,
            ItemStack.STREAM_CODEC, ShapelessCompressingRecipe::result,
            ::ShapelessCompressingRecipe,
        )
    }
}
