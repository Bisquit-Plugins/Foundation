package host.bisquit.foundation.gadget.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.math.Axis
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.gadget.HangingSchematic
import host.bisquit.foundation.gadget.Schematics
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.entity.EntityRenderer
import net.minecraft.client.renderer.entity.EntityRendererProvider
import net.minecraft.client.renderer.entity.state.EntityRenderState
import net.minecraft.client.renderer.rendertype.RenderTypes
import net.minecraft.client.renderer.state.level.CameraRenderState
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.Identifier

internal class SchematicRenderState : EntityRenderState() {
    var texture: Identifier = DEFAULT_TEXTURE
    var yaw = 0f
}

internal class SchematicRenderer(context: EntityRendererProvider.Context) :
    EntityRenderer<HangingSchematic, SchematicRenderState>(context) {
    override fun createRenderState() = SchematicRenderState()

    override fun extractRenderState(entity: HangingSchematic, state: SchematicRenderState, partialTicks: Float) {
        super.extractRenderState(entity, state, partialTicks)
        state.texture = TEXTURES[BuiltInRegistries.ITEM.getKey(entity.item.item).path] ?: DEFAULT_TEXTURE
        state.yaw = entity.yRot
    }

    override fun submit(state: SchematicRenderState, pose: PoseStack, collector: SubmitNodeCollector, camera: CameraRenderState) {
        pose.pushPose()
        pose.rotateDegrees(Axis.YP, 180f - state.yaw)
        pose.scale(0.0625f, 0.0625f, 0.0625f)
        val light = state.lightCoords
        collector.submitCustomGeometry(pose, RenderTypes.entitySolid(state.texture)) { last, consumer ->
            for (i in GEOMETRY.indices step STRIDE) {
                consumer.addVertex(last, GEOMETRY[i], GEOMETRY[i + 1], GEOMETRY[i + 2])
                    .setColor(-1).setUv(GEOMETRY[i + 3], GEOMETRY[i + 4]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                    .setNormal(last, GEOMETRY[i + 5], GEOMETRY[i + 6], GEOMETRY[i + 7])
            }
        }
        pose.popPose()
        super.submit(state, pose, collector, camera)
    }
}

private val TEXTURES = Schematics.items.mapValues { (_, texture) -> Foundation.id("textures/item/$texture.png") }
private val DEFAULT_TEXTURE: Identifier = Foundation.id("textures/item/schematic_buggy.png")
private const val STRIDE = 8

/** Four 16-unit tiles of a one-unit-thick board: x, y, z, u, v and the face normal per vertex. */
private val GEOMETRY = buildList {
    fun face(nx: Float, ny: Float, nz: Float, vararg vertices: FloatArray) = vertices.forEach { addAll(it.toList() + listOf(nx, ny, nz)) }
    for (i in 0 until 2) for (j in 0 until 2) {
        val a = -16f + (i + 1) * 16
        val b = -16f + i * 16
        val c = -16f + (j + 1) * 16
        val d = -16f + j * 16
        val u0 = (32 - i * 16) / 32f
        val u1 = (32 - (i + 1) * 16) / 32f
        val v0 = (32 - j * 16) / 32f
        val v1 = (32 - (j + 1) * 16) / 32f
        face(0f, 0f, -1f, floatArrayOf(a, d, -0.5f, u1, v0), floatArrayOf(b, d, -0.5f, u0, v0),
            floatArrayOf(b, c, -0.5f, u0, v1), floatArrayOf(a, c, -0.5f, u1, v1))
        face(0f, 0f, 1f, floatArrayOf(a, c, 0.5f, 0.75f, 0f), floatArrayOf(b, c, 0.5f, 0.8125f, 0f),
            floatArrayOf(b, d, 0.5f, 0.8125f, 0.0625f), floatArrayOf(a, d, 0.5f, 0.75f, 0.0625f))
        face(0f, 1f, 0f, floatArrayOf(a, c, -0.5f, 0.75f, 0.001953125f), floatArrayOf(b, c, -0.5f, 0.8125f, 0.001953125f),
            floatArrayOf(b, c, 0.5f, 0.8125f, 0.001953125f), floatArrayOf(a, c, 0.5f, 0.75f, 0.001953125f))
        face(0f, -1f, 0f, floatArrayOf(a, d, 0.5f, 0.75f, 0.001953125f), floatArrayOf(b, d, 0.5f, 0.8125f, 0.001953125f),
            floatArrayOf(b, d, -0.5f, 0.8125f, 0.001953125f), floatArrayOf(a, d, -0.5f, 0.75f, 0.001953125f))
        face(-1f, 0f, 0f, floatArrayOf(a, c, 0.5f, 0.7519531f, 0f), floatArrayOf(a, d, 0.5f, 0.7519531f, 0.0625f),
            floatArrayOf(a, d, -0.5f, 0.7519531f, 0.0625f), floatArrayOf(a, c, -0.5f, 0.7519531f, 0f))
        face(1f, 0f, 0f, floatArrayOf(b, c, -0.5f, 0.7519531f, 0f), floatArrayOf(b, d, -0.5f, 0.7519531f, 0.0625f),
            floatArrayOf(b, d, 0.5f, 0.7519531f, 0.0625f), floatArrayOf(b, c, 0.5f, 0.7519531f, 0f))
    }
}.toFloatArray()
