package host.bisquit.space.tool.client

import host.bisquit.space.BisquitSpace
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.components.AbstractWidget
import net.minecraft.client.gui.screens.TitleScreen
import net.minecraft.client.renderer.CubeMap
import net.minecraft.client.renderer.PanoramaRenderer
import net.neoforged.neoforge.common.ModConfigSpec

internal object ToolClientConfig {
    private val builder = ModConfigSpec.Builder()
    val newMenu = builder.translation("tool.bisquitspace.gc.configgui.enableNewMenu").define("enableNewMenu", true)
    val SPEC: ModConfigSpec = builder.build()
}

/** The GalaxySpace panorama and right-hand menu, retaining vanilla's navigation and multiplayer restrictions. */
internal class GalaxyMainMenu : TitleScreen() {
    private val panorama = PanoramaRenderer(CubeMap(BisquitSpace.id("textures/gui/backgrounds/panorama/panorama")))

    override fun init() {
        super.init()
        val widgets = children().filterIsInstance<AbstractWidget>()
        val actions = widgets.filter { it.width >= 98 && it.height == 20 }
        actions.forEachIndexed { index, widget ->
            widget.setPosition(width - 150, height / 2 - 47 + index * 24)
            widget.width = 100
        }
        widgets.filter { it.width == 20 && it.height == 20 }.forEachIndexed { index, widget ->
            widget.setPosition(width - 150 + index * 24, (height / 2 - 71).coerceAtLeast(0))
        }
    }

    override fun renderPanorama(graphics: GuiGraphics, partialTick: Float) {
        panorama.render(graphics, width, height, 1f, partialTick)
        graphics.blit(BisquitSpace.id("textures/gui/guimenu.png"), width - 191, height / 2 - 90, 180, 50, 250f, 5f, 180, 50, 512, 512)
        graphics.setColor(0f, 0.6f, 1f, 1f)
        graphics.blit(BisquitSpace.id("textures/gui/guimenu.png"), width - 61, height / 2 - 90, 290, 50, 440f, 5f, 290, 50, 512, 512)
        graphics.setColor(1f, 1f, 1f, 1f)
    }
}
