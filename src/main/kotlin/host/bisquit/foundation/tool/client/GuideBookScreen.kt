package host.bisquit.foundation.tool.client

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.space.CelestialBodies
import host.bisquit.foundation.space.CelestialBody
import host.bisquit.foundation.space.celestialBodies
import host.bisquit.foundation.space.childrenOf
import host.bisquit.foundation.space.displayName
import host.bisquit.foundation.tool.GuidePage
import host.bisquit.foundation.tool.guidePages
import host.bisquit.foundation.tool.toolText
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.client.resources.language.I18n
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.locale.Language
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.resources.ResourceKey
import net.minecraft.util.FormattedCharSequence
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.crafting.display.ShapedCraftingRecipeDisplay
import net.minecraft.world.item.crafting.display.ShapelessCraftingRecipeDisplay
import net.minecraft.world.item.crafting.display.SlotDisplayContext
import kotlin.math.max
import kotlin.math.min

internal class GuideBookScreen : Screen(Component.translatable("item.foundation.guide_book")) {
    private var category: String? = null
    private var selected: GuidePage? = null
    private var scroll = 0
    private var maxScroll = 0
    private var body: ResourceKey<CelestialBody>? = null
    private val scale get() = min(1f, min(width / 450f, height / 250f))
    private val left get() = (width - 450 * scale) / 2f
    private val top get() = (height - 250 * scale) / 2f
    private var pageView: PageView? = null
    private var bodyView: BodyView? = null

    /** A page's wrapped text and recipe, resolved once per page and layout. */
    private class PageView(val page: GuidePage, val title: Component, val lines: List<FormattedCharSequence>, val textX: Int, val textY: Int,
        val recipe: RecipeView?)
    private class RecipeView(val width: Int, val inputs: List<ItemStack>, val result: ItemStack)
    private class BodyView(val key: ResourceKey<CelestialBody>, val title: Component, val icon: Identifier?, val description: Component,
        val resources: List<ItemStack>)

    /** Drops resolved pages, for a new layout or changed recipes. */
    fun invalidate() {
        pageView = null
        bodyView = null
    }

    private fun title(page: GuidePage): Component = when {
        page.item != null -> ItemStack(BuiltInRegistries.ITEM.getValue(Foundation.id(page.item))).hoverName
        page.system != null -> ResourceKey.create(CelestialBodies.REGISTRY, Foundation.id(page.system)).displayName
        else -> Component.translatableWithFallback("tool.foundation.${page.title}", page.id.replace('_', ' '))
    }

    override fun init() {
        invalidate()
        if (category != null) addRenderableWidget(Button.builder(toolText("book.button.back.name")) {
            when {
                body != null -> body = null
                selected != null -> selected = null
                else -> category = null
            }
            scroll = 0
            rebuildWidgets()
        }.bounds(25, 16, 75, 18).build())
        val currentCategory = category
        if (currentCategory == null) {
            listOf("general", "bodies", "blocks", "items", "mechanics").forEachIndexed { index, name ->
                addRenderableWidget(Button.builder(toolText("book.category.$name.name")) {
                    category = name
                    scroll = 0
                    rebuildWidgets()
                }.bounds(40 + index % 3 * 125, 60 + index / 3 * 60, 120, 30).build())
            }
            return
        }
        val page = selected
        if (page == null) {
            val pages = guidePages.filter { it.category == currentCategory }.sortedBy { title(it).string }
            maxScroll = max(0, pages.size - 8)
            scroll = scroll.coerceIn(0, maxScroll)
            pages.drop(scroll).take(8).forEachIndexed { index, entry ->
                addRenderableWidget(Button.builder(title(entry)) {
                    selected = entry
                    scroll = 0
                    rebuildWidgets()
                }.bounds(40, 43 + index * 22, 355, 20).build())
            }
        } else if (page.system != null) {
            val level = minecraft.level ?: return
            val registry = level.registryAccess().celestialBodies
            val systemKey = ResourceKey.create(CelestialBodies.REGISTRY, Foundation.id(page.system))
            val root = body ?: systemKey
            val children = registry.childrenOf(root).flatMap { if (it.value().kind == CelestialBody.Kind.STAR) registry.childrenOf(it.key()) else listOf(it) }
            maxScroll = max(0, children.size - 7)
            scroll = scroll.coerceIn(0, maxScroll)
            children.drop(scroll).take(7).forEachIndexed { index, entry ->
                addRenderableWidget(Button.builder(entry.key().displayName) {
                    body = entry.key()
                    scroll = 0
                    rebuildWidgets()
                }.bounds(40, 45 + index * 23, 160, 20).build())
            }
        }
    }

