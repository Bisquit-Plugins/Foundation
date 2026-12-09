package host.bisquit.foundation.cutscene.client

import com.mojang.blaze3d.systems.RenderSystem
import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.renderpearl.api.GpuFormat
import com.mojang.renderpearl.api.textures.FilterMode
import com.mojang.renderpearl.api.textures.GpuTexture
import com.mojang.renderpearl.api.textures.GpuTextureView
import host.bisquit.foundation.cutscene.Cutscene
import host.bisquit.foundation.cutscene.CutsceneFinishedPayload
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.navigation.ScreenRectangle
import net.minecraft.client.gui.render.TextureSetup
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.renderer.ProjectionMatrixBuffer
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher
import net.minecraft.client.renderer.state.gui.BlitRenderState
import net.minecraft.client.renderer.state.gui.GuiRenderState
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState
import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.client.resources.sounds.SoundInstance
import net.minecraft.network.chat.Component
import net.minecraft.sounds.SoundEvent
import net.minecraft.util.Util
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.RegisterPictureInPictureRenderersEvent
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent
import net.neoforged.neoforge.client.network.ClientPacketDistributor
import org.joml.Matrix4f
import org.joml.Vector4f

internal object CutsceneClient {
    fun register(bus: IEventBus) {
        bus.addListener { event: RegisterRenderPipelinesEvent -> StagePipelines.all.forEach(event::registerPipeline) }
        bus.addListener { event: RegisterPictureInPictureRenderersEvent -> event.register(FilmFrame::class.java, ::FilmRenderer) }
    }

    fun play(cutscene: Cutscene) = Minecraft.getInstance().gui.setScreen(CutsceneScreen(cutscene))
}

/** Plays a [Film] over the whole screen with its soundtrack, then returns to the game; Esc skips it. */
internal class CutsceneScreen(private val cutscene: Cutscene) : Screen(Component.empty()) {
    private var film: Film? = null
    private var sound: SoundInstance? = null
    private var start = 0L

    override fun init() {
        if (film != null) return
        film = Film.of(cutscene)
        minecraft.musicManager.stopPlaying()
        sound = SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(cutscene.sound), 1f, 1f).also { minecraft.soundManager.play(it) }
        start = Util.getNanos()
    }

    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTick: Float) {
        val film = film ?: return
        val t = (Util.getNanos() - start) / 1e9f
        if (t >= film.seconds) {
            onClose()
            return
        }
        graphics.fill(0, 0, width, height, BLACK)
        graphics.submitPictureInPictureRenderState(FilmFrame(film, t, width, height))
        val veil = film.veil(t)
        if (veil ushr 24 != 0) {
            graphics.nextStratum()
            graphics.fill(0, 0, width, height, veil)
        }
    }

    override fun extractBackground(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTick: Float) {}

    override fun isPauseScreen() = false

    override fun removed() {
        sound?.let { minecraft.soundManager.stop(it) }
        film?.close()
        film = null
        if (minecraft.connection != null) ClientPacketDistributor.sendToServer(CutsceneFinishedPayload)
    }

    private companion object {
        const val BLACK = 0xFF000000.toInt()
    }
}

/** One frame of [film] at [t] seconds, covering the screen. */
internal class FilmFrame(val film: Film, val t: Float, private val width: Int, private val height: Int) : PictureInPictureRenderState {
    override fun x0() = 0
    override fun y0() = 0
    override fun x1() = width
    override fun y1() = height
    override fun scale() = 1f
    override fun scissorArea(): ScreenRectangle? = null
    override fun bounds() = ScreenRectangle(0, 0, width, height)
}

/**
 * Draws a [FilmFrame] into textures of its own with the film's perspective cameras, then blits them over the GUI.
 * Vanilla picture-in-picture renderers draw orthographic GUI models, so this one replaces the whole preparation.
 */
internal class FilmRenderer : PictureInPictureRenderer<FilmFrame>() {
    private var color: GpuTexture? = null
    private var colorView: GpuTextureView? = null
    private var depth: GpuTexture? = null
    private var depthView: GpuTextureView? = null
    private val projection = ProjectionMatrixBuffer("Cutscene")

    override fun prepare(state: FilmFrame, gui: GuiRenderState, features: FeatureRenderDispatcher, guiScale: Int) {
        val width = (state.x1() - state.x0()) * guiScale
        val height = (state.y1() - state.y0()) * guiScale
        if (width <= 0 || height <= 0) return
        val view = targets(width, height)
        val depthTexture = depth ?: return
        val depthTarget = depthView ?: return
        RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(color ?: return, CLEAR, depthTexture, 0.0)
        state.film.draw(Stage(view, depthTexture, depthTarget, projection.getBuffer(Matrix4f()), width.toFloat() / height), state.t)
        gui.addBlitToCurrentLayer(BlitRenderState(RenderPipelines.GUI_TEXTURED_PREMULTIPLIED_ALPHA,
            TextureSetup.singleTexture(view, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR)),
            state.pose(), state.x0(), state.y0(), state.x1(), state.y1(), 0f, 1f, 1f, 0f, -1, state.scissorArea(), null))
    }

    private fun targets(width: Int, height: Int): GpuTextureView {
        val current = colorView
        if (current != null && current.getWidth(0) == width && current.getHeight(0) == height) return current
        closeTargets()
        val device = RenderSystem.getDevice()
        val usage = GpuTexture.USAGE_RENDER_ATTACHMENT or GpuTexture.USAGE_TEXTURE_BINDING or GpuTexture.USAGE_COPY_DST
        val newColor = device.createTexture("Cutscene", usage, GpuFormat.RGBA8_UNORM, width, height, 1, 1)
        val depthFormat = Minecraft.getInstance().gameRenderer.mainRenderTarget().depthTexture?.format ?: GpuFormat.D32_FLOAT
        val newDepth = device.createTexture("Cutscene depth", GpuTexture.USAGE_RENDER_ATTACHMENT or GpuTexture.USAGE_COPY_DST,
            depthFormat, width, height, 1, 1)
        color = newColor
        depth = newDepth
        depthView = device.createTextureView(newDepth)
        return device.createTextureView(newColor).also { colorView = it }
    }

    private fun closeTargets() {
        colorView?.close()
        color?.close()
        depthView?.close()
        depth?.close()
    }

    override fun close() {
        closeTargets()
        projection.close()
        super.close()
    }

    override fun getRenderStateClass() = FilmFrame::class.java
    override fun renderToTexture(state: FilmFrame, pose: PoseStack, collector: SubmitNodeCollector) {}
    override fun getTextureLabel() = "cutscene"

    private companion object {
        val CLEAR = Vector4f(0f, 0f, 0f, 1f)
    }
}
