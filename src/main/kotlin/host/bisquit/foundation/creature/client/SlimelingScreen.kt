package host.bisquit.foundation.creature.client

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.creature.Slimeling
import host.bisquit.foundation.creature.SlimelingAction
import host.bisquit.foundation.creature.SlimelingActionPayload
import host.bisquit.foundation.creature.creatureItem
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.inventory.InventoryScreen
import net.minecraft.network.chat.Component
import net.minecraft.world.item.ItemStack
import net.neoforged.neoforge.network.PacketDistributor
import kotlin.math.floor
import java.util.Locale

internal class SlimelingScreen(private val pet: Slimeling, private val feeding: Boolean = false) : Screen(pet.displayName) {
    private var left = 0
    private var top = 0
    private var sitButton: Button? = null

    override fun init() {
        left = (width - 176) / 2
        top = (height - 147) / 2
        val owner = minecraft?.player?.let(pet::isOwnedBy) == true
        if (feeding) {
            val actions = listOf(SlimelingAction.GROW to "grow", SlimelingAction.BREED to "breed",
                SlimelingAction.STRENGTHEN to "strengthen", SlimelingAction.HEAL to "heal")
            actions.forEachIndexed { index, (action, key) ->
                addRenderableWidget(Button.builder(Component.translatable("gui.message.$key.name")) {
                    send(action)
                    onClose()
                }.bounds(width / 2 - 65 + index % 2 * 66, (height - 51) / 2 - 15 + index / 2 * 22, 64, 20).build()).active = owner && when (action) {
                    SlimelingAction.GROW -> pet.growth < Slimeling.MAX_GROWTH
                    SlimelingAction.BREED -> !pet.isBaby && !pet.isInLove
                    SlimelingAction.STRENGTHEN -> pet.strength < 1f
                    SlimelingAction.HEAL -> pet.health < floor(pet.maxHealth)
                    else -> false
                }
            }
            return
        }
        sitButton = addRenderableWidget(Button.builder(sittingLabel()) { send(SlimelingAction.SIT) }
            .bounds(left + 120, top + 122, 50, 20).build()).apply { active = owner }
        addRenderableWidget(EditBox(font, left + 44, top + 59, 103, 12, Component.translatable("gui.slimeling.name")).apply {
            setMaxLength(30)
            setBordered(false)
            value = pet.name.string
            setEditable(owner)
            setResponder { if (owner) send(SlimelingAction.NAME, it) }
        })
    }

    private fun sittingLabel() = Component.translatable(
        if (pet.isOrderedToSit || pet.isInSittingPose) "gui.slimeling.button.follow" else "gui.slimeling.button.sit",
    )
    private fun send(action: SlimelingAction, name: String = "") = PacketDistributor.sendToServer(SlimelingActionPayload(pet.id, action, name))
    override fun isPauseScreen() = false

    override fun tick() {
        if (!pet.isAlive || minecraft?.player?.distanceToSqr(pet)?.let { it > 64.0 } == true) onClose()
        sitButton?.message = sittingLabel()
    }

    override fun mouseClicked(x: Double, y: Double, button: Int): Boolean {
        if (!feeding && button == 0 && x >= left + 151 && x < left + 169 && y >= top + 76 && y < top + 94) {
            send(SlimelingAction.INVENTORY)
            return true
        }
        return super.mouseClicked(x, y, button)
    }

    /** The panel is part of the background, so the 1.21 screen blur goes under it rather than over it. */
    override fun renderBackground(graphics: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick)
        if (feeding) {
            graphics.blit(Foundation.id("textures/gui/slimeling_panel1.png"), (width - 138) / 2, (height - 51) / 2 - 20, 0, 0, 138, 51)
        } else {
            graphics.fill(left, top, left + 176, top + 127, -0x1000000)
            InventoryScreen.renderEntityInInventoryFollowsMouse(graphics, left + 8, top + 5, left + 90, top + 53,
                35, 0f, mouseX.toFloat(), mouseY.toFloat(), pet)
            val texture = Foundation.id("textures/gui/slimeling_panel0.png")
            graphics.blit(texture, left, top, 0, 0, 176, 147)
            renderColors(graphics, pet, left, top)
            graphics.blit(texture, left + 151, top + 76, 176, 9, 18, 18)
            graphics.renderItem(ItemStack(creatureItem("slimeling_cargo")), left + 152, top + 77)
            fun text(key: String, value: String, y: Int) = graphics.drawString(font,
                Component.translatable(key).append(": $value"), left + 10, top + y, 0x404040, false)
            graphics.fill(left + 40, top + 55, left + 156, top + 70, -0x5f5f60)
            graphics.fill(left + 41, top + 56, left + 155, top + 69, -0x1000000)
            graphics.drawString(font, Component.translatable("gui.slimeling.name"), left + 10, top + 59, 0x404040, false)
            text("gui.slimeling.owner", pet.ownerName, 72)
            text("gui.slimeling.kills", pet.kills.toString(), 85)
            text("gui.slimeling.scale", "${pet.growth / 1000f}%", 98)
            text("gui.slimeling.damage", String.format(Locale.ROOT, "%.2f", (if (pet.isTame) 5 else 2) * pet.strength), 111)
            val status = Component.translatable(if (pet.isOrderedToSit || pet.isInSittingPose) "gui.slimeling.sitting" else "gui.slimeling.following")
            graphics.drawString(font, status, left + 145 - font.width(status) / 2, top + 112, 0x404040, false)
            val food = Component.translatable("gui.slimeling.food").append(": ")
            graphics.drawString(font, food, left + 10, top + 124, 0x404040, false)
            graphics.renderItem(ItemStack(pet.favoriteFood), left + 10 + font.width(food), top + 120)
        }
    }

    private fun renderColors(graphics: GuiGraphics, pet: Slimeling, x: Int, y: Int) {
        val texture = Foundation.id("textures/gui/slimeling_panel0.png")
        for (index in 0..2) {
            val shift = 16 - index * 8
            val value = (pet.color shr shift and 255) * 100f / 255f
            val text = String.format(Locale.ROOT, "%.1f%% ", value)
            graphics.blit(texture, x + 161, y + 9 + index * 13, 176 + index * 9, 0, 9, 9)
            graphics.drawString(font, text, x + 161 - font.width(text), y + 10 + index * 13,
                -0x1000000 or (255 shl shift), false)
        }
    }
}
