package host.bisquit.foundation.player.client

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.player.GearMenu
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.gui.screens.inventory.EffectsInInventory
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.player.Inventory
import org.joml.Quaternionf
import org.joml.Vector3f

internal class GearScreen(menu: GearMenu, private val inventory: Inventory, title: Component) :
    AbstractContainerScreen<GearMenu>(menu, inventory, title) {
    private val effects = EffectsInInventory(this)
    private var rotation = 0f

    override fun init() {
        super.init()
        addRenderableWidget(Button.builder(Component.empty()) { rotation += 10f }
            .bounds(leftPos + 10, topPos + 71, 7, 7).build())
        addRenderableWidget(Button.builder(Component.empty()) { rotation -= 10f }
            .bounds(leftPos + 51, topPos + 71, 7, 7).build())
    }

    /** The background, and the player turned [rotation] degrees standing on the preview's floor 60 pixels down. */
    override fun extractBackground(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, a: Float) {
        super.extractBackground(graphics, mouseX, mouseY, a)
        graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, leftPos, topPos, 0f, 0f, imageWidth, imageHeight, 256, 256)
        val player = inventory.player
        val state = minecraft.entityRenderDispatcher.getRenderer(player).createRenderState(player, 1f)
        state.shadowPieces.clear()
        state.outlineColor = 0
        if (state is LivingEntityRenderState) {
            state.bodyRot = rotation
            state.yRot = 0f
            state.xRot = 0f
            state.boundingBoxWidth /= state.scale
            state.boundingBoxHeight /= state.scale
            state.scale = 1f
        }
        val floor = topPos + 60
        val height = (state.boundingBoxHeight * PREVIEW_SCALE).toInt()
        graphics.entity(state, PREVIEW_SCALE, Vector3f(0f, state.boundingBoxHeight / 2, 0f), Quaternionf().rotateZ(Math.PI.toFloat()), null,
            leftPos + 8, floor - height, leftPos + 58, floor)
    }

    override fun extractLabels(graphics: GuiGraphicsExtractor, xm: Int, ym: Int) {}

    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, a: Float) {
        effects.extractRenderState(graphics, mouseX, mouseY)
        super.extractRenderState(graphics, mouseX, mouseY, a)
    }

    override fun showsActiveEffects() = effects.canSeeEffects()

    companion object {
        private val TEXTURE = Foundation.id("textures/gui/inventory.png")
        private const val PREVIEW_SCALE = 29f
    }
}
