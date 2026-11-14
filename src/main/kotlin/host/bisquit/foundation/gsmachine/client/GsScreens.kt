package host.bisquit.foundation.gsmachine.client

import host.bisquit.foundation.energy.formatEnergy
import host.bisquit.foundation.gsmachine.*
import host.bisquit.foundation.machine.MachineBlockEntity
import host.bisquit.foundation.machine.MachineMenu
import host.bisquit.foundation.machine.client.Gauge
import host.bisquit.foundation.machine.client.GcCheckbox
import host.bisquit.foundation.machine.client.MachineScreen
import host.bisquit.foundation.machine.client.ScreenElement
import host.bisquit.foundation.machine.client.guiTexture
import net.minecraft.ChatFormatting
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.components.EditBox
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.entity.player.Inventory
import net.neoforged.neoforge.network.PacketDistributor

internal fun gsText(key: String) = Component.translatable("gsmachine.$key")

/** GalaxySpace's shared modern GUI atlas, stretched in the same sections as GuiTileBase. */
abstract class GsScreen<T : MachineBlockEntity>(menu: MachineMenu<T>, inventory: Inventory, title: Component,
    private val legacyHeight: Int, private val header: Int = -1, private val upgrades: Boolean = false) :
    MachineScreen<T>(menu, inventory, title, guiTexture("modern_gui"), legacyHeight + 13) {
    init {
        titleLabelX = 15
        titleLabelY = 1
        inventoryLabelX = 15
        inventoryLabelY = legacyHeight - 85
        add(object : ScreenElement {
            override fun draw(graphics: GuiGraphics, texture: ResourceLocation, left: Int, top: Int) {
                fun blit(x: Int, y: Int, u: Int, v: Int, width: Int, height: Int) = graphics.blit(texture, left + x, top + y, u, v, width, height)
                fun stretch(x: Int, y: Int, width: Int, height: Int, u: Float, v: Float, sourceWidth: Int, sourceHeight: Int) =
                    graphics.blit(texture, left + x, top + y, width, height, u, v, sourceWidth, sourceHeight, 256, 256)
                blit(0, 0, 0, if (header < 0) 0 else 149 + 13 * header, 176, 12)
                stretch(0, 12, 176, legacyHeight - 108, 0f, 12f, 176, 12)
                blit(0, legacyHeight - 97, 0, 231, 176, 13)
                blit(0, legacyHeight - 85, 0, 175, 176, 12)
                stretch(0, legacyHeight - 73, 176, 80, 0f, 12f, 176, 12)
                blit(0, legacyHeight, 0, 48, 176, 13)
                if (upgrades) {
                    blit(175, 12, 0, 120, 26, 6)
                    stretch(175, 18, 26, 80, 0f, 126f, 26, 12)
                    blit(175, 96, 0, 141, 26, 7)
                }
                for (slot in menu.slots) {
                    val u = if (slot.x >= 175) 84 else if (slot.index < menu.slots.size - 36 && slot.y >= 83 && slot.x in 23..79) 21 else 0
                    blit(slot.x - 1, slot.y - 1, u, 62, 18, 18)
                }
            }
        })
    }

    protected fun power(x: Int, y: Int, width: Int = 55) {
        sprite(x, y, 180, 56, 9, 8) { true }
        sprite(x + 11, y, 180, 47, 56, 9) { true }
        energyGauge(x + 12, y + 1, 180, 0, x - 1, y, 180, 7, width = width)
    }

    protected fun progress(x: Int, y: Int, width: Int, fraction: () -> Float) {
        sprite(x, y, 181, 109, 8, 15) { true }
        gauge(x, y, 181, 125, width, 15, fraction = fraction)
        info(x, y, width, 15) { listOf(gsText("gui.electric_compressor.desc.0").append(": ${(fraction() * 100).toInt()}%")) }
    }

    /** GalaxySpace's white status line, "Status: " and [state], centered on [x], or wrapped from [x] within [wrap] pixels. */
    protected fun GuiGraphics.status(state: Component, x: Int, y: Int, wrap: Int = 0) {
        val line = gsText("gui.message.status.name").append(": ").append(state)
        if (wrap > 0) drawWordWrap(font, line, x, y, wrap, 0xFFFFFF) else drawString(font, line, x - font.width(line) / 2, y, 0xFFFFFF, false)
    }

    protected fun running(running: Boolean): Component =
        if (running) gsText("gui.status.running.name").withStyle(ChatFormatting.GREEN) else gsText("gui.status.idle.name").withStyle(ChatFormatting.GOLD)

    override fun renderLabels(graphics: GuiGraphics, mouseX: Int, mouseY: Int) {
        graphics.drawString(font, title, titleLabelX, titleLabelY, 0xFFFFFF, false)
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0xFFFFFF, false)
    }
}

