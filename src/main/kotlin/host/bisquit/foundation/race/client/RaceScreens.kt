package host.bisquit.foundation.race.client

import host.bisquit.foundation.race.AcceptRacePayload
import host.bisquit.foundation.race.EditRacePayload
import host.bisquit.foundation.race.InviteRacePayload
import host.bisquit.foundation.race.LeaveRacePayload
import host.bisquit.foundation.race.RaceAppearance
import host.bisquit.foundation.race.RaceColor
import host.bisquit.foundation.race.RaceStatusPayload
import host.bisquit.foundation.race.RaceTeam
import host.bisquit.foundation.race.RemoveRacePayload
import host.bisquit.foundation.race.RequestRacePayload
import host.bisquit.foundation.race.SpaceRaces
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.PauseScreen
import net.minecraft.network.chat.Component
import net.neoforged.neoforge.client.network.ClientPacketDistributor
import java.util.UUID

internal abstract class RaceScreen(private val parent: Screen?, title: Component) : Screen(title) {
    protected val left get() = width / 2 - width / 3
    protected val right get() = width / 2 + width / 3
    protected val top get() = height / 2 - height / 3
    protected val bottom get() = height / 2 + height / 3
    override fun isPauseScreen() = false
    override fun onClose() { minecraft.gui.setScreen(parent?.takeUnless { it is PauseScreen }) }
    override fun extractBackground(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, a: Float) {
        graphics.fillGradient(left, top, right, bottom, -1072689136, -804253680)
    }
    protected fun button(x: Int, y: Int, width: Int, height: Int, key: String, action: () -> Unit) =
        addRenderableWidget(GradientButton(x, y, width, height, Component.translatable(key), press = action))
}

internal class NewSpaceRaceScreen(parent: Screen?, initial: RaceTeam) : RaceScreen(parent, Component.translatable("gui.space_race.create.title.name")) {
    private enum class Panel { MAIN, ADD_PLAYER, REMOVE_PLAYER, DESIGN_FLAG, TEAM_COLOR }
    private var panel = Panel.MAIN
    private var team = initial
    private var name = initial.name
    private var color = initial.color
    private var editor = FlagEditor(initial.flag)
    private var dirty = false
    private var ticks = 0
    private var list: GradientList? = null
    private var actionButton: GradientButton? = null
    private var invitedId = RaceClient.invitedId
    private val recentlyInvited = mutableMapOf<UUID, Int>()
    private val editable get() = minecraft.player?.uuid == team.owner
    private val flagX get() = width / 2 - 81 / 2
    private val flagY get() = top + 10
    private val colorX get() = flagX + 81 + 10

    override fun init() {
        clearWidgets()
        list = null
        actionButton = null
        button(left + 15, height / 2 - height / 4 - 15, 50, 15,
            if (panel == Panel.MAIN) "gui.space_race.create.close.name" else "gui.space_race.create.back.name") { onClose() }
        when (panel) {
            Panel.MAIN -> main()
            Panel.ADD_PLAYER, Panel.REMOVE_PLAYER -> members()
            Panel.DESIGN_FLAG -> flagEditor()
            Panel.TEAM_COLOR -> teamColor()
        }
    }

    private fun main() {
        val rename = addRenderableWidget(RaceTextBox(font, width / 2 - 75, flagY + 58 + 10, 150, 16,
            Component.translatable("gui.space_race.create.rename.name")))
        rename.setMaxLength(RaceTeam.MAX_NAME_LENGTH)
        rename.value = if (name == RaceTeam.DEFAULT_NAME) Component.translatable(name).string else name
        rename.setEditable(editable)
        rename.setResponder { name = it; dirty = true }
        rename.setTooltip(Tooltip.create(Component.translatable("gui.space_race.create.rename.name")))
        val row = rename.y + height / 10
        if (editable) {
            button(width / 2 - 120, row, 100, height / 10, "gui.space_race.create.add_players.name") { show(Panel.ADD_PLAYER) }
            button(width / 2 - 120, row + height / 10 + height / 50, 100, height / 10, "gui.space_race.create.rem_players.name") { show(Panel.REMOVE_PLAYER) }
        }
        button(width / 2 + if (editable) 20 else -50, row, 100, height / 10, "gui.space_race.create.server_stats.name") {
            save()
            minecraft.gui.setScreen(RaceProgressScreen(this, RaceClient.ownTeam ?: team))
        }
        button(width / 2 + if (editable) 20 else -50, row + height / 10 + height / 50, 100, height / 10,
            "gui.space_race.create.global_stats.name") {}.apply {
            active = false
            setTooltip(Tooltip.create(Component.translatable("gui.space_race.coming_soon")))
        }
        button(left + 7, bottom + 3, 64, 15, "race.leave") {
            dirty = false
            ClientPacketDistributor.sendToServer(LeaveRacePayload)
            super.onClose()
        }
        if (RaceClient.invitedTeam != null) button(right - 100 - 7, bottom + 3, 100, 15, "gui.space_race.join.title.name") {
            save()
            RaceClient.invitedTeam?.let { minecraft.gui.setScreen(JoinSpaceRaceScreen(this, it)) }
        }
    }

