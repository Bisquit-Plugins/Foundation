package host.bisquit.foundation.fluid.client

import host.bisquit.foundation.core.client.ClientRegistration
import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.VertexConsumer
import host.bisquit.foundation.fluid.pipe.FluidPipeBlock
import host.bisquit.foundation.fluid.pipe.FluidPipeBlockEntity
import host.bisquit.foundation.fluid.pipe.FluidPipes
import host.bisquit.foundation.fluid.tank.FluidTankBlockEntity
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState
import net.minecraft.client.renderer.feature.ModelFeatureRenderer
import net.minecraft.client.renderer.rendertype.RenderTypes
import net.minecraft.client.renderer.state.level.CameraRenderState
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.client.renderer.texture.TextureAtlas
import net.minecraft.client.renderer.texture.TextureAtlasSprite
import net.minecraft.core.Direction
import net.minecraft.world.level.block.PipeBlock
import net.minecraft.world.phys.Vec3
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.fluids.FluidStack

object FluidStorageClient {
    fun register(bus: IEventBus) {
        ClientRegistration.renderers(bus, ::renderers)
    }

    private fun renderers(event: ClientRegistration.Renderers) {
        event.registerBlockEntityRenderer(FluidPipes.PIPE.get()) { PipeRenderer() }
        event.registerBlockEntityRenderer(FluidPipes.TANK.get()) { TankRenderer() }
    }
}

/** A fluid to draw in a pipe or tank: [fraction] of the vessel is full, [sides] lists a pipe's connections. */
private class FluidRenderState : BlockEntityRenderState() {
    var fluid: FluidStack = FluidStack.EMPTY
    var fraction = 0f
    var sides: List<Direction> = emptyList()
}

private class PipeRenderer : BlockEntityRenderer<FluidPipeBlockEntity, FluidRenderState> {
    override fun createRenderState() = FluidRenderState()

    override fun extractRenderState(pipe: FluidPipeBlockEntity, state: FluidRenderState, partialTicks: Float, cameraPosition: Vec3,
        breakProgress: ModelFeatureRenderer.CrumblingOverlay?) {
        super.extractRenderState(pipe, state, partialTicks, cameraPosition, breakProgress)
        val visible = (pipe.blockState.block as? FluidPipeBlock)?.enclosed == false && pipe.renderFraction > 0f
        state.fluid = if (visible) pipe.renderFluid else FluidStack.EMPTY
        state.fraction = pipe.renderFraction.coerceIn(0f, 1f)
        state.sides = Direction.entries.filter { pipe.blockState.getValue(PipeBlock.PROPERTY_BY_DIRECTION.getValue(it)) }
    }

    override fun submit(state: FluidRenderState, poseStack: PoseStack, submitNodeCollector: SubmitNodeCollector, camera: CameraRenderState) {
        if (state.fluid.isEmpty) return
        val gas = FluidTankBlockEntity.gaseous(state.fluid)
        val fraction = state.fraction
        val paint = FluidPaint.of(state.fluid, state.lightCoords, if (gas) fraction else 1f)
        submitNodeCollector.submitCustomGeometry(poseStack, FLUID) { pose, buffer ->
            fun box(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float) =
                paint.box(buffer, pose, x0, y0, z0, x1, if (gas) y1 else y0 + (y1 - y0) * fraction, z1)
            box(.41f, .41f, .41f, .59f, .59f, .59f)
            for (side in state.sides) {
                when (side) {
                    Direction.DOWN -> box(.41f, 0f, .41f, .59f, .41f, .59f)
                    Direction.UP -> box(.41f, .59f, .41f, .59f, 1f, .59f)
                    Direction.NORTH -> box(.41f, .41f, 0f, .59f, .59f, .41f)
                    Direction.SOUTH -> box(.41f, .41f, .59f, .59f, .59f, 1f)
                    Direction.WEST -> box(0f, .41f, .41f, .41f, .59f, .59f)
                    Direction.EAST -> box(.59f, .41f, .41f, 1f, .59f, .59f)
                }
            }
        }
    }
}

private class TankRenderer : BlockEntityRenderer<FluidTankBlockEntity, FluidRenderState> {
    override fun createRenderState() = FluidRenderState()

