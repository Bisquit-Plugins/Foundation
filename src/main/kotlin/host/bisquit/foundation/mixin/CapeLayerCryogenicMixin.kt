package host.bisquit.foundation.mixin

import com.llamalad7.mixinextras.injector.ModifyExpressionValue
import com.llamalad7.mixinextras.sugar.Local
import host.bisquit.foundation.utility.client.CryogenicView
import net.minecraft.client.player.AbstractClientPlayer
import net.minecraft.client.renderer.entity.layers.CapeLayer
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.injection.At

@Mixin(CapeLayer::class)
abstract class CapeLayerCryogenicMixin {
    @ModifyExpressionValue(
        method = ["render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/player/AbstractClientPlayer;FFFFFF)V"],
        at = [At(value = "INVOKE", target = "Lnet/minecraft/client/player/AbstractClientPlayer;isInvisible()Z")]
    )
    private fun hideChamberCape(invisible: Boolean, @Local(argsOnly = true) player: AbstractClientPlayer) =
        invisible || CryogenicView.upright(player)
}