    private fun members() {
        val adding = panel == Panel.ADD_PLAYER
        val x = left + 15 + 50 + 10
        list = addRenderableWidget(GradientList(x, top + 10, right - 10 - x, bottom - 10 - (top + 10),
            Component.translatable(if (adding) "gui.space_race.create.invite_player.name" else "gui.space_race.create.remove_player.name")))
        actionButton = button(left + 7, height / 2 + height / 4 - 15, 64, 15,
            if (adding) "gui.space_race.create.send_invite.name" else "gui.space_race.create.remove.name") {
            list?.selected?.let { selected ->
                save()
                if (adding) {
                    ClientPacketDistributor.sendToServer(InviteRacePayload(team.id, selected))
                    recentlyInvited[selected] = 20 * 60
                } else ClientPacketDistributor.sendToServer(RemoveRacePayload(team.id, selected))
            }
        }
        updateList()
    }

    private fun flagEditor() {
        val canvasWidth = (RaceTeam.FLAG_WIDTH * width / 130.0).toInt()
        val canvasHeight = (RaceTeam.FLAG_HEIGHT * height / 70.0).toInt()
        val canvasX = width / 2 - canvasWidth / 2
        val canvasY = height / 2 - canvasHeight / 2
        val guiTop = height / 2 - height / 4
        val guiBottom = height / 2 + height / 4
        val sliderX = canvasX + canvasWidth + 10
        val available = (right - 10 - sliderX) / 3
        val sliderHeight = (guiBottom - 10 - (right - 10 - sliderX) - 10 - (guiTop + 10)).coerceAtLeast(1)
        val sliders = colorSliders(sliderX, guiTop + 10, available, sliderHeight, editor.color, 1) { editor.color = it }
        addRenderableWidget(FlagCanvas(canvasX, canvasY, canvasWidth, canvasHeight, editor, { dirty = true }) { picked ->
            sliders[0].setValue(picked.red)
            sliders[1].setValue(picked.green)
            sliders[2].setValue(picked.blue)
        }).active = editable
        FlagTool.entries.forEachIndexed { index, tool ->
            addRenderableWidget(RaceCheckbox(canvasX - 15, guiTop + 10 + index * 15, tool.iconY,
                Component.translatable("race.tool.${tool.key}"), { editor.tool == tool }) {
                editor.tool = tool
                init()
            }).active = editable
        }
        addRenderableWidget(RaceCheckbox(canvasX - 15, guiTop + 90, 26, Component.translatable("race.tool.grid"), { editor.grid }) {
            editor.grid = !editor.grid
        })
        if (editor.tool == FlagTool.BRUSH || editor.tool == FlagTool.ERASER) {
            val erasing = editor.tool == FlagTool.ERASER
            addRenderableWidget(RaceSlider(canvasX - 55, guiTop + if (erasing) 25 else 10, 35, 13,
                Component.translatable(if (erasing) "gui.space_race.create.eraser_radius.name" else "gui.space_race.create.brush_radius.name"),
                if (erasing) editor.eraser else editor.brush, vertical = false) {
                if (erasing) editor.eraser = it else editor.brush = it
            }).active = editable
        }
    }

    private fun teamColor() {
        val guiLeft = width / 6
        val available = (right - guiLeft - 100) / 3
        val guiTop = height / 2 - height / 4
        val guiBottom = height / 2 + height / 4
        colorSliders(guiLeft + 25, guiTop + 30, available, guiBottom - guiTop - 30, color, 25) {
            color = it
            dirty = true
        }
    }