    override fun extractRenderState(tank: FluidTankBlockEntity, state: FluidRenderState, partialTicks: Float, cameraPosition: Vec3,
        breakProgress: ModelFeatureRenderer.CrumblingOverlay?) {
        super.extractRenderState(tank, state, partialTicks, cameraPosition, breakProgress)
        state.fluid = tank.contents
        state.fraction = (tank.contents.amount.toFloat() / FluidTankBlockEntity.CAPACITY).coerceIn(0f, 1f)
    }

    override fun submit(state: FluidRenderState, poseStack: PoseStack, submitNodeCollector: SubmitNodeCollector, camera: CameraRenderState) {
        if (state.fluid.isEmpty) return
        val height = state.fraction * .98f
        val gas = FluidTankBlockEntity.gaseous(state.fluid)
        val paint = FluidPaint.of(state.fluid, state.lightCoords, if (gas) .65f else 1f)
        submitNodeCollector.submitCustomGeometry(poseStack, FLUID) { pose, buffer ->
            paint.box(buffer, pose, .1f, if (gas) .99f - height else .01f, .1f, .9f, if (gas) .99f else .01f + height, .9f)
        }
    }
}

private val FLUID = RenderTypes.entityTranslucent(TextureAtlas.LOCATION_BLOCKS)

/** A fluid's still sprite, tint and light, resolved once for every box drawn with it in one submit. */
private class FluidPaint(private val sprite: TextureAtlasSprite, private val tint: Int, private val alpha: Int, private val brightness: Int) {
    fun box(vertex: VertexConsumer, pose: PoseStack.Pose, x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float) {
        fun point(x: Float, y: Float, z: Float, u: Float, v: Float, nx: Float, ny: Float, nz: Float) {
            vertex.addVertex(pose, x, y, z).setColor(tint shr 16 and 255, tint shr 8 and 255, tint and 255, alpha)
                .setUv(sprite.getU(u), sprite.getV(v)).setOverlay(OverlayTexture.NO_OVERLAY).setLight(brightness).setNormal(pose, nx, ny, nz)
        }
        point(x0, y0, z0, 0f, 1f, 0f, 0f, -1f); point(x0, y1, z0, 0f, 0f, 0f, 0f, -1f)
        point(x1, y1, z0, 1f, 0f, 0f, 0f, -1f); point(x1, y0, z0, 1f, 1f, 0f, 0f, -1f)
        point(x1, y0, z1, 0f, 1f, 0f, 0f, 1f); point(x1, y1, z1, 0f, 0f, 0f, 0f, 1f)
        point(x0, y1, z1, 1f, 0f, 0f, 0f, 1f); point(x0, y0, z1, 1f, 1f, 0f, 0f, 1f)
        point(x0, y0, z1, 0f, 1f, -1f, 0f, 0f); point(x0, y1, z1, 0f, 0f, -1f, 0f, 0f)
        point(x0, y1, z0, 1f, 0f, -1f, 0f, 0f); point(x0, y0, z0, 1f, 1f, -1f, 0f, 0f)
        point(x1, y0, z0, 0f, 1f, 1f, 0f, 0f); point(x1, y1, z0, 0f, 0f, 1f, 0f, 0f)
        point(x1, y1, z1, 1f, 0f, 1f, 0f, 0f); point(x1, y0, z1, 1f, 1f, 1f, 0f, 0f)
        point(x0, y1, z0, 0f, 0f, 0f, 1f, 0f); point(x0, y1, z1, 0f, 1f, 0f, 1f, 0f)
        point(x1, y1, z1, 1f, 1f, 0f, 1f, 0f); point(x1, y1, z0, 1f, 0f, 0f, 1f, 0f)
        point(x0, y0, z1, 0f, 0f, 0f, -1f, 0f); point(x0, y0, z0, 0f, 1f, 0f, -1f, 0f)
        point(x1, y0, z0, 1f, 1f, 0f, -1f, 0f); point(x1, y0, z1, 1f, 0f, 0f, -1f, 0f)
    }

    companion object {
        fun of(fluid: FluidStack, light: Int, opacity: Float): FluidPaint {
            val (sprite, tint) = FluidClient.still(fluid)
            val brightness = maxOf(light and 0xffff, fluid.fluidType.getLightLevel(fluid) shl 4) or (light and -0x10000)
            return FluidPaint(sprite, tint, ((tint ushr 24) * opacity).toInt(), brightness)
        }
    }
}
