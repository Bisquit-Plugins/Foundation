package host.bisquit.space.suit.client

import host.bisquit.space.map.client.CelestialMapScreen
import host.bisquit.space.suit.suitText
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import kotlin.math.max

/** The original guide prose, with the existing celestial map providing the interactive body catalogue. */
internal class GuideBookScreen : Screen(Component.translatable("item.bisquitspace.guide_book")) {
    private val chapters = listOf("about_addon", "solar_radiation", "atmosphere_pressure", "temp_on_planet")
    private var chapter = chapters.first()
    private var scroll = 0
    private var maxScroll = 0

    override fun init() {
        chapters.forEachIndexed { index, name ->
            addRenderableWidget(Button.builder(suitText("book.page.$name.name")) {
                chapter = name
                scroll = 0
            }.bounds(10, 40 + index * 24, 145, 20).build())
        }
        addRenderableWidget(Button.builder(suitText("book.category.bodies.name")) {
            minecraft?.setScreen(CelestialMapScreen(null))
        }.bounds(10, 40 + chapters.size * 24, 145, 20).build())
    }

    override fun renderBackground(graphics: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float) {
        graphics.fill(0, 0, width, height, 0xFF000000.toInt())
    }

    override fun render(graphics: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float) {
        super.render(graphics, mouseX, mouseY, partialTick)
        graphics.drawString(font, title, 10, 14, -1)
        val text = suitText("book.page.$chapter.text").string.replace("!n", "\n").replace(Regex("!c_[a-z]"), "")
        val lines = font.split(Component.literal(text), max(30, width - 180))
        maxScroll = max(0, lines.size * (font.lineHeight + 2) - (height - 60))
        scroll = scroll.coerceIn(0, maxScroll)
        graphics.enableScissor(165, 40, width - 10, height - 20)
        lines.forEachIndexed { index, line -> graphics.drawString(font, line, 165, 40 + index * (font.lineHeight + 2) - scroll, -1, false) }
        graphics.disableScissor()
    }

    override fun mouseScrolled(mouseX: Double, mouseY: Double, scrollX: Double, scrollY: Double): Boolean {
        scroll = (scroll - scrollY * (font.lineHeight + 2)).toInt().coerceIn(0, maxScroll)
        return true
    }
}
