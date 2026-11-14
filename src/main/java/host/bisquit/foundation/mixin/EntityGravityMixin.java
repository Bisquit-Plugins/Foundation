package host.bisquit.foundation.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import host.bisquit.foundation.world.physics.Gravity;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Entity.class)
abstract class EntityGravityMixin {
    @ModifyReturnValue(method = "getGravity", at = @At("RETURN"))
    private double foundation$gravity(double gravity) {
        return Gravity.entityGravity((Entity) (Object) this, gravity);
    }
}