    override fun extractBackground(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, a: Float) {}

    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, a: Float) {
        graphics.pose().pushMatrix()
        graphics.pose().translate(left, top)
        graphics.pose().scale(scale, scale)
        graphics.blit(RenderPipelines.GUI_TEXTURED, TABLET, 0, 0, 0f, 0f, 450, 250, 400, 256, 512, 256)
        val mx = ((mouseX - left) / scale).toInt()
        val my = ((mouseY - top) / scale).toInt()
        super.extractRenderState(graphics, mx, my, a)
        val page = selected
        if (page != null) {
            if (page.system != null) {
                graphics.centeredText(font, title(page), 250, 22, -1)
                renderBody(graphics, page)
            } else renderPage(graphics, page, mx, my, mouseX, mouseY)
        }
        graphics.pose().popMatrix()
    }

    private fun pageView(page: GuidePage): PageView {
        pageView?.takeIf { it.page == page }?.let { return it }
        val textY = if (page.picture == "about_addon") 100 else 48
        val textX = if (page.picture != null && page.picture != "about_addon") 120 else 40
        val textWidth = if (page.recipeType != null) 210 else 400 - textX
        val text = if (page.textLines.isEmpty()) legacyText(page.text) else page.textLines.joinToString("\n")
        return PageView(page, title(page), font.split(Component.literal(text), textWidth), textX, textY, recipeView(page)).also { pageView = it }
    }

    /** The first synced crafting-grid recipe of the page's type that makes its item, as shown by its recipe display. */
    private fun recipeView(page: GuidePage): RecipeView? {
        val level = minecraft.level ?: return null
        val item = BuiltInRegistries.ITEM.getValue(Foundation.id(page.item ?: return null))
        val context = SlotDisplayContext.fromLevel(level)
        val displays = ToolClient.recipes.values().asSequence()
            .filter { BuiltInRegistries.RECIPE_TYPE.getKey(it.value().type).toString() == page.recipeType }
            .flatMap { it.value().display() }
            .filter { it.result().resolveForFirstStack(context).`is`(item) }
        return displays.firstNotNullOfOrNull { display ->
            when (display) {
                is ShapedCraftingRecipeDisplay -> display.width() to display.ingredients()
                is ShapelessCraftingRecipeDisplay -> 3 to display.ingredients()
                else -> null
            }
        }?.let { (width, ingredients) -> RecipeView(width, ingredients.take(9).map { it.resolveForFirstStack(context) }, ItemStack(item)) }
    }

    /** Draws in the tablet's coordinates; [screenX] and [screenY] are the mouse on screen, for tooltips drawn after the frame. */
    private fun renderPage(graphics: GuiGraphicsExtractor, page: GuidePage, mouseX: Int, mouseY: Int, screenX: Int, screenY: Int) {
        val view = pageView(page)
        graphics.centeredText(font, view.title, 250, 22, -1)
        when (page.picture) {
            null -> {}
            "about_addon" -> graphics.blit(RenderPipelines.GUI_TEXTURED, MENU, 100, 44, 250f, 5f, 180, 50, 180, 50, 512, 512)
            else -> {
                graphics.blit(RenderPipelines.GUI_TEXTURED, STAR_BACKGROUND, 40, 50, 0f, 0f, 70, 90, 256, 256, 256, 256)
                when (page.picture) {
                    "solar_radiation" -> graphics.blit(RenderPipelines.GUI_TEXTURED, GUI, 65, 60, 65f, 0f, 16, 61, 16, 56, 256, 256)
                    "atmosphere_pressure" -> graphics.blit(RenderPipelines.GUI_TEXTURED, GUI, 45, 70, 0f, 0f, 60, 16, 64, 16, 256, 256)
                    "temp_on_planet" -> graphics.blit(RenderPipelines.GUI_TEXTURED, GUI, 45, 65, 0f, 16f, 60, 28, 64, 28, 256, 256)
                }
            }
        }
        val visible = (220 - view.textY) / (font.lineHeight + 2)
        maxScroll = max(0, view.lines.size - visible)
        scroll = scroll.coerceIn(0, maxScroll)
        for (index in 0 until min(visible, view.lines.size - scroll)) {
            graphics.text(font, view.lines[scroll + index], view.textX, view.textY + index * (font.lineHeight + 2), -1, false)
        }
        val recipe = view.recipe ?: return
        recipe.inputs.forEachIndexed { index, stack ->
            val x = 285 + index % recipe.width * 25
            val y = 80 + index / recipe.width * 25
            graphics.blit(RenderPipelines.GUI_TEXTURED, TABLET, x - 2, y - 2, 452f, 94f, 20, 20, 20, 20, 576, 250)
            graphics.item(stack, x, y)
            if (!stack.isEmpty && mouseX in x..x + 16 && mouseY in y..y + 16) graphics.setTooltipForNextFrame(font, stack, screenX, screenY)
        }
        graphics.item(recipe.result, 310, 170)
    }

    private fun bodyView(page: GuidePage): BodyView? {
        val registry = minecraft.level?.registryAccess()?.celestialBodies ?: return null
        val selected = body ?: registry.childrenOf(ResourceKey.create(CelestialBodies.REGISTRY, Foundation.id(page.system
            ?: return null))).firstOrNull()?.key() ?: return null
        bodyView?.takeIf { it.key == selected }?.let { return it }
        val value = registry.getValue(selected) ?: return null
        val prefix = when (page.system) { "sol_system" -> "sol"; "barnards_system" -> "barnards"; "proxima_system" -> "proxima"; else -> "tauceti" }
        val oldId = selected.identifier().path
        val description = legacyText(if (value.kind == CelestialBody.Kind.STAR) "book.page.star.$oldId.desc" else "book.page.solarsystem.$prefix.$oldId")
        val resources = guideResources[oldId].orEmpty().map { ItemStack(BuiltInRegistries.ITEM.getValue(Foundation.id(it))) }
        return BodyView(selected, selected.displayName, value.icon, Component.literal(description), resources).also { bodyView = it }
    }

    private fun renderBody(graphics: GuiGraphicsExtractor, page: GuidePage) {
        val view = bodyView(page) ?: return
        view.icon?.let { graphics.blit(RenderPipelines.GUI_TEXTURED, it, 250, 50, 0f, 0f, 70, 70, 16, 16, 16, 16) }
        graphics.centeredText(font, view.title, 290, 126, -1)
        graphics.textWithWordWrap(font, view.description, 215, 145, 180, -1, false)
        view.resources.forEachIndexed { index, stack -> graphics.item(stack, 215 + index % 9 * 20, 190 + index / 9 * 20) }
    }

    private fun onTablet(event: MouseButtonEvent) = MouseButtonEvent((event.x - left) / scale, (event.y - top) / scale, event.buttonInfo())
    override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean) = super.mouseClicked(onTablet(event), doubleClick)
    override fun mouseReleased(event: MouseButtonEvent) = super.mouseReleased(onTablet(event))
    override fun mouseScrolled(mouseX: Double, mouseY: Double, scrollX: Double, scrollY: Double): Boolean {
        scroll = (scroll - scrollY.toInt()).coerceIn(0, maxScroll)
        if (selected == null || selected?.system != null) rebuildWidgets()
        return true
    }

    private fun legacyText(key: String): String {
        val translated = "tool.foundation.$key"
        if (!Language.getInstance().has(translated)) return ""
        return I18n.get(translated).replace("!n", "\n").replace("!c_o", "§6").replace("!c_w", "§f").replace("!c_r", "§c").replace("!c_y",
            "§e").replace("!c_g", "§a")
    }
}

