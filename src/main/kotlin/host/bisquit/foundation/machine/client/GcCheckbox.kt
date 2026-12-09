package host.bisquit.foundation.machine.client

import host.bisquit.foundation.Foundation
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.AbstractButton
import net.minecraft.client.gui.narration.NarrationElementOutput
import net.minecraft.client.input.InputWithModifiers
import net.minecraft.network.chat.Component
import net.minecraft.util.ARGB

/** Galacticraft's checkbox: a red or green 13 pixel box with its label to the right in [color]; only the box is clickable. */
class GcCheckbox(
    x: Int, y: Int, text: Component, private val color: Int = MachineScreen.TEXT_COLOR,
    private val selected: () -> Boolean, private val press: () -> Unit,
) : AbstractButton(x, y, 13, 13, text) {
    override fun onPress(input: InputWithModifiers) = press()

    override fun updateWidgetNarration(output: NarrationElementOutput) = defaultButtonNarrationText(output)

    override fun extractContents(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, a: Float) {
        graphics.blitGui(TEXTURE, x, y, if (selected()) 33 else 20, if (isHovered && active) 37 else 24, 13, 13)
        graphics.text(Minecraft.getInstance().font, message, x + 16, y + 3, ARGB.opaque(color), false)
    }

    companion object {
        private val TEXTURE = Foundation.id("textures/gui/gui.png")
    }
}