class AssemblyScreen(menu: MachineMenu<AssemblyBlockEntity>, inventory: Inventory, title: Component) :
    MachineScreen<AssemblyBlockEntity>(menu, inventory, title, guiTexture(if (menu.machine.rocket) "rocket_assembly" else "modern_gui"),
        if (menu.machine.rocket) 256 else 212) {
    init {
        if (machine.rocket) {
            imageWidth = 204
            titleLabelX = 19
            titleLabelY = 7
            inventoryLabelX = 32
            inventoryLabelY = 165
            add(object : ScreenElement {
                override fun draw(graphics: GuiGraphics, texture: ResourceLocation, left: Int, top: Int) = drawRocketSlots(graphics, texture, left, top)
            })
            sprite(100, 91, 204, 96, 52, 9) { true }
            add(object : ScreenElement {
                override fun draw(graphics: GuiGraphics, texture: ResourceLocation, left: Int, top: Int) {
                    graphics.setColor(0f, 1f, 0f, 1f)
                    Gauge(101, 92, 206, 230, 50, 7) { machine.progress.toFloat() / machine.processTime }.draw(graphics, texture, left, top)
                    graphics.setColor(1f, 1f, 1f, 1f)
                }
            })
            sprite(125, 147, 204, 96, 52, 9) { true }
            sprite(110, 147, 217, 239, 11, 10) { true }
            energyGauge(126, 148, 206, 230, 110, 147, 206, 239, width = 50)
            batteryInfo(183, 142)
        } else {
            add(object : ScreenElement {
                override fun draw(graphics: GuiGraphics, texture: ResourceLocation, left: Int, top: Int) {
                    drawAssemblerBase(graphics, texture, left, top)
                }
            })
            sprite(5, 85, 180, 56, 9, 8) { true }
            sprite(16, 85, 180, 47, 56, 9) { true }
            energyGauge(17, 86, 180, 0, 4, 85, 180, 7)
            gauge(86, 38, 181, 125, 35, 15) { machine.progress.toFloat() / machine.processTime }
            batteryInfo(77, 83)
        }
    }

    /** Slot backgrounds and the colored frames of the rocket parts, the output and the upgrade slots, as GalaxySpace drew them. */
    private fun drawRocketSlots(graphics: GuiGraphics, texture: ResourceLocation, left: Int, top: Int) {
        for (slot in menu.slots) {
            val x = left + slot.x
            val y = top + slot.y
            graphics.blit(texture, x, y, 228, if (slot.index == 0) 185 else 206, 16, 16)
            val player = slot.index >= menu.slots.size - 36
            val output = slot.x == 174 && slot.y == 87
            if (output) {
                graphics.blit(texture, x - 9, y - 9, 215, 144, 34, 34)
                continue
            }
            val tint = when {
                player -> 0xFFFFFF
                slot.y == 35 && slot.x >= 130 -> 0x33FF00
                slot.y == 35 && slot.x == 100 -> 0xFF0000
                else -> 0x00E6FF
            }
            graphics.setColor((tint shr 16) / 255f, (tint shr 8 and 255) / 255f, (tint and 255) / 255f, 1f)
            graphics.blit(texture, x - 2, y - 3, 207, if (slot.y == 35 && slot.x == 100) 203 else 182, 20, 21)
            graphics.setColor(1f, 1f, 1f, 1f)
            if (slot.x == 207) graphics.blit(texture, x - 2, y - 2, 225, 75, 20, 20)
        }
    }

    private fun drawAssemblerBase(graphics: GuiGraphics, texture: ResourceLocation, left: Int, top: Int) {
        graphics.blit(texture, left, top, 0, 0, 176, 12)
        graphics.blit(texture, left, top + 12, 176, 91, 0f, 12f, 176, 12, 256, 256)
        graphics.blit(texture, left, top + 102, 0, 231, 176, 13)
        graphics.blit(texture, left, top + 114, 0, 175, 176, 12)
        graphics.blit(texture, left, top + 126, 176, 80, 0f, 12f, 176, 12, 256, 256)
        graphics.blit(texture, left, top + 199, 0, 48, 176, 13)
        graphics.blit(texture, left + 175, top + 12, 26, 91, 0f, 126f, 26, 12, 256, 256)
        for (slot in menu.slots) graphics.blit(texture, left + slot.x - 1, top + slot.y - 1, if (slot.x == 178) 84 else 0, 62, 18, 18)
    }

    override fun renderLabels(graphics: GuiGraphics, mouseX: Int, mouseY: Int) {
        graphics.drawString(font, title, if (machine.rocket) 19 else 15, if (machine.rocket) 7 else 1, 0xFFFFFF, false)
        graphics.drawString(font, playerInventoryTitle, if (machine.rocket) 32 else 15, if (machine.rocket) 165 else 114, 0xFFFFFF, false)
        val state = if (machine.progress > 0) gsText("gui.status.running.name").withStyle(ChatFormatting.GREEN)
            else gsText("gui.status.idle.name").withStyle(ChatFormatting.GOLD)
        val status = gsText("gui.message.status.name").append(": ").append(state)
        graphics.drawString(font, status, (if (machine.rocket) 140 else 135) - font.width(status) / 2, if (machine.rocket) 137 else 85, 0xFFFFFF, false)
    }
}

