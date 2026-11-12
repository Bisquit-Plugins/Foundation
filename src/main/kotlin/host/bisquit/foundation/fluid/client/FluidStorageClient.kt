package host.bisquit.foundation.fluid.client

import com.mojang.blaze3d.vertex.PoseStack
import host.bisquit.foundation.fluid.pipe.FluidPipeBlock
import host.bisquit.foundation.fluid.pipe.FluidPipeBlockEntity
import host.bisquit.foundation.fluid.pipe.FluidPipes
import host.bisquit.foundation.fluid.tank.FluidTankBlockEntity
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.ItemBlockRenderTypes
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.RenderType
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.core.Direction
import net.minecraft.world.inventory.InventoryMenu
import net.minecraft.world.level.block.PipeBlock
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent
import net.neoforged.neoforge.client.event.EntityRenderersEvent
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions
import net.neoforged.neoforge.fluids.FluidStack

object FluidStorageClient {
    fun register(bus: IEventBus) {
        bus.addListener(::renderers)
        bus.addListener(::setup)
    }

    private fun renderers(event: EntityRenderersEvent.RegisterRenderers) {
        event.registerBlockEntityRenderer(FluidPipes.PIPE.get()) { PipeRenderer() }
        event.registerBlockEntityRenderer(FluidPipes.TANK.get()) { TankRenderer() }
    }

    private fun setup(event: FMLClientSetupEvent) {
        event.enqueueWork {
            FluidPipes.PIPE.get().validBlocks.forEach { ItemBlockRenderTypes.setRenderLayer(it, RenderType.cutout()) }
            FluidPipes.TANK.get().validBlocks.forEach { ItemBlockRenderTypes.setRenderLayer(it, RenderType.cutout()) }
        }
    }
}

private class PipeRenderer : BlockEntityRenderer<FluidPipeBlockEntity> {
    override fun render(pipe: FluidPipeBlockEntity, partialTick: Float, poses: PoseStack, buffers: MultiBufferSource, light: Int, overlay: Int) {
        if ((pipe.blockState.block as? FluidPipeBlock)?.enclosed != false || pipe.renderFluid.isEmpty || pipe.renderFraction <= 0f) return
        val gas = FluidTankBlockEntity.gaseous(pipe.renderFluid)
        val fraction = pipe.renderFraction.coerceIn(0f, 1f)
        val opacity = if (gas) fraction else 1f
        fun box(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float) {
            fluidBox(pipe.renderFluid, poses, buffers, light, x0, y0, z0, x1, if (gas) y1 else y0 + (y1 - y0) * fraction, z1, opacity)
        }
        box(.41f, .41f, .41f, .59f, .59f, .59f)
        Direction.entries.filter { pipe.blockState.getValue(PipeBlock.PROPERTY_BY_DIRECTION.getValue(it)) }.forEach { side ->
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

private class TankRenderer : BlockEntityRenderer<FluidTankBlockEntity> {
    override fun render(tank: FluidTankBlockEntity, partialTick: Float, poses: PoseStack, buffers: MultiBufferSource, light: Int, overlay: Int) {
        if (tank.contents.isEmpty) return
        val fraction = tank.contents.amount.toFloat() / FluidTankBlockEntity.CAPACITY
        val height = fraction.coerceIn(0f, 1f) * .98f
        val gas = FluidTankBlockEntity.gaseous(tank.contents)
        fluidBox(tank.contents, poses, buffers, light, .1f, if (gas) .99f - height else .01f, .1f,
            .9f, if (gas) .99f else .01f + height, .9f, if (gas) .65f else 1f)
    }
}

private fun fluidBox(fluid: FluidStack, poses: PoseStack, buffers: MultiBufferSource, light: Int,
    x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, opacity: Float,
) {
    val extension = IClientFluidTypeExtensions.of(fluid.fluid)
    val texture = extension.getStillTexture(fluid) ?: return
    val sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(texture)
    val tint = extension.getTintColor(fluid)
    val alpha = ((tint ushr 24) * opacity).toInt()
    val vertex = buffers.getBuffer(RenderType.entityTranslucent(InventoryMenu.BLOCK_ATLAS))
    val pose = poses.last()
    val brightness = maxOf(light and 0xffff, fluid.fluidType.getLightLevel(fluid) shl 4) or (light and -0x10000)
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
