package host.bisquit.foundation.mixin;

import host.bisquit.foundation.world.physics.Gravity;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
abstract class EntityGravityMixin {
    @Inject(method = "getGravity", at = @At("RETURN"), cancellable = true)
    private void foundation$gravity(CallbackInfoReturnable<Double> callback) {
        callback.setReturnValue(Gravity.entityGravity((Entity) (Object) this, callback.getReturnValueD()));
    }
}
