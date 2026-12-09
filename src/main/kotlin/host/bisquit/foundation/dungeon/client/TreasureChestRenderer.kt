package host.bisquit.foundation.dungeon.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.math.Axis
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.dungeon.DungeonChestBlockEntity
import host.bisquit.foundation.dungeon.DungeonTier
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState
import net.minecraft.client.renderer.feature.ModelFeatureRenderer
import net.minecraft.client.renderer.rendertype.RenderTypes
import net.minecraft.client.renderer.state.level.CameraRenderState
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.core.Direction
import net.minecraft.world.level.block.ChestBlock
import net.minecraft.world.level.block.state.properties.ChestType
import net.minecraft.world.phys.Vec3

class TreasureChestRenderState : BlockEntityRenderState() {
    var type = ChestType.SINGLE
    var facing = Direction.SOUTH
    var openness = 0f
    var locked = true
    var tier = DungeonTier.MOON
}

class TreasureChestRenderer(context: BlockEntityRendererProvider.Context) : BlockEntityRenderer<DungeonChestBlockEntity, TreasureChestRenderState> {
    private val single = TreasureChestModel(context.bakeLayer(DungeonClient.CHEST))
    private val large = TreasureChestModel(context.bakeLayer(DungeonClient.LARGE_CHEST))

    override fun createRenderState() = TreasureChestRenderState()

    override fun extractRenderState(chest: DungeonChestBlockEntity, state: TreasureChestRenderState, partialTicks: Float, camera: Vec3,
        breakProgress: ModelFeatureRenderer.CrumblingOverlay?) {
        super.extractRenderState(chest, state, partialTicks, camera, breakProgress)
        val block = chest.blockState
        state.type = block.getValue(ChestBlock.TYPE)
        state.facing = block.getValue(ChestBlock.FACING)
        state.locked = chest.locked
        state.tier = chest.tier
        state.openness = chest.getOpenNess(partialTicks)
        if (state.type != ChestType.SINGLE) {
            val other = chest.level?.getBlockEntity(chest.blockPos.relative(ChestBlock.getConnectedDirection(block))) as? DungeonChestBlockEntity
            state.openness = maxOf(state.openness, other?.getOpenNess(partialTicks) ?: 0f)
        }
    }

    override fun submit(state: TreasureChestRenderState, pose: PoseStack, collector: SubmitNodeCollector, camera: CameraRenderState) {
        if (state.type == ChestType.LEFT) return
        pose.pushPose()
        pose.translate(0f, 1f, 1f)
        pose.scale(1f, -1f, -1f)
        pose.translate(0.5f, 0.5f, 0.5f)
        val angle = when (state.facing) {
            Direction.NORTH -> 180f
            Direction.WEST -> 90f
            Direction.EAST -> -90f
            else -> 0f
        }
        pose.rotateDegrees(Axis.YP, angle)
        pose.translate(-0.5f, -0.5f, -0.5f)
        collector.submitModel(if (state.type == ChestType.SINGLE) single else large, state, pose, TYPES.getValue(state.tier),
            state.lightCoords, OverlayTexture.NO_OVERLAY, 0)
        pose.popPose()
    }
}

private val TYPES = DungeonTier.entries.associateWith { RenderTypes.entityCutout(Foundation.id("textures/model/${it.texture}.png")) }