    private fun colorSliders(x: Int, y: Int, width: Int, height: Int, initial: RaceColor, gap: Int, update: (RaceColor) -> Unit): List<RaceSlider> {
        var current = initial
        return listOf(16 to initial.red, 8 to initial.green, 0 to initial.blue).mapIndexed { index, (channel, value) ->
            addRenderableWidget(RaceSlider(x + index * (width + gap), y, width, height,
                Component.translatable("race.color.${listOf("red", "green", "blue")[index]}"), value, channel) {
                current = when (index) {
                    0 -> current.copy(red = it)
                    1 -> current.copy(green = it)
                    else -> current.copy(blue = it)
                }
                update(current)
            }).apply { active = editable }
        }
    }

    private fun show(next: Panel) { save(); panel = next; init() }

    private fun save() {
        if (!dirty || !editable) return
        ClientPacketDistributor.sendToServer(EditRacePayload(team.id, RaceAppearance(name, color, editor.design)))
        dirty = false
    }

    override fun onClose() {
        save()
        if (panel == Panel.MAIN) super.onClose() else { panel = Panel.MAIN; init() }
    }

    override fun removed() { save() }

    override fun tick() {
        ticks++
        recentlyInvited.replaceAll { _, ticks -> ticks - 1 }
        recentlyInvited.entries.removeIf { it.value <= 0 }
        if (RaceClient.invitedId != invitedId) {
            invitedId = RaceClient.invitedId
            if (panel == Panel.MAIN) init()
        }
        RaceClient.ownTeam?.let { current ->
            if (current.id != team.id || current.owner != team.owner) {
                team = current
                name = current.name
                color = current.color
                editor = FlagEditor(current.flag)
                dirty = false
                panel = Panel.MAIN
                init()
            } else {
                val appearanceChanged = current.name != team.name || current.color != team.color || current.flag != team.flag
                team = current
                if (!dirty && appearanceChanged) {
                    name = current.name
                    color = current.color
                    if (editor.design != current.flag) editor = FlagEditor(current.flag)
                    init()
                }
            }
        }
        if (ticks % 20 == 0) updateList()
        if (ticks % 100 == 0) {
            if (dirty) save() else ClientPacketDistributor.sendToServer(RequestRacePayload(RaceStatusPayload.NONE))
        }
    }

    private fun updateList() {
        val entries = when (panel) {
            Panel.ADD_PLAYER -> {
                val player = minecraft.player
                player?.level()?.players()?.filter { it.uuid !in team.members && it.distanceToSqr(player) <= 25 * 25 }?.map {
                    RaceListEntry(it.uuid, it.gameProfile.name, if (it.uuid in recentlyInvited) 0xfa7800 else 0xbebebe)
                }.orEmpty()
            }
            Panel.REMOVE_PLAYER -> team.members.filterKeys { it != team.owner }.map { (id, name) -> RaceListEntry(id, name) }
            else -> emptyList()
        }
        list?.entries = entries
        actionButton?.active = editable && list?.selected != null && (panel != Panel.ADD_PLAYER || list?.selected !in recentlyInvited)
    }

    override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
        val mouseX = event.x
        val mouseY = event.y
        if (event.button() == 0 && panel == Panel.MAIN && editable) {
            if (mouseX >= flagX && mouseX < flagX + 81 && mouseY >= flagY && mouseY < flagY + 58) { show(Panel.DESIGN_FLAG); return true }
            if (mouseX >= colorX && mouseX < colorX + 45 && mouseY >= flagY + 58 / 2 - 45 / 2
                && mouseY < flagY + 58 / 2 + 45 / 2) { show(Panel.TEAM_COLOR); return true }
        }
        if (panel == Panel.DESIGN_FLAG && editor.tool == FlagTool.SELECT && children().none { it.isMouseOver(mouseX, mouseY) }) editor.selection = null
        val handled = super.mouseClicked(event, doubleClick)
        if (panel == Panel.ADD_PLAYER || panel == Panel.REMOVE_PLAYER) updateList()
        return handled
    }

    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, a: Float) {
        super.extractRenderState(graphics, mouseX, mouseY, a)
        val titleKey = when (panel) {
            Panel.MAIN -> "gui.space_race.create.title.name"
            Panel.ADD_PLAYER -> "gui.space_race.create.invite_player.name"
            Panel.REMOVE_PLAYER -> "gui.space_race.create.remove_player.name"
            Panel.DESIGN_FLAG -> "gui.space_race.create.customize.name"
            Panel.TEAM_COLOR -> "race.team_color"
        }
        graphics.centeredText(font, Component.translatable(titleKey), width / 2, top - 15, -1)
        when (panel) {
            Panel.MAIN -> {
                drawFlag(graphics, editor.design, flagX + 2, flagY + 2, 77, 54)
                graphics.outline(flagX, flagY, 81, 58, 0xff000000.toInt())
                graphics.fill(colorX + 2, flagY + 58 / 2 - 45 / 2 + 2, colorX + 43, flagY + 58 / 2 + 45 / 2 - 2, color.rgb or 0xff000000.toInt())
                if (editable && mouseX >= flagX && mouseX < flagX + 81 && mouseY >= flagY && mouseY < flagY + 58)
                    graphics.setTooltipForNextFrame(font, Component.translatable("gui.space_race.create.customize.name"), mouseX, mouseY)
                if (mouseX >= colorX && mouseX < colorX + 45 && mouseY >= flagY && mouseY < flagY + 58)
                    graphics.setTooltipForNextFrame(font, Component.translatable("race.team_color"), mouseX, mouseY)
            }
            Panel.ADD_PLAYER -> graphics.centeredText(font, Component.translatable("gui.space_race.create.player_radius.name"), width / 2,
                bottom + 3, 0xffb42828.toInt())
            Panel.DESIGN_FLAG -> {
                val x = width / 2 + (RaceTeam.FLAG_WIDTH * width / 130.0).toInt() / 2 + 10
                val size = right - 10 - x
                val y = height / 2 + height / 4 - 10 - size
                graphics.fill(x + 1, y + 1, right - 11, y + size - 1, editor.color.rgb or 0xff000000.toInt())
            }
            Panel.TEAM_COLOR -> {
                val size = (height / 2 - height / 4 + 30) - (top + 5) - 5
                graphics.fill(width / 2 - size / 2, top + 5, width / 2 + size / 2, top + 5 + size, color.rgb or 0xff000000.toInt())
            }
            else -> Unit
        }
    }
}

