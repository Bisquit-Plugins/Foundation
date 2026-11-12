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
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.resources.language.I18n
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceKey
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.crafting.ShapedRecipe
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

    private fun title(page: GuidePage): Component = when {
        page.item != null -> BuiltInRegistries.ITEM.get(Foundation.id(page.item)).description
        page.system != null -> ResourceKey.create(CelestialBodies.REGISTRY, Foundation.id(page.system)).displayName
        else -> Component.translatableWithFallback("tool.foundation.${page.title}", page.id.replace('_', ' '))
    }

    override fun init() {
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
            val level = minecraft?.level ?: return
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

    override fun renderBackground(graphics: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float) {}

    override fun render(graphics: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float) {
        graphics.pose().pushPose()
        graphics.pose().translate(left, top, 0f)
        graphics.pose().scale(scale, scale, 1f)
        graphics.blit(Foundation.id("textures/gui/tablet_ac.png"), 0, 0, 450, 250, 0f, 0f, 400, 256, 512, 256)
        val mx = ((mouseX - left) / scale).toInt()
        val my = ((mouseY - top) / scale).toInt()
        super.render(graphics, mx, my, partialTick)
        val page = selected
        if (page != null) {
            graphics.drawCenteredString(font, title(page), 250, 22, -1)
            if (page.system != null) renderBody(graphics, page) else renderPage(graphics, page, mx, my)
        }
        graphics.pose().popPose()
    }

    private fun renderPage(graphics: GuiGraphics, page: GuidePage, mouseX: Int, mouseY: Int) {
        var textY = 48
        if (page.picture != null) {
            when (page.picture) {
                "about_addon" -> {
                    graphics.blit(Foundation.id("textures/gui/guimenu.png"), 100, 44, 180, 50, 250f, 5f, 180, 50, 512, 512)
                    textY = 100
                }
                else -> {
                    graphics.blit(Foundation.id("textures/gui/book/star_bg.png"), 40, 50, 70, 90, 0f, 0f, 256, 256, 256, 256)
                    val gui = Foundation.id("textures/gui/gui_ac.png")
                    when (page.picture) {
                        "solar_radiation" -> graphics.blit(gui, 65, 60, 16, 61, 65f, 0f, 16, 56, 256, 256)
                        "atmosphere_pressure" -> graphics.blit(gui, 45, 70, 60, 16, 0f, 0f, 64, 16, 256, 256)
                        "temp_on_planet" -> graphics.blit(gui, 45, 65, 60, 28, 0f, 16f, 64, 28, 256, 256)
                    }
                }
            }
        }
        val textX = if (page.picture != null && page.picture != "about_addon") 120 else 40
        val textWidth = if (page.recipeType != null) 210 else 400 - textX
        val text = if (page.textLines.isEmpty()) legacyText(page.text) else page.textLines.joinToString("\n")
        val lines = font.split(Component.literal(text), textWidth)
        val visible = (220 - textY) / (font.lineHeight + 2)
        maxScroll = max(0, lines.size - visible)
        scroll = scroll.coerceIn(0, maxScroll)
        lines.drop(scroll).take(visible).forEachIndexed { index, line -> graphics.drawString(font, line, textX, textY + index * (font.lineHeight + 2),
            -1, false) }
        val level = minecraft?.level ?: return
        val itemId = page.item ?: return
        val item = BuiltInRegistries.ITEM.get(Foundation.id(itemId))
        val recipe = level.recipeManager.recipes.map { it.value() }.firstOrNull {
            BuiltInRegistries.RECIPE_TYPE.getKey(it.type).toString() == page.recipeType && it.getResultItem(level.registryAccess()).`is`(item)
        } ?: return
        val inputs = recipe.ingredients
        val recipeWidth = (recipe as? ShapedRecipe)?.width ?: 3
        inputs.take(9).forEachIndexed { index, ingredient ->
            val x = 285 + index % recipeWidth * 25
            val y = 80 + index / recipeWidth * 25
            graphics.blit(Foundation.id("textures/gui/tablet_ac.png"), x - 2, y - 2, 20, 20, 452f, 94f, 20, 20, 576, 250)
            val stack = ingredient.items.firstOrNull() ?: ItemStack.EMPTY
            graphics.renderItem(stack, x, y)
            if (!stack.isEmpty && mouseX in x..x + 16 && mouseY in y..y + 16) graphics.renderTooltip(font, stack, mouseX, mouseY)
        }
        graphics.renderItem(ItemStack(item), 310, 170)
    }

    private fun renderBody(graphics: GuiGraphics, page: GuidePage) {
        val registry = minecraft?.level?.registryAccess()?.celestialBodies ?: return
        val selected = body ?: registry.childrenOf(ResourceKey.create(CelestialBodies.REGISTRY, Foundation.id(page.system
            ?: return))).firstOrNull()?.key() ?: return
        val value = registry.get(selected) ?: return
        value.icon?.let { graphics.blit(it, 250, 50, 70, 70, 0f, 0f, 16, 16, 16, 16) }
        graphics.drawCenteredString(font, selected.displayName, 290, 126, -1)
        val prefix = when (page.system) { "sol_system" -> "sol"; "barnards_system" -> "barnards"; "proxima_system" -> "proxima"; else -> "tauceti" }
        val oldId = selected.location().path
        val description = legacyText(if (value.kind == CelestialBody.Kind.STAR) "book.page.star.$oldId.desc" else "book.page.solarsystem.$prefix.$oldId")
        graphics.drawWordWrap(font, Component.literal(description), 215, 145, 180, -1)
        val resources = guideResources[oldId].orEmpty()
        resources.forEachIndexed { index, id -> graphics.renderItem(ItemStack(BuiltInRegistries.ITEM.get(Foundation.id(id))), 215 + index % 9 * 20,
            190 + index / 9 * 20) }
    }

    override fun mouseClicked(mouseX: Double, mouseY: Double, button: Int) = super.mouseClicked((mouseX - left) / scale, (mouseY - top) / scale, button)
    override fun mouseReleased(mouseX: Double, mouseY: Double, button: Int) = super.mouseReleased((mouseX - left) / scale, (mouseY - top) / scale, button)
    override fun mouseScrolled(mouseX: Double, mouseY: Double, scrollX: Double, scrollY: Double): Boolean {
        scroll = (scroll - scrollY.toInt()).coerceIn(0, maxScroll)
        if (selected == null || selected?.system != null) rebuildWidgets()
        return true
    }

    private fun legacyText(key: String): String {
        val translated = "tool.foundation.$key"
        if (!I18n.exists(translated)) return ""
        return I18n.get(translated).replace("!n", "\n").replace("!c_o", "§6").replace("!c_w", "§f").replace("!c_r", "§c").replace("!c_y",
            "§e").replace("!c_g", "§a")
    }
}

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
    "enceladus" to listOf("enceladus_coal_ore", "enceladus_crystal"),
    "titan" to listOf("methane_canister"),
    "miranda" to listOf("miranda_iron_ore", "miranda_dolomite_ore"),
    "kuiper_belt" to listOf("cobalt_ore", "nickel_ore", "uranium_ore"),
    "proxima_b" to listOf("proxima_b_gold_ore", "proxima_b_tin_ore", "proxima_b_copper_ore", "proxima_b_coal_ore", "proxima_b_silicon_ore",
        "proxima_b_diamond_ore"),
)
