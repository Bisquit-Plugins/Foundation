package host.bisquit.foundation.mixin;

import host.bisquit.foundation.sky.client.SideSunShading;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.CardinalLighting;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Block faces turned toward a side sun are brighter. A dimension type only picks between vanilla's two fixed
 * cardinal lightings, so the side sun's own one comes from here.
 */
@Mixin(ClientLevel.class)
abstract class ClientLevelShadeMixin {
    @Inject(method = "cardinalLighting", at = @At("HEAD"), cancellable = true)
    private void foundation$sideSun(CallbackInfoReturnable<CardinalLighting> callback) {
        CardinalLighting lighting = SideSunShading.lighting((ClientLevel) (Object) this);
        if (lighting != null) callback.setReturnValue(lighting);
    }
}
