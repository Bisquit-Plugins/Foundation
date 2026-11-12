package host.bisquit.foundation.admin

import com.mojang.serialization.Codec
import com.mojang.serialization.codecs.RecordCodecBuilder
import host.bisquit.foundation.Foundation
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.item.CreativeModeTab
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.crafting.Ingredient
import net.neoforged.neoforge.common.crafting.ICustomIngredient
import net.neoforged.neoforge.common.crafting.IngredientType
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent
import net.neoforged.neoforge.registries.DeferredRegister
import net.neoforged.neoforge.registries.NeoForgeRegistries

/** Recipe ingredients retain their display stacks while server configuration controls matching. */
data class ConfigIngredient(val ingredient: Ingredient, val option: String, val value: Boolean) : ICustomIngredient {
    override fun test(stack: ItemStack): Boolean {
        val config = when (option) {
            "advanced_rocket_craft" -> AdminConfig.enableAdvancedRocketCraft
            "duplicate_schematic" -> AdminConfig.enableDuplicateSchematic
            else -> return false
        }
        return (if (AdminConfig.SERVER_SPEC.isLoaded) config.get() else config.default) == value && ingredient.test(stack)
    }

    override fun getItems() = ingredient.items.asList().stream()
    override fun isSimple() = false
    override fun getType() = TYPE.get()

    companion object {
        fun onCreativeContents(event: BuildCreativeModeTabContentsEvent) {
            val enabled = if (AdminConfig.SERVER_SPEC.isLoaded) AdminConfig.enableAdvancedRocketCraft.get() else AdminConfig.enableAdvancedRocketCraft.default
            if (enabled) return
            for (id in listOf("schematic_cone", "schematic_body", "schematic_engine", "schematic_booster", "schematic_stabiliser")) {
                event.remove(ItemStack(BuiltInRegistries.ITEM.get(Foundation.id(id))), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS)
            }
        }

        val register = DeferredRegister.create(NeoForgeRegistries.INGREDIENT_TYPES, Foundation.ID)
        private val CODEC = RecordCodecBuilder.mapCodec { instance ->
            instance.group(
                Ingredient.CODEC.fieldOf("ingredient").forGetter(ConfigIngredient::ingredient),
                Codec.STRING.fieldOf("option").forGetter(ConfigIngredient::option),
                Codec.BOOL.fieldOf("value").forGetter(ConfigIngredient::value),
            ).apply(instance, ::ConfigIngredient)
        }
        val TYPE = register.register("config") { -> IngredientType(CODEC) }
    }
}
