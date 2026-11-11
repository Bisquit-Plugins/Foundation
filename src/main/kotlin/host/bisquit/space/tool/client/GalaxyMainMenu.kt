package host.bisquit.space.tool.client

import host.bisquit.space.BisquitSpace
import com.mojang.blaze3d.systems.RenderSystem
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.components.AbstractWidget
import net.minecraft.client.gui.screens.TitleScreen
import net.minecraft.client.renderer.CubeMap
import net.minecraft.client.renderer.PanoramaRenderer
import net.minecraft.network.chat.contents.TranslatableContents
import net.neoforged.fml.ModList
import net.neoforged.neoforge.common.ModConfigSpec

internal object ToolClientConfig {
    private val builder = ModConfigSpec.Builder()
    val newMenu = builder.translation("tool.bisquitspace.gc.configgui.enableNewMenu").define("enableNewMenu", true)
    val SPEC: ModConfigSpec = builder.build()
}

/** The GalaxySpace panorama and right-hand menu, retaining vanilla's navigation and multiplayer restrictions. */
internal class GalaxyMainMenu : TitleScreen() {
    private val panorama = PanoramaRenderer(CubeMap(BisquitSpace.id("textures/gui/backgrounds/panorama/panorama")))
    private val texture = BisquitSpace.id("textures/gui/guimenu.png")
    private val version = ModList.get().getModFileById(BisquitSpace.ID).versionString()

    override fun init() {
        super.init()
        val rows = mapOf("menu.singleplayer" to -44, "menu.multiplayer" to -21, "fml.menu.mods" to 2, "menu.options" to 25, "menu.quit" to 49)
        for (widget in children().filterIsInstance<AbstractWidget>()) {
            if (widget.height != 20) continue
            val row = rows[(widget.message.contents as? TranslatableContents)?.key]
            if (row == null) widget.visible = false
            else {
                widget.setPosition(width - 150, height / 2 + row)
                widget.width = 100
            }
        }
    }

    override fun renderPanorama(graphics: GuiGraphics, partialTick: Float) {
        panorama.render(graphics, width, height, 1f, partialTick)
        fun piece(x: Int, y: Int, width: Int, height: Int, u: Int, v: Int, sourceWidth: Int, sourceHeight: Int) =
            graphics.blit(texture, x, y, width, height, u.toFloat(), v.toFloat(), sourceWidth, sourceHeight, 512, 512)
        RenderSystem.enableBlend()
        graphics.setColor(0f, 0.6f, 1f, 0.8f)
        piece(width - 181, height / 2 - 110, 189, 224, 299, 60, 222, 374)
        piece(width - 220, height - 55, 194, 82, 299, 60, 222, 137)
        piece(width - 34, height - 73, 35, 82, 359, 60, 60, 137)
        graphics.setColor(0f, 0f, 0f, 1f)
        piece(width - 59, height / 2 - 87, 290, 50, 440, 5, 290, 50)
        piece(width - 188, height / 2 - 87, 180, 50, 250, 5, 180, 50)
        graphics.setColor(1f, 1f, 1f, 1f)
        piece(width - 191, height / 2 - 90, 180, 50, 250, 5, 180, 50)
        graphics.setColor(0f, 0.6f, 1f, 1f)
        piece(width - 61, height / 2 - 90, 290, 50, 440, 5, 290, 50)
        graphics.setColor(1f, 1f, 1f, 1f)
        RenderSystem.disableBlend()
        graphics.drawString(font, "Ver. $version", width - font.width(version) - 35, height / 2 - 53, -1)
    }
}