class RecyclerScreen(menu: MachineMenu<RecyclerBlockEntity>, inventory: Inventory, title: Component) :
    GsScreen<RecyclerBlockEntity>(menu, inventory, title, 204, 0, true) {
    init {
        power(6, 95)
        batteryInfo(79, 91)
        sprite(127, 38, 180, 67, 20, 42) { true }
        fluidGauge(128, 39, 16, 38)
        sprite(127, 38, 200, 67, 20, 42) { true }
        for (i in 0..3) {
            sprite(44 + i, 49, 203, 114, 4, 4) { true }
            sprite(52 + 4 * i, 66, 203, 130, 4, 5) { machine.progress > 0 }
            sprite(52, 52 + 2 * i, 203, 130, 3, 4) { machine.progress > 0 }
            sprite(81, 50 + 2 * i, 203, 130, 3, 4) { machine.progress > 0 }
        }
        info(44, 49, 41, 22) { listOf(gsText("gui.electric_compressor.desc.0").append(": ${machine.progress * 100 / machine.processTime}%")) }
    }

    override fun renderLabels(graphics: GuiGraphics, mouseX: Int, mouseY: Int) {
        super.renderLabels(graphics, mouseX, mouseY)
        graphics.status(running(machine.progress > 0), 105, 95, 80)
    }
}

class ModernStorageScreen(menu: MachineMenu<ModernStorageBlockEntity>, inventory: Inventory, title: Component) :
    GsScreen<ModernStorageBlockEntity>(menu, inventory, title, 166, 3) {
    init {
        sprite(82, 46, 180, 47, 56, 9) { true }
        gauge(83, 47, 180, 0, 54, 7) { machine.energy.stored.toFloat() / machine.energy.capacity }
        info(82, 46, 56, 9) { energyTooltip(machine.energy) }
    }

    override fun renderLabels(graphics: GuiGraphics, mouseX: Int, mouseY: Int) {
        super.renderLabels(graphics, mouseX, mouseY)
        graphics.centered(Component.literal(formatEnergy(machine.energy.stored)), 112, 25)
        graphics.centered(gsText("gui.message.of.name").append(" ${formatEnergy(machine.energy.capacity)}"), 112, 34)
        graphics.centered(gsText("gui.max_output.desc").append(": ${formatEnergy(machine.energy.maxExtract)}/t"), 116, 62)
    }
}

class HydroponicScreen(menu: MachineMenu<HydroponicBaseBlockEntity>, inventory: Inventory, title: Component) :
    GsScreen<HydroponicBaseBlockEntity>(menu, inventory, title, 225) {
    init {
        power(5, 122)
        batteryInfo(78, 120)
        repeat(machine.moduleLevel) { index -> progress(65, 76 - 22 * index,
            25) { machine.progress(index).toFloat() / HydroponicBaseBlockEntity.PROCESS_TIME } }
        sprite(5, 43, 180, 67, 20, 42) { true }
        fluidGauge(6, 44, 16, 38)
        sprite(5, 43, 200, 67, 20, 42) { true }
    }
}