internal class JoinSpaceRaceScreen(parent: Screen?, private val team: RaceTeam) : RaceScreen(parent, Component.translatable("gui.space_race.join.title.name")) {
    override fun init() {
        button(left + 15, height / 2 - height / 4 - 15, 50, 15, "gui.space_race.create.close.name") { onClose() }
        val buttonWidth = (width - width / 4) / 2
        button(width / 2 - buttonWidth / 2, top + 10 + 58 + 60, buttonWidth, 20, "gui.space_race.join.name") {
            ClientPacketDistributor.sendToServer(AcceptRacePayload(team.id))
            minecraft.gui.setScreen(null)
        }
    }

    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, a: Float) {
        super.extractRenderState(graphics, mouseX, mouseY, a)
        graphics.centeredText(font, title, width / 2, top - 15, -1)
        drawFlag(graphics, team.flag, width / 2 - 81 / 2, top + 10, 81, 58)
        graphics.centeredText(font, SpaceRaces.teamTitle(team), width / 2, top + 10 + 58 + 5, team.color.rgb or 0xff000000.toInt())
        graphics.centeredText(font, Component.translatable("gui.space_race.join.owner.name").append(": ${team.ownerName}"), width / 2,
            top + 10 + 58 + 25, 0xff969696.toInt())
        graphics.centeredText(font, Component.translatable("gui.space_race.join.member_count.name", team.memberCount), width / 2,
            top + 10 + 58 + 40, 0xff969696.toInt())
    }
}

internal class RaceProgressScreen(parent: Screen, private val team: RaceTeam) : RaceScreen(parent,
    Component.translatable("gui.space_race.create.server_stats.name")) {
    private var offset = 0
    override fun init() { button(left + 15, top + 10, 50, 15, "gui.space_race.create.back.name") { onClose() } }
    override fun mouseScrolled(mouseX: Double, mouseY: Double, scrollX: Double, scrollY: Double): Boolean {
        offset = (offset - scrollY.toInt()).coerceIn(0, (team.reached.size - (bottom - top - 58) / 20).coerceAtLeast(0))
        return true
    }
    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, a: Float) {
        super.extractRenderState(graphics, mouseX, mouseY, a)
        graphics.centeredText(font, SpaceRaces.teamTitle(team), width / 2, top + 10, -1)
        graphics.centeredText(font, Component.translatable("race.elapsed", team.ticks), width / 2, top + 25, -1)
        team.reached.entries.drop(offset).take((bottom - top - 58) / 20).forEachIndexed { index, (body, ticks) ->
            graphics.text(font, Component.translatable(body.toLanguageKey("celestial_body")), left + 15, top + 45 + index * 20, -1)
            graphics.text(font, Component.translatable("race.time", ticks), width / 2 + 20, top + 45 + index * 20, -1)
        }
    }
}
