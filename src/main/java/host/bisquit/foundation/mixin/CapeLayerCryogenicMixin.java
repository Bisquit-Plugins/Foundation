package host.bisquit.foundation.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import host.bisquit.foundation.utility.client.CryogenicView;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.layers.CapeLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A player standing in a cryogenic chamber draws no cape. */
@Mixin(CapeLayer.class)
abstract class CapeLayerCryogenicMixin {
    @ModifyExpressionValue(
        method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/player/AbstractClientPlayer;FFFFFF)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/AbstractClientPlayer;isInvisible()Z"))
    private boolean foundation$hideChamberCape(boolean invisible, @Local(argsOnly = true) AbstractClientPlayer player) {
        return invisible || CryogenicView.upright(player);
    }
}