class AreaScreen(menu: MachineMenu<AreaBlockEntity>, inventory: Inventory, title: Component) :
    GsScreen<AreaBlockEntity>(menu, inventory, title, 204, if (menu.machine.kind == AreaKind.RADIATION) 3 else -1, true) {
    init {
        power(if (machine.kind == AreaKind.RADIATION) 5 else 4, 102)
        disableButton(110, if (machine.kind == AreaKind.GRAVITY) 78 else 64, 50)
    }

    override fun init() {
        super.init()
        val label = gsText(if (machine.kind == AreaKind.GRAVITY) "gui.message.effect_visible.name" else "gui.message.bubble_visible.name")
        addRenderableWidget(GcCheckbox(leftPos + 10, topPos + if (machine.kind == AreaKind.GRAVITY) 80 else 67, label, 0xFFFFFF, { machine.visible }) {
            PacketDistributor.sendToServer(MachineAction(machine.blockPos, 0))
        })
        if (machine.kind == AreaKind.GRAVITY) {
            addRenderableWidget(EditBox(font, leftPos + 110, topPos + 40, 38, 18, gsText("gui.gravity.strength.name")).apply {
                value = machine.strength.toString()
                setResponder { text ->
                    text.toFloatOrNull()?.takeIf(Float::isFinite)?.let { PacketDistributor.sendToServer(MachineAction(machine.blockPos, 1, it)) }
                }
            })
        }
    }

    override fun renderLabels(graphics: GuiGraphics, mouseX: Int, mouseY: Int) {
        super.renderLabels(graphics, mouseX, mouseY)
        val red = { key: String -> gsText(key).withStyle(ChatFormatting.RED) }
        val state = when {
            machine.kind != AreaKind.GRAVITY && machine.redstoneOff -> red("gui.status.off.name")
            machine.kind != AreaKind.GRAVITY && machine.energy.stored <= 0 -> red("gui.message.no_energy.name")
            machine.disabled -> red("gui.status.disabled.name")
            else -> running(machine.hasEnoughEnergyToRun)
        }
        when (machine.kind) {
            AreaKind.GRAVITY -> {
                graphics.status(state, 100, 104, 200)
                graphics.drawString(font, gsText("gui.gravity.strength.name"), 11, 45, 0xFFFFFF, false)
                graphics.drawString(font, gsText("gui.gravity.radius.name").append(" ${machine.radius}"), 11, 65, 0xFFFFFF, false)
            }
            AreaKind.SHIELD -> {
                graphics.status(state, 100, 100, 76)
                graphics.drawString(font, gsText("gui.message.consumption").append(": ${formatEnergy(machine.energy.maxExtract)}/t"), 30, 40, 0xFFFFFF, false)
                graphics.drawString(font, Component.translatable("gsmachine.gui.message.bubble_size", machine.bubbleSize.toInt()), 30, 49, 0xFFFFFF, false)
            }
            AreaKind.RADIATION -> graphics.status(state, 105, 98, 91)
        }
    }
}

class ModificationScreen(menu: MachineMenu<ModificationTableBlockEntity>, inventory: Inventory, title: Component) :
    MachineScreen<ModificationTableBlockEntity>(menu, inventory, title, guiTexture("modification_table"), 204) {
    private val icons = SuitModule.entries.associateWith { it.material().copyWithCount(1) }
    init { inventoryLabelY = 116 }

    override fun renderBg(graphics: GuiGraphics, partialTick: Float, mouseX: Int, mouseY: Int) {
        super.renderBg(graphics, partialTick, mouseX, mouseY)
        val texture = guiTexture("modification_table")
        menu.slots.forEach { graphics.blit(texture, leftPos + it.x - 2, topPos + it.y - 2, 192, 26, 20, 21) }
        SuitModule.forSuit(machine.inventory[0]).forEachIndexed { index, module ->
            val x = leftPos + 40 + 22 * (index / 4)
            val y = topPos + 20 + 22 * (index % 4)
            graphics.blit(texture, x, y, if (module.key in installedModules(machine.inventory[0])) 213 else 192, 196, 20, 20)
            graphics.renderItem(icons.getValue(module), x + 2, y + 2)
            if (mouseX in x until x + 20 && mouseY in y until y + 20) {
                graphics.renderComponentTooltip(font, listOf(gsText("gui.module.${module.key}"), gsText("gui.module.${module.key}.desc"),
                    icons.getValue(module).hoverName), mouseX, mouseY)
            }
        }
    }

    override fun mouseClicked(mouseX: Double, mouseY: Double, button: Int): Boolean {
        SuitModule.forSuit(machine.inventory[0]).forEachIndexed { index, module ->
            val x = leftPos + 40 + 22 * (index / 4)
            val y = topPos + 20 + 22 * (index % 4)
            if (button == 0 && mouseX >= x && mouseX < x + 20 && mouseY >= y && mouseY < y + 20) {
                PacketDistributor.sendToServer(MachineAction(machine.blockPos, module.ordinal))
                return true
            }
        }
        return super.mouseClicked(mouseX, mouseY, button)
    }

    override fun renderLabels(graphics: GuiGraphics, mouseX: Int, mouseY: Int) {
        graphics.drawString(font, title, 86 - font.width(title) / 2, 1, 0xFFFFFF, false)
        graphics.drawString(font, playerInventoryTitle, 15, 116, 0xFFFFFF, false)
        val suit = machine.inventory[0]
        if (suit.isEmpty) graphics.drawWordWrap(font, gsText("gui.module.empty_slot"), 58, 60, 80, 0xFFFFFF)
        else graphics.drawString(font, gsText("gui.module.available_modules").append(" ${SuitModule.sockets(suit) - installedModules(suit).size}"),
            58, 105, 0xFFFFFF, false)
    }
}
