package host.bisquit.foundation.gsmachine.client

import com.mojang.blaze3d.vertex.PoseStack
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.gsmachine.AreaBlockEntity
import host.bisquit.foundation.gsmachine.AreaKind
import host.bisquit.foundation.gsmachine.HydroponicFarmBlockEntity
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.LightTexture
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.RenderType
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.client.resources.model.ModelResourceLocation
import net.minecraft.util.RandomSource
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.world.inventory.InventoryMenu
import net.minecraft.world.phys.AABB
import java.util.WeakHashMap
import net.neoforged.neoforge.client.model.data.ModelData

/** The imported farm OBJ is baked by its block model; this draws its current plant at the original scale. */
class HydroponicRenderer(context: BlockEntityRendererProvider.Context) : BlockEntityRenderer<HydroponicFarmBlockEntity> {
    private val blocks = context.blockRenderDispatcher

    @Suppress("TYPE_MISMATCH_BASED_ON_JAVA_ANNOTATIONS")
    override fun render(farm: HydroponicFarmBlockEntity, partialTick: Float, pose: PoseStack, buffers: MultiBufferSource, light: Int, overlay: Int) {
        val plant = farm.plantState ?: return
        pose.pushPose()
        pose.translate(0.195, 0.3575, 0.195)
        pose.scale(0.65f, 0.65f, 0.65f)
        blocks.renderSingleBlock(plant, pose, buffers, light, overlay, ModelData.EMPTY, null)
        pose.popPose()
    }
}

class AreaRenderer : BlockEntityRenderer<AreaBlockEntity> {
    override fun render(machine: AreaBlockEntity, partialTick: Float, pose: PoseStack, buffers: MultiBufferSource, light: Int, overlay: Int) {
        if (!machine.visible || machine.bubbleSize <= 0f) return
        val model = Minecraft.getInstance().modelManager.getModel(MODEL)
        val consumer = buffers.getBuffer(RenderType.entityTranslucent(InventoryMenu.BLOCK_ATLAS))
        val random = RandomSource.create(42)
        pose.pushPose()
        pose.translate(0.5, 1.0, 0.5)
        pose.scale(machine.bubbleSize, machine.bubbleSize, machine.bubbleSize)
        val red = if (machine.kind == AreaKind.RADIATION) 0.45f else 0f
        val green = if (machine.kind == AreaKind.RADIATION) 0f else 1f
        val blue = if (machine.kind == AreaKind.RADIATION) 0.1f else 1f
        for (quad in model.getQuads(null, null, random)) {
            consumer.putBulkData(pose.last(), quad, red, green, blue, 30f / 255, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY)
        }
        pose.popPose()
    }

    override fun getRenderBoundingBox(machine: AreaBlockEntity) = AABB(machine.blockPos).inflate(machine.bubbleSize.toDouble())
    override fun shouldRenderOffScreen(machine: AreaBlockEntity) = true

    companion object {
        val MODEL = ModelResourceLocation.standalone(Foundation.id("block/radiation_stabiliser_bubble"))
    }
}

/** The opt-in gravity border uses the legacy critical-hit particles, emitted once per game tick. */
class GravityBorderRenderer : BlockEntityRenderer<AreaBlockEntity> {
    private val emitted = WeakHashMap<AreaBlockEntity, Long>()

    override fun render(machine: AreaBlockEntity, partialTick: Float, pose: PoseStack, buffers: MultiBufferSource, light: Int, overlay: Int) {
        if (!machine.active || !machine.visible) return
        val level = machine.level ?: return
        if (emitted.put(machine, level.gameTime) == level.gameTime) return
        val radius = machine.radius
        val pos = machine.blockPos
        fun particle(x: Int, y: Int, z: Int) = level.addParticle(ParticleTypes.ENCHANTED_HIT,
            pos.x + x + level.random.nextDouble() - 0.5, pos.y + y + level.random.nextDouble() - 0.5,
            pos.z + z + level.random.nextDouble() - 0.5, 0.0, 0.0, 0.0)
        for (y in -4 until 16) for (offset in -radius..radius + 1) {
            if (offset == -radius || offset == radius + 1 || y == -4 || y == 15) {
                particle(offset, y, -radius)
                particle(offset, y, radius + 1)
                particle(-radius, y, offset)
                particle(radius + 1, y, offset)
            }
        }
    }

    override fun shouldRenderOffScreen(machine: AreaBlockEntity) = true
    override fun getRenderBoundingBox(machine: AreaBlockEntity) = AABB(machine.blockPos).inflate(machine.radius.toDouble(), 16.0, machine.radius.toDouble())
}
