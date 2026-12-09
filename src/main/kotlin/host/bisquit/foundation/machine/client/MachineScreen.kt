package host.bisquit.foundation.machine.client

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.energy.EnergyBuffer
import host.bisquit.foundation.energy.formatEnergy
import host.bisquit.foundation.fluid.client.FluidClient
import host.bisquit.foundation.machine.MachineBlockEntity
import host.bisquit.foundation.machine.MachineMenu
import host.bisquit.foundation.machine.MachineTank
import host.bisquit.foundation.machine.gui
import net.minecraft.ChatFormatting
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.util.ARGB
import net.minecraft.world.entity.player.Inventory

fun guiTexture(name: String): Identifier = Foundation.id("textures/gui/$name.png")

/** Draws the [width] x [height] part at ([u], [v]) of a 256 x 256 GUI [texture] at ([x], [y]). */
fun GuiGraphicsExtractor.blitGui(texture: Identifier, x: Int, y: Int, u: Int, v: Int, width: Int, height: Int) =
    blit(RenderPipelines.GUI_TEXTURED, texture, x, y, u.toFloat(), v.toFloat(), width, height, 256, 256)

/** Something on a machine screen, placed relative to the screen's top-left corner. */
interface ScreenElement {
    fun draw(graphics: GuiGraphicsExtractor, texture: Identifier, left: Int, top: Int) {}
    fun tooltip(x: Int, y: Int): List<Component>? = null
}

enum class Fill { RIGHT, UP }

/** The part of the GUI texture at ([u], [v]) drawn over ([x], [y]) as far as [fraction]: energy bars, progress arrows, flames. */
class Gauge(
    private val x: Int, private val y: Int, private val u: Int, private val v: Int, private val width: Int, private val height: Int,
    private val fill: Fill = Fill.RIGHT, private val fraction: () -> Float,
) : ScreenElement {
    override fun draw(graphics: GuiGraphicsExtractor, texture: Identifier, left: Int, top: Int) {
        val amount = fraction().coerceIn(0f, 1f)
        when (fill) {
            Fill.RIGHT -> (width * amount).toInt().let { if (it > 0) graphics.blitGui(texture, left + x, top + y, u, v, it, height) }
            Fill.UP -> (height * amount).toInt().let { if (it > 0) graphics.blitGui(texture, left + x, top + y + height - it, u, v + height - it, width, it) }
        }
    }
}

/** A part of the GUI texture shown while [visible]. */
class Sprite(
    private val x: Int, private val y: Int, private val u: Int, private val v: Int, private val width: Int, private val height: Int,
    private val visible: () -> Boolean,
) : ScreenElement {
    override fun draw(graphics: GuiGraphicsExtractor, texture: Identifier, left: Int, top: Int) {
        if (visible()) graphics.blitGui(texture, left + x, top + y, u, v, width, height)
    }
}

/** An area that shows [lines] as a tooltip on hover. */
class InfoRegion(private val x: Int, private val y: Int, private val width: Int, private val height: Int, private val lines: () -> List<Component>) :
    ScreenElement {
    override fun tooltip(x: Int, y: Int) = if (x - this.x in 0 until width && y - this.y in 0 until height) lines() else null
}

/**
 * Base for machine screens. Draws [texture] at the size of the 1.12 GUI, [textureY] pixels down as some 1.12 GUIs
 * did, and the elements added in the subclass's `init` block, at the 1.12 pixel positions. Text goes in
 * [extractLabels] with [text] and [centered]; the title and the inventory label are placed with `titleLabelX`,
 * `titleLabelY` and `inventoryLabelY`.
 */
