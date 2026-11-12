package host.bisquit.foundation.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import host.bisquit.foundation.utility.client.CryogenicView;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A player asleep in a cryogenic chamber stands in it, where the renderer lays every sleeper down. */
@Mixin(LivingEntityRenderer.class)
abstract class LivingEntityRendererCryogenicMixin {
    @ModifyExpressionValue(
        method = {"render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", "setupRotations"},
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;hasPose(Lnet/minecraft/world/entity/Pose;)Z"))
    private boolean foundation$standInChamber(boolean lying, @Local(argsOnly = true) LivingEntity entity) {
        return lying && !CryogenicView.upright(entity);
    }
}
