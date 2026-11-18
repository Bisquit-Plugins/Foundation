package host.bisquit.foundation.mixin;

import host.bisquit.foundation.sky.client.SideSunShading;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Block faces turned toward a side sun are brighter; face shading has no event or dimension effects hook. */
@Mixin(ClientLevel.class)
abstract class ClientLevelShadeMixin {
    @Inject(method = "getShade(Lnet/minecraft/core/Direction;Z)F", at = @At("HEAD"), cancellable = true)
    private void foundation$faceSun(Direction direction, boolean shade, CallbackInfoReturnable<Float> callback) {
        if (!shade) return;
        Float sun = SideSunShading.shade((ClientLevel) (Object) this, direction.getStepX(), direction.getStepY());
        if (sun != null) callback.setReturnValue(sun);
    }

    @Inject(method = "getShade(FFFZ)F", at = @At("HEAD"), cancellable = true)
    private void foundation$normalSun(float x, float y, float z, boolean shade, CallbackInfoReturnable<Float> callback) {
        if (!shade) return;
        Float sun = SideSunShading.shade((ClientLevel) (Object) this, x, y);
        if (sun != null) callback.setReturnValue(sun);
    }
}
