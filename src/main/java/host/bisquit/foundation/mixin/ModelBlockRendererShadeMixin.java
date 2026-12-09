package host.bisquit.foundation.mixin;

import com.mojang.blaze3d.vertex.QuadInstance;
import host.bisquit.foundation.sky.client.SideSunShading;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.BlockQuadOutput;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Block light softens side sun shading per vertex; only here are a block face's shade and light known together. */
@Mixin(ModelBlockRenderer.class)
abstract class ModelBlockRendererShadeMixin {
    @Shadow
    @Final
    private QuadInstance quadInstance;

    @Inject(method = "putQuadWithTint", at = @At("HEAD"))
    private void foundation$blockLight(BlockQuadOutput output, float x, float y, float z, BlockAndTintGetter level, BlockState state, BlockPos pos,
        BakedQuad quad, CallbackInfo callback) {
        SideSunShading.withBlockLight(level, quad, quadInstance);
    }
}
