package host.bisquit.foundation.rocket.client

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.rocket.RocketEntity
import host.bisquit.foundation.space.celestialBody
import net.minecraft.client.DeltaTracker
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.components.PlayerFaceRenderer
import kotlin.math.floor

/**
 * Third-person rocket HUD, as 1.12's `OverlayRocket` and `OverlayLaunchCountdown`: the altitude bar of the body
 * being left with the pilot's head climbing it, and the countdown in red until launch.
 */
internal object RocketHud {
    private val BARS = setOf("overworld", "moon", "mars", "venus")

    fun render(graphics: GuiGraphics, delta: DeltaTracker) {
        val client = Minecraft.getInstance()
        val player = client.player ?: return
        val rocket = player.vehicle as? RocketEntity ?: return
        if (client.options.hideGui || client.options.cameraType.isFirstPerson || client.screen != null) return
        val height = graphics.guiHeight()
        val body = client.level?.celestialBody?.key()?.identifier()?.path?.takeIf { it in BARS } ?: "overworld"
        graphics.blit(Foundation.id("textures/gui/${body}_rocket_gui.png"), 0, height / 2 - 85, 13, 157, 0f, 0f, 20, 242, 20, 242)

        val marker = height / 2 + 60 - floor(player.y / 10.5).toInt()
        graphics.pose().pushPose()
        graphics.pose().translate(1.5f, marker - 1f, 0f)
        graphics.pose().scale(0.6f, 0.6f, 1f)
        graphics.renderFakeItem(rocket.item, 0, 0)
        graphics.pose().popPose()
        PlayerFaceRenderer.draw(graphics, player.skin, 2, marker - 12 + if (rocket.tier.tier == 1) 5 else 0, 8)

        if (rocket.launched) return
        val count = (rocket.countdown / 20).toString()
        val font = client.font
        val scale = if (count.toInt() <= 10) 4f else 2f
        graphics.pose().pushPose()
        graphics.pose().scale(scale, scale, 1f)
        val x = (graphics.guiWidth() / scale / 2 - font.width(count) / 2f).toInt()
        val y = if (scale == 4f) height / 20 else height / 8
        graphics.drawString(font, count, x, y, 0xFFFF0000.toInt(), false)
        graphics.pose().popPose()
    }
}
