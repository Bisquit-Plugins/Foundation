package host.bisquit.foundation.tool.client

import host.bisquit.foundation.Foundation
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.AbstractButton
import net.minecraft.client.gui.components.AbstractWidget
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.PlainTextButton
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.narration.NarrationElementOutput
import net.minecraft.client.gui.screens.TitleScreen
import net.minecraft.client.input.InputWithModifiers
import net.minecraft.client.renderer.texture.CubemapTextureProvider
import net.minecraft.client.renderer.texture.TextureContents
import net.minecraft.client.renderer.texture.TextureProvider
import net.minecraft.client.renderer.texture.TextureResources
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.contents.TranslatableContents
import net.minecraft.resources.Identifier
import net.minecraft.server.packs.resources.ResourceManager
import net.neoforged.fml.ModList
import net.neoforged.neoforge.common.ModConfigSpec

internal object ToolClientConfig {
    private val builder = ModConfigSpec.Builder()
    val newMenu = builder.translation("tool.foundation.gc.configgui.enableNewMenu").define("enableNewMenu", true)
    val lastMultiplayer = builder.comment("Whether Multiplayer, not Singleplayer, was the last world list opened from the menu")
        .define("lastMultiplayer", false)
    val SPEC: ModConfigSpec = builder.build()
}

/**
 * The space panorama with the menu buttons in a dock above a footer bar holding the version lines and the copyright,
 * retaining vanilla's buttons, their actions and multiplayer restrictions. The space panorama takes the vanilla cube map's
 * place while this screen is open.
 */
internal class GalaxyMainMenu : TitleScreen() {
    private val version = "v" + ModList.get().getModFileById(Foundation.ID).versionString()
    private var dock = Dock(0, 0, 0, 0)

    /** The dock's frame; [wordmark] is the width taken by the name and version, 0 when they do not fit. */
    private data class Dock(val x: Int, val y: Int, val width: Int, val wordmark: Int)

    override fun init() {
        super.init()
        val buttons = mutableMapOf<String, Button>()
        for (widget in children().filterIsInstance<AbstractWidget>()) {
            val key = (widget.message.contents as? TranslatableContents)?.key
            when {
                widget is PlainTextButton -> widget.y = height - (FOOTER + 8) / 2 - 1
                widget.height != 20 -> {}
                widget is Button && key != null && key in ORDER -> buttons[key] = widget
                else -> widget.isVisible = false
            }
        }
        buttons.values.forEach(::removeWidget)
        val ordered = ORDER.mapNotNull(buttons::get)
        val wordmark = maxOf(font.width(NAME), font.width(version)) + 13
        fun widthOf(padding: Int, mark: Int) =
            16 + mark + ordered.sumOf { font.width(it.message) + 2 * padding } + GAP * (ordered.size - 1)
        val (padding, mark) = listOf(10 to wordmark, 10 to 0, 4 to 0).firstOrNull { (padding, mark) -> widthOf(padding, mark) <= width - 8 }
            ?: (4 to 0)
        val dockWidth = widthOf(padding, mark)
        dock = Dock((width - dockWidth) / 2, height - FOOTER - 14 - DOCK_HEIGHT, dockWidth, mark)
        var x = dock.x + 8 + mark
        val last = if (ToolClientConfig.lastMultiplayer.get()) MULTIPLAYER else SINGLEPLAYER
        ORDER.filter(buttons::containsKey).forEach { key ->
            val button = buttons.getValue(key)
            val buttonWidth = font.width(button.message) + 2 * padding
            addRenderableWidget(DockButton(button, key, x, dock.y + 7, buttonWidth, primary = key == last))
            x += buttonWidth + GAP
        }
    }

    override fun added() {
        super.added()
        showPanorama(PANORAMA)
    }

    override fun removed() {
        super.removed()
        showPanorama(VANILLA_PANORAMA)
    }

    /** Loads the cube map at once: the panorama draws inside a render pass, where uploading a texture is not allowed. */
    private fun showPanorama(source: Identifier) = with(minecraft.textureManager) {
        registerProvider(VANILLA_PANORAMA, CubeMapFrom(source))
        getTexture(VANILLA_PANORAMA)
    }

