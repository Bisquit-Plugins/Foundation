package host.bisquit.foundation.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import host.bisquit.foundation.sky.client.SideSunShading;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.block.model.BakedQuad;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Block light softens side sun shading per vertex; only here are a block face's shade and light known together. */
@Mixin(ModelBlockRenderer.class)
abstract class ModelBlockRendererShadeMixin {
    @ModifyArg(method = "putQuadData", index = 2, at = @At(value = "INVOKE",
        target = "Lcom/mojang/blaze3d/vertex/VertexConsumer;putBulkData(Lcom/mojang/blaze3d/vertex/PoseStack$Pose;Lnet/minecraft/client/renderer/block/model/BakedQuad;[FFFFF[IIZ)V"))
    private float[] foundation$blockLight(PoseStack.Pose pose, BakedQuad quad, float[] brightness, float red, float green, float blue,
        float alpha, int[] lightmap, int overlay, boolean readExistingColor) {
        return SideSunShading.withBlockLight(brightness, quad, lightmap);
    }
}
