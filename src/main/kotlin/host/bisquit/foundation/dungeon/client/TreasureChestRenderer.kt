package host.bisquit.foundation.dungeon.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.math.Axis
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.dungeon.DungeonChestBlockEntity
import host.bisquit.foundation.dungeon.DungeonTier
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.RenderType
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider
import net.minecraft.core.Direction
import net.minecraft.world.level.block.ChestBlock
import net.minecraft.world.level.block.state.properties.ChestType

class TreasureChestRenderer(context: BlockEntityRendererProvider.Context) : BlockEntityRenderer<DungeonChestBlockEntity> {
    private val single = TreasureChestModel(context.bakeLayer(DungeonClient.CHEST))
    private val large = TreasureChestModel(context.bakeLayer(DungeonClient.LARGE_CHEST))

    override fun render(chest: DungeonChestBlockEntity, partial: Float, pose: PoseStack, buffers: MultiBufferSource, light: Int, overlay: Int) {
        val state = chest.blockState
        val type = state.getValue(ChestBlock.TYPE)
        if (type == ChestType.LEFT) return
        val model = if (type == ChestType.SINGLE) single else large
        var openness = chest.getOpenNess(partial)
        if (type != ChestType.SINGLE) {
            val other = chest.level?.getBlockEntity(chest.blockPos.relative(ChestBlock.getConnectedDirection(state))) as? DungeonChestBlockEntity
            openness = maxOf(openness, other?.getOpenNess(partial) ?: 0f)
        }
        model.animate(openness, chest.locked)
        pose.pushPose()
        pose.translate(0f, 1f, 1f)
        pose.scale(1f, -1f, -1f)
        pose.translate(0.5f, 0.5f, 0.5f)
        val angle = when (state.getValue(ChestBlock.FACING)) {
            Direction.NORTH -> 180f
            Direction.WEST -> 90f
            Direction.EAST -> -90f
            else -> 0f
        }
        pose.mulPose(Axis.YP.rotationDegrees(angle))
        pose.translate(-0.5f, -0.5f, -0.5f)
        model.root.render(pose, buffers.getBuffer(TYPES.getValue(chest.tier)), light, overlay)
        pose.popPose()
    }
}

private val TYPES = DungeonTier.entries.associateWith { RenderType.entityCutout(Foundation.id("textures/model/${it.texture}.png")) }
