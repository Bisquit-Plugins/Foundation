package host.bisquit.foundation.mixin;

import host.bisquit.foundation.utility.client.CryogenicView;
import host.bisquit.foundation.world.zerog.client.ZeroGClient;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Poses players floating in space or asleep in a cryogenic chamber; no event runs between the model's own posing and its rendering. */
@Mixin(HumanoidModel.class)
abstract class HumanoidModelFreefallMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void foundation$freefallPose(LivingEntity entity, float swing, float amount, float age, float yaw, float pitch, CallbackInfo callback) {
        ZeroGClient.pose((HumanoidModel<?>) (Object) this, entity, swing, amount);
        CryogenicView.pose((HumanoidModel<?>) (Object) this, entity, age);
    }
}