    /** Loads the cube map registered under another id from the six faces of [source]. */
    private class CubeMapFrom(private val source: Identifier, private val cubeMap: CubemapTextureProvider = CubemapTextureProvider()) :
        TextureProvider<TextureContents, TextureResources> by cubeMap {
        override fun prepareState(resourceManager: ResourceManager, identifier: Identifier): TextureContents =
            cubeMap.prepareState(resourceManager, source)
    }

    override fun extractPanorama(graphics: GuiGraphicsExtractor) {
        super.extractPanorama(graphics)
        with(dock) {
            graphics.fill(x, y, x + width, y + DOCK_HEIGHT, 0xDB06101E.toInt())
            graphics.outline(x, y, width, DOCK_HEIGHT, 0xB21FA8FF.toInt())
            if (wordmark > 0) {
                graphics.text(font, NAME, x + 8, y + 9, 0xFF6FD0FF.toInt(), false)
                graphics.text(font, version, x + 8, y + 20, 0xFF9FBCD3.toInt(), false)
                graphics.fill(x + 8 + wordmark - 7, y + 7, x + 8 + wordmark - 6, y + DOCK_HEIGHT - 7, 0x4D6FD0FF)
            }
        }
        graphics.fill(0, height - FOOTER, width, height, 0xE6040A14.toInt())
    }

    /** Draws a vanilla title screen [target], keyed by its translation [key], as a flat dock button and presses it. */
    private class DockButton(private val target: Button, private val key: String, x: Int, y: Int, width: Int, private val primary: Boolean) :
        AbstractButton(x, y, width, 24, target.message) {
        init {
            active = target.active
            if (key == MULTIPLAYER && !active) setTooltip(Tooltip.create(multiplayerDisabledReason()))
        }

        override fun onPress(input: InputWithModifiers) {
            if (key == SINGLEPLAYER || key == MULTIPLAYER) with(ToolClientConfig.lastMultiplayer) {
                set(key == MULTIPLAYER)
                save()
            }
            target.onPress(input)
        }

        /** The reason the title screen gives, in a tooltip it keeps private, for its disabled multiplayer button. */
        private fun multiplayerDisabledReason(): Component {
            val minecraft = Minecraft.getInstance()
            val ban = minecraft.multiplayerBan()
            return Component.translatable(when {
                minecraft.isNameBanned -> "title.multiplayer.disabled.banned.name"
                ban != null && ban.expires() != null -> "title.multiplayer.disabled.banned.temporary"
                ban != null -> "title.multiplayer.disabled.banned.permanent"
                else -> "title.multiplayer.disabled"
            })
        }

        override fun extractContents(graphics: GuiGraphicsExtractor) {
            val lit = active && isHighlighted
            val fill = when {
                primary -> if (lit) 0xFF35A4F0 else 0xFF1F8FDB
                lit -> 0x33FFFFFF
                else -> 0x0FFFFFFF
            }
            val border = when {
                lit -> 0xFFB5E6FF
                primary -> 0xFF7FD4FF
                else -> 0x806FD0FF
            }
            graphics.fill(x, y, x + width, y + height, faded(fill))
            graphics.outline(x, y, width, height, faded(border))
            val text = if (active) 0xFFFFFFFF else 0xFFA0A0A0
            graphics.centeredText(Minecraft.getInstance().font, message, x + width / 2, y + (height - 8) / 2, faded(text))
        }

        private fun faded(color: Long) = ((color ushr 24) * alpha).toInt().coerceAtLeast(4) shl 24 or (color and 0xFFFFFF).toInt()

        override fun updateWidgetNarration(output: NarrationElementOutput) = defaultButtonNarrationText(output)
    }

    private companion object {
        const val NAME = "FOUNDATION"
        const val DOCK_HEIGHT = 38
        const val FOOTER = 24
        const val GAP = 5
        const val SINGLEPLAYER = "menu.singleplayer"
        const val MULTIPLAYER = "menu.multiplayer"
        val ORDER = listOf(SINGLEPLAYER, MULTIPLAYER, "fml.menu.mods", "menu.options", "menu.quit")
        val PANORAMA = Foundation.id("textures/gui/backgrounds/panorama/panorama")
        val VANILLA_PANORAMA: Identifier = Identifier.withDefaultNamespace("textures/gui/title/background/panorama")
    }
}
