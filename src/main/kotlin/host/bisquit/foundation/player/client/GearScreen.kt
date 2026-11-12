package host.bisquit.foundation.player.client

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.player.GearMenu
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.screens.inventory.EffectRenderingInventoryScreen
import net.minecraft.client.gui.screens.inventory.InventoryScreen
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.player.Inventory
import org.joml.Quaternionf
import org.joml.Vector3f

internal class GearScreen(menu: GearMenu, private val inventory: Inventory, title: Component) :
    EffectRenderingInventoryScreen<GearMenu>(menu, inventory, title) {
    private var rotation = 0f

    override fun init() {
        super.init()
        addRenderableWidget(Button.builder(Component.empty()) { rotation += 10f }
            .bounds(leftPos + 10, topPos + 71, 7, 7).build())
        addRenderableWidget(Button.builder(Component.empty()) { rotation -= 10f }
            .bounds(leftPos + 51, topPos + 71, 7, 7).build())
    }

    override fun renderBg(graphics: GuiGraphics, partialTick: Float, mouseX: Int, mouseY: Int) {
        graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight)
        val player = inventory.player
        val body = player.yBodyRot
        val yaw = player.yRot
        val pitch = player.xRot
        val head = player.yHeadRot
        val previousHead = player.yHeadRotO
        try {
            player.yBodyRot = rotation
            player.yRot = rotation
            player.xRot = 0f
            player.yHeadRot = rotation
            player.yHeadRotO = rotation
            InventoryScreen.renderEntityInInventory(
                graphics, (leftPos + 33).toFloat(), (topPos + 60).toFloat(), 29f / player.scale,
                Vector3f(), Quaternionf().rotateZ(Math.PI.toFloat()), null, player,
            )
        } finally {
            player.yBodyRot = body
            player.yRot = yaw
            player.xRot = pitch
            player.yHeadRot = head
            player.yHeadRotO = previousHead
        }
    }

    override fun renderLabels(graphics: GuiGraphics, mouseX: Int, mouseY: Int) {}

    override fun render(graphics: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float) {
        super.render(graphics, mouseX, mouseY, partialTick)
        renderTooltip(graphics, mouseX, mouseY)
    }

    companion object {
        private val TEXTURE = Foundation.id("textures/gui/inventory.png")
    }
}
