package host.bisquit.foundation.compat.jei

import host.bisquit.foundation.Foundation
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder
import mezz.jei.api.gui.drawable.IDrawable
import mezz.jei.api.gui.drawable.IDrawableAnimated.StartDirection
import mezz.jei.api.gui.ingredient.IRecipeSlotsView
import mezz.jei.api.helpers.IGuiHelper
import mezz.jei.api.neoforge.NeoForgeTypes
import mezz.jei.api.recipe.IFocusGroup
import mezz.jei.api.recipe.RecipeIngredientRole
import mezz.jei.api.recipe.RecipeType
import mezz.jei.api.recipe.category.IRecipeCategory
import host.bisquit.foundation.machine.client.blitGui
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.world.item.crafting.RecipeHolder
import net.neoforged.neoforge.fluids.FluidStack

internal class SpaceCategory<T : Any>(
    private val type: RecipeType<T>,
    private val title: Component,
    private val background: IDrawable,
    private val icon: IDrawable,
    private val layout: (IRecipeLayoutBuilder, T) -> Unit,
    private val extras: (GuiGraphicsExtractor, T) -> Unit = { _, _ -> },
    private val recipeId: (T) -> Identifier? = { null },
) : IRecipeCategory<T> {
    override fun getRecipeType() = type
    override fun getTitle() = title
    override fun getWidth() = background.width
    override fun getHeight() = background.height
    override fun getIcon() = icon
    override fun setRecipe(builder: IRecipeLayoutBuilder, recipe: T, focuses: IFocusGroup) = layout(builder, recipe)
    override fun draw(recipe: T, slots: IRecipeSlotsView, graphics: GuiGraphicsExtractor, mouseX: Double, mouseY: Double) {
        background.draw(graphics)
        extras(graphics, recipe)
    }
    override fun getRegistryName(recipe: T) = recipeId(recipe)
    override fun getSourceRecipeIds(recipe: T) = listOfNotNull(recipeId(recipe))
}

/** The id a recipe holder category reports for each of its recipes. */
internal val holderId: (RecipeHolder<*>) -> Identifier = { it.id().identifier() }

internal fun jeiText(key: String) = Component.translatable("jei.foundation.$key")
internal fun texture(name: String) = Foundation.id("textures/gui/$name.png")

internal fun IGuiHelper.region(name: String, u: Int, v: Int, width: Int, height: Int) =
    createDrawable(texture(name), u, v, width, height)

internal fun IGuiHelper.animation(name: String, u: Int, v: Int, width: Int, height: Int, ticks: Int = 70,
    direction: StartDirection = StartDirection.LEFT, inverted: Boolean = false) =
    createAnimatedDrawable(region(name, u, v, width, height), ticks, direction, inverted)

/** GalaxySpace assembles its machine panels from strips in a shared texture atlas. */
internal fun modernBackground(height: Int = 92) = object : IDrawable {
    override fun getWidth() = 176
    override fun getHeight() = height
    override fun draw(graphics: GuiGraphicsExtractor, x: Int, y: Int) {
        val atlas = texture("modern_gui")
        graphics.blitGui(atlas, x, y, 0, 0, 176, 12)
        graphics.blit(RenderPipelines.GUI_TEXTURED, atlas, x, y + 12, 0f, 12f, 176, height - 25, 176, 12, 256, 256)
        graphics.blitGui(atlas, x, y + height - 13, 0, 48, 176, 13)
    }
}

internal fun IRecipeLayoutBuilder.fluid(role: RecipeIngredientRole, x: Int, y: Int, stacks: List<FluidStack>,
    capacity: Int, width: Int = 16, height: Int = 38) =
    addSlot(role, x, y).addIngredients(NeoForgeTypes.FLUID_STACK, stacks)
        .setFluidRenderer(capacity.toLong(), false, width, height)

internal fun IRecipeLayoutBuilder.fluid(role: RecipeIngredientRole, x: Int, y: Int, stack: FluidStack,
    capacity: Int, width: Int = 16, height: Int = 38) = fluid(role, x, y, listOf(stack), capacity, width, height)

/** A GalaxySpace tank is drawn full because one operation's few millibuckets would not show against its capacity. */
internal fun IRecipeLayoutBuilder.modernFluid(gui: IGuiHelper, role: RecipeIngredientRole, x: Int, y: Int, stacks: List<FluidStack>) =
    fluid(role, x, y, stacks, stacks.maxOfOrNull { it.amount }?.coerceAtLeast(1) ?: 1)
    .setBackground(gui.region("modern_gui", 180, 67, 20, 42), -1, -1)
    .setOverlay(gui.region("modern_gui", 200, 67, 20, 42), -1, -1)