private val TABLET = Foundation.id("textures/gui/tablet_ac.png")
private val MENU = Foundation.id("textures/gui/guimenu.png")
private val STAR_BACKGROUND = Foundation.id("textures/gui/book/star_bg.png")
private val GUI = Foundation.id("textures/gui/gui_ac.png")

private val guideResources = mapOf(
    "mercury" to listOf("mercury_nickel_ore", "mercury_iron_ore", "mercury_magnesium_ore"),
    "venus" to listOf("venus_aluminum_ore", "venus_copper_ore", "venus_galena_ore", "venus_quartz_ore", "venus_silicon_ore", "venus_tin_ore",
        "venus_solar_ore"),
    "moon" to listOf("moon_copper_ore", "moon_tin_ore", "moon_cheese_ore", "moon_sapphire_ore"),
    "mars" to listOf("mars_copper_ore", "mars_tin_ore", "mars_desh_ore", "mars_iron_ore", "mars_diamond_ore", "mars_gold_ore", "mars_coal_ore",
        "mars_redstone_ore", "mars_silicon_ore", "mars_aluminum_ore"),
    "ceres" to listOf("ceres_dolomite_ore", "ceres_meteoriciron_ore"),
    "asteroids" to listOf("asteroid_aluminum_ore", "asteroid_ilmenite_ore", "asteroid_iron_ore", "silicon_ore", "meteoric_iron_block"),
    "io" to listOf("io_copper_ore", "io_sulfur_ore", "io_volcanic_ore"),
    "europa" to listOf("europa_brown_ice", "europa_emerald_ore", "europa_silicon_ore", "europa_aluminum_ore"),
    "ganymede" to listOf("ganymede_magnesium_ore", "ganymede_titanium_ore"),
    "callisto" to listOf("callisto_cobalt_ore"),
    "enceladus" to listOf("enceladus_coal_ore", "enceladus_crystal"),
    "titan" to listOf("methane_canister"),
    "miranda" to listOf("miranda_iron_ore", "miranda_dolomite_ore"),
    "kuiper_belt" to listOf("cobalt_ore", "nickel_ore", "uranium_ore"),
    "proxima_b" to listOf("proxima_b_gold_ore", "proxima_b_tin_ore", "proxima_b_copper_ore", "proxima_b_coal_ore", "proxima_b_silicon_ore",
        "proxima_b_diamond_ore"),
)
