package host.bisquit.space.compat.jei

import host.bisquit.space.BisquitSpace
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
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import net.neoforged.neoforge.fluids.FluidStack

internal class SpaceCategory<T : Any>(
    private val type: RecipeType<T>,
    private val title: Component,
    private val background: IDrawable,
    private val icon: IDrawable,
    private val layout: (IRecipeLayoutBuilder, T) -> Unit,
    private val extras: (GuiGraphics, T) -> Unit = { _, _ -> },
    private val recipeId: (T) -> ResourceLocation? = { null },
) : IRecipeCategory<T> {
    override fun getRecipeType() = type
    override fun getTitle() = title
    override fun getWidth() = background.width
    override fun getHeight() = background.height
    override fun getIcon() = icon
    override fun setRecipe(builder: IRecipeLayoutBuilder, recipe: T, focuses: IFocusGroup) = layout(builder, recipe)
    override fun draw(recipe: T, slots: IRecipeSlotsView, graphics: GuiGraphics, mouseX: Double, mouseY: Double) {
        background.draw(graphics)
        extras(graphics, recipe)
    }
    override fun getRegistryName(recipe: T) = recipeId(recipe)
    override fun getSourceRecipeIds(recipe: T) = listOfNotNull(recipeId(recipe))
}

internal fun jeiText(key: String) = Component.translatable("jei.bisquitspace.$key")
internal fun texture(name: String) = BisquitSpace.id("textures/gui/$name.png")

internal fun IGuiHelper.region(name: String, u: Int, v: Int, width: Int, height: Int) =
    createDrawable(texture(name), u, v, width, height)

internal fun IGuiHelper.animation(name: String, u: Int, v: Int, width: Int, height: Int, ticks: Int = 70,
    direction: StartDirection = StartDirection.LEFT, inverted: Boolean = false) =
    createAnimatedDrawable(region(name, u, v, width, height), ticks, direction, inverted)

/** GalaxySpace assembles its machine panels from strips in a shared texture atlas. */
internal fun modernBackground(height: Int = 92) = object : IDrawable {
    override fun getWidth() = 176
    override fun getHeight() = height
    override fun draw(graphics: GuiGraphics, x: Int, y: Int) {
        val atlas = texture("modern_gui")
        graphics.blit(atlas, x, y, 0, 0, 176, 12)
        graphics.blit(atlas, x, y + 12, 176, height - 25, 0f, 12f, 176, 12, 256, 256)
        graphics.blit(atlas, x, y + height - 13, 0, 48, 176, 13)
    }
}

internal fun IRecipeLayoutBuilder.fluid(role: RecipeIngredientRole, x: Int, y: Int, stacks: List<FluidStack>,
    capacity: Int, width: Int = 16, height: Int = 38) =
    addSlot(role, x, y).addIngredients(NeoForgeTypes.FLUID_STACK, stacks)
        .setFluidRenderer(capacity.toLong(), false, width, height)

internal fun IRecipeLayoutBuilder.fluid(role: RecipeIngredientRole, x: Int, y: Int, stack: FluidStack,
    capacity: Int, width: Int = 16, height: Int = 38) = fluid(role, x, y, listOf(stack), capacity, width, height)

/**
 * A GalaxySpace tank, drawn full: one operation's few millibuckets would not show against the machine's capacity, and
 * these categories have no 1.12 layout to follow.
 */
internal fun IRecipeLayoutBuilder.modernFluid(gui: IGuiHelper, role: RecipeIngredientRole, x: Int, y: Int, stacks: List<FluidStack>) =
    fluid(role, x, y, stacks, stacks.maxOfOrNull { it.amount }?.coerceAtLeast(1) ?: 1)
    .setBackground(gui.region("modern_gui", 180, 67, 20, 42), -1, -1)
    .setOverlay(gui.region("modern_gui", 200, 67, 20, 42), -1, -1)