abstract class MachineScreen<T : MachineBlockEntity>(
    menu: MachineMenu<T>, inventory: Inventory, title: Component, private val texture: Identifier, height: Int = 166,
    private val textureY: Int = 0,
) : AbstractContainerScreen<MachineMenu<T>>(menu, inventory, title, 176, height) {
    protected val machine: T get() = menu.machine
    private val elements = mutableListOf<ScreenElement>()
    private val menuButtons = mutableListOf<MenuButton>()

    protected fun <E : ScreenElement> add(element: E) = element.also { elements += it }

    protected fun gauge(x: Int, y: Int, u: Int, v: Int, width: Int, height: Int, fill: Fill = Fill.RIGHT, fraction: () -> Float) =
        add(Gauge(x, y, u, v, width, height, fill, fraction))

    protected fun sprite(x: Int, y: Int, u: Int, v: Int, width: Int, height: Int, visible: () -> Boolean) =
        add(Sprite(x, y, u, v, width, height, visible))

    protected fun info(x: Int, y: Int, width: Int, height: Int, lines: () -> List<Component>) = add(InfoRegion(x, y, width, height, lines))

    /** The energy bar at ([x], [y]) with the plug icon at ([iconX], [iconY]) and the energy tooltip over the bar. */
    protected fun energyGauge(x: Int, y: Int, u: Int, v: Int, iconX: Int, iconY: Int, iconU: Int, iconV: Int, width: Int = 54, height: Int = 7) {
        val energy = checkNotNull(machine.energy) { "${machine.javaClass.simpleName} has no energy" }
        gauge(x, y, u, v, width, height) { energy.stored.toFloat() / energy.capacity }
        sprite(iconX, iconY, iconU, iconV, 11, 10) { energy.stored > 0 }
        info(x - 1, y - 1, width + 2, height + 2) { energyTooltip(energy) }
    }

    /** The hint on the battery slot whose top-left pixel is at ([x], [y]). */
    protected fun batteryInfo(x: Int, y: Int) = info(x - 1, y - 1, 18, 18) { listOf(gui("battery_slot.0"), gui("battery_slot.1")) }

    /** A fluid-textured gauge growing in [fill]'s direction; reads the menu's full, synced fluid stack. */
    protected fun fluidGauge(x: Int, y: Int, width: Int, height: Int, tank: MachineTank = checkNotNull(machine.fluidTank), fill: Fill = Fill.UP) {
        val gaugeX = x
        val gaugeY = y
        add(object : ScreenElement {
            override fun draw(graphics: GuiGraphicsExtractor, texture: Identifier, left: Int, top: Int) {
                val fluid = tank.fluid
                if (fluid.isEmpty) return
                val (sprite, tint) = FluidClient.still(fluid)
                val fraction = (fluid.amount.toFloat() / tank.capacity).coerceIn(0f, 1f)
                val filledWidth = if (fill == Fill.RIGHT) (width * fraction).toInt() else width
                val filledHeight = if (fill == Fill.UP) (height * fraction).toInt() else height
                if (filledWidth == 0 || filledHeight == 0) return
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, left + x, top + y + height - filledHeight, filledWidth, filledHeight, tint)
            }

            override fun tooltip(x: Int, y: Int): List<Component>? =
                if (x - gaugeX in 0 until width && y - gaugeY in 0 until height) listOf(
                    tank.fluid.hoverName, Component.literal("${tank.fluidAmount} / ${tank.capacity} mB"),
                ) else null
        })
    }

    /** The button that toggles [MachineBlockEntity.disabled]; [label] is read every frame. */
    protected fun disableButton(x: Int, y: Int, width: Int = 76, height: Int = 20, label: () -> Component = ::disableLabel) =
        menuButton(x, y, width, height, MachineMenu.DISABLE_BUTTON, label)

    /** A button that sends [id] to [MachineBlockEntity.pressButton]; [label] is read every frame. */
    protected fun menuButton(x: Int, y: Int, width: Int, height: Int, id: Int, label: () -> Component) {
        menuButtons += MenuButton(x, y, width, height, id, label)
    }

    private fun disableLabel(): Component = gui(if (machine.disabled) "button.enable" else "button.disable")

    override fun init() {
        super.init()
        for (spec in menuButtons) {
            spec.button = addRenderableWidget(
                Button.builder(spec.label()) { minecraft.gameMode?.handleInventoryButtonClick(menu.containerId, spec.id) }
                    .bounds(leftPos + spec.x, topPos + spec.y, spec.width, spec.height).build(),
            )
        }
    }

    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, a: Float) {
        menuButtons.forEach { spec -> spec.button?.message = spec.label() }
        super.extractRenderState(graphics, mouseX, mouseY, a)
        if (!menu.carried.isEmpty || hoveredSlot?.hasItem() == true) return
        elements.firstNotNullOfOrNull { it.tooltip(mouseX - leftPos, mouseY - topPos) }
            ?.let { graphics.setComponentTooltipForNextFrame(font, it, mouseX, mouseY) }
    }

    override fun extractBackground(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, a: Float) {
        super.extractBackground(graphics, mouseX, mouseY, a)
        graphics.blitGui(texture, leftPos, topPos + textureY, 0, 0, imageWidth, imageHeight)
        elements.forEach { it.draw(graphics, texture, leftPos, topPos) }
    }

    /** Draws [text] without a shadow; a [color] without alpha is drawn opaque. */
    protected fun GuiGraphicsExtractor.text(text: Component, x: Int, y: Int, color: Int = TEXT_COLOR) =
        text(font, text, x, y, ARGB.opaque(color), false)

    protected fun GuiGraphicsExtractor.centered(text: Component, x: Int, y: Int, color: Int = TEXT_COLOR) = text(text, x - font.width(text) / 2, y, color)

    private class MenuButton(val x: Int, val y: Int, val width: Int, val height: Int, val id: Int, val label: () -> Component) {
        var button: Button? = null
    }

    companion object {
        const val TEXT_COLOR = 0xFF404040.toInt()

        fun energyTooltip(energy: EnergyBuffer): List<Component> = listOf(
            gui("energy_storage"),
            gui("energy").append(": ${formatEnergy(energy.stored)}").withStyle(ChatFormatting.GREEN),
            gui("max_energy").append(": ${formatEnergy(energy.capacity)}").withStyle(ChatFormatting.RED),
        )
    }
}
