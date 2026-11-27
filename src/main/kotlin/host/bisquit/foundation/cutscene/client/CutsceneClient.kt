package host.bisquit.foundation.cutscene.client

import host.bisquit.foundation.cutscene.Cutscene
import host.bisquit.foundation.cutscene.CutsceneFinishedPayload
import net.minecraft.Util
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.client.resources.sounds.SoundInstance
import net.minecraft.network.chat.Component
import net.minecraft.sounds.SoundEvent
import net.neoforged.neoforge.network.PacketDistributor

internal object CutsceneClient {
    fun play(cutscene: Cutscene) = Minecraft.getInstance().setScreen(CutsceneScreen(cutscene))
}

/** Plays a [Film] over the whole screen with its soundtrack, then returns to the game; Esc skips it. */
internal class CutsceneScreen(private val cutscene: Cutscene) : Screen(Component.empty()) {
    private var film: Film? = null
    private var sound: SoundInstance? = null
    private var start = 0L

    override fun init() {
        if (film != null) return
        film = Film.of(cutscene)
        minecraft?.musicManager?.stopPlaying()
        sound = SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(cutscene.sound), 1f, 1f).also { minecraft?.soundManager?.play(it) }
        start = Util.getNanos()
    }

    override fun render(graphics: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float) {
        val film = film ?: return
        val t = (Util.getNanos() - start) / 1e9f
        if (t >= film.seconds) {
            onClose()
            return
        }
        graphics.fill(0, 0, width, height, 0xFF000000.toInt())
        graphics.flush()
        val window = Minecraft.getInstance().window
        Stage.begin()
        film.draw(Stage(window.width.toFloat() / window.height), t)
        Stage.end()
        val veil = film.veil(t)
        if (veil ushr 24 != 0) graphics.fill(0, 0, width, height, veil)
    }

    override fun renderBackground(graphics: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float) {}

    override fun isPauseScreen() = false

    override fun removed() {
        sound?.let { minecraft?.soundManager?.stop(it) }
        film?.close()
        film = null
        if (minecraft?.connection != null) PacketDistributor.sendToServer(CutsceneFinishedPayload)
    }
}
