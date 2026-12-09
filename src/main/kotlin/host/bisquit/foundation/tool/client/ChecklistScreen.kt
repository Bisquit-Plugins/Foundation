package host.bisquit.foundation.tool.client

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.tool.ChecklistPayload
import host.bisquit.foundation.tool.ChecklistState
import host.bisquit.foundation.tool.checklistSections
import host.bisquit.foundation.tool.toolText
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.AbstractButton
import net.minecraft.client.gui.narration.NarrationElementOutput
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.InputWithModifiers
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.network.chat.Component
import net.neoforged.neoforge.client.network.ClientPacketDistributor

internal class ChecklistScreen(initial: ChecklistState) : Screen(Component.translatable("item.foundation.prelaunch_checklist")) {
    private data class Row(val key: String, val text: Component, val children: List<String> = emptyList(), val indent: Int = 0)
    private val checked = initial.checked.toMutableSet()
    private var page = 0
    private val texture = Foundation.id("textures/gui/checklist_book.png")

    override fun init() {
        val level = minecraft.level ?: return
        val rows = checklistSections(level).flatMap { section ->
            listOf(Row(section.id, section.title, section.entries.map { "${section.id}.$it" })) +
                section.entries.map { Row("${section.id}.$it", toolText("checklist.$it.key"), indent = 5) }
        }
        val pages = mutableListOf<MutableList<Row>>(mutableListOf())
        var pageY = 25
        for (row in rows) {
            val height = font.split(row.text, 100).size * font.lineHeight + font.lineHeight / 2
            if (pageY + height > 152 && pages.last().isNotEmpty()) {
                pages += mutableListOf<Row>()
                pageY = 25
            }
            pages.last() += row
            pageY += height
        }
        page = page.coerceIn(pages.indices)
        val left = (width - 192) / 2
        var rowY = 25
        pages[page].forEach { row ->
            val height = font.split(row.text, 100).size * font.lineHeight
            addRenderableWidget(object : AbstractButton(left + 34 + row.indent, rowY, 112, height, row.text) {
                override fun onPress(input: InputWithModifiers) {
                    val selected = row.key !in checked
                    (listOf(row.key) + row.children).forEach { if (selected) checked.add(it) else checked.remove(it) }
                    ClientPacketDistributor.sendToServer(ChecklistPayload(ChecklistState(checked.toSet())))
                }
                override fun extractContents(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, a: Float) {
                    val selected = row.key in checked
                    graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x, y - if (selected) 7 else 0, (194 + if (isHoveredOrFocused) 12 else 0).toFloat(),
                        if (selected) 9f else 0f, if (selected) 12 else 9, if (selected) 16 else 9, 256, 256)
                    graphics.textWithWordWrap(font, message, x + 12, y, 100, 0xFF050505.toInt(), false)
                }
                override fun updateWidgetNarration(output: NarrationElementOutput) { defaultButtonNarrationText(output) }
            })
            rowY += height + font.lineHeight / 2
        }
        if (page > 0) addRenderableWidget(PageArrow(left + 38, false) { page--; rebuildWidgets() })
        if (page < pages.lastIndex) addRenderableWidget(PageArrow(left + 120, true) { page++; rebuildWidgets() })
    }

    override fun extractBackground(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, a: Float) {
        graphics.blit(RenderPipelines.GUI_TEXTURED, texture, (width - 192) / 2, 2, 0f, 0f, 192, 192, 256, 256)
    }

    private inner class PageArrow(x: Int, private val forward: Boolean, private val action: () -> Unit) : AbstractButton(x, 156, 23, 13,
        Component.literal(if (forward) ">" else "<")) {
        override fun onPress(input: InputWithModifiers) = action()
        override fun extractContents(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, a: Float) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, if (isHoveredOrFocused) 23f else 0f, if (forward) 192f else 205f, 23, 13, 256, 256)
        }
        override fun updateWidgetNarration(output: NarrationElementOutput) { defaultButtonNarrationText(output) }
    }
}
