package host.bisquit.foundation.admin

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.machine.compressor.ShapedCompressingRecipe
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.resources.Identifier
import net.minecraft.tags.TagKey
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.ItemStackTemplate
import net.minecraft.world.item.Items
import net.minecraft.world.item.crafting.CraftingInput
import net.minecraft.world.item.crafting.Ingredient
import net.minecraft.world.item.crafting.ShapedRecipePattern
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Blocks

internal object ChallengeRecipes {
    private val steel = TagKey.create(Registries.ITEM, Identifier.parse("c:ingots/steel"))
    private val shaped by lazy {
        listOf(
            ShapedCompressingRecipe(ShapedRecipePattern.of(mapOf('X' to Ingredient.of(Blocks.COBBLESTONE)), "XXX", "XXX", "XXX"), ItemStackTemplate(Blocks.GRAVEL.asItem(), 9)),
            ShapedCompressingRecipe(ShapedRecipePattern.of(mapOf('X' to Ingredient.of(Blocks.GRAVEL)), "XXX", "XXX", "XXX"), ItemStackTemplate(Blocks.SAND.asItem(), 9)),
            ShapedCompressingRecipe(ShapedRecipePattern.of(mapOf('X' to Ingredient.of(Blocks.SAND), 'B' to Ingredient.of(Items.WATER_BUCKET)), "XXX",
                "XBX", "XXX"), ItemStackTemplate(Blocks.CLAY.asItem(), 8)),
            ShapedCompressingRecipe(ShapedRecipePattern.of(mapOf('X' to Ingredient.of(Blocks.SAND), 'F' to Ingredient.of(Items.ROTTEN_FLESH),
                'E' to Ingredient.of(Items.FERMENTED_SPIDER_EYE)), "XFX", "FEF", "XFX"), ItemStackTemplate(Blocks.SOUL_SAND.asItem(), 4)),
            ShapedCompressingRecipe(ShapedRecipePattern.of(mapOf('X' to Ingredient.of(Blocks.STONE), 'B' to Ingredient.of(Items.BLAZE_POWDER)), "XXX",
                "XBX", "XXX"), ItemStackTemplate(Blocks.OBSIDIAN.asItem())),
        )
    }

    fun find(input: CraftingInput, level: Level): ItemStack {
        if (!AdminConfig.challenge(1)) return ItemStack.EMPTY
        shaped.firstOrNull { it.matches(input, level) }?.let { return it.assemble(input) }
        val items = input.items().filterNot(ItemStack::isEmpty)
        if (items.size == 3 && items.count { it.`is`(Items.CHARCOAL) } == 2 && items.count {
            BuiltInRegistries.ITEM.getKey(it.item) in ASTEROID_ROCK
        } == 1) return ItemStack(Items.COAL, 2)
        return ItemStack.EMPTY
    }

    fun allowSteel(input: CraftingInput, result: ItemStack) = !AdminConfig.hardMode.get() || AdminConfig.challenge(1) ||
        BuiltInRegistries.ITEM.getTagOrEmpty(steel).none() || BuiltInRegistries.ITEM.getKey(result.item) != Foundation.id("compressed_steel") ||
        input.items().none { it.`is`(Items.COAL) }

    private val ASTEROID_ROCK = setOf("asteroid_rock", "asteroid_rock_1", "asteroid_rock_2").map(Foundation::id).toSet()
}
