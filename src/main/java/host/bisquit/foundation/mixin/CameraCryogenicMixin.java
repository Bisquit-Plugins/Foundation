package host.bisquit.foundation.mixin;

import host.bisquit.foundation.utility.client.CryogenicView;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A player asleep in a cryogenic chamber watches it from outside; the camera's position has no event. */
@Mixin(Camera.class)
abstract class CameraCryogenicMixin {
    @Shadow
    protected abstract void setPosition(Vec3 position);

    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Inject(method = "setup", at = @At("TAIL"))
    private void foundation$watchSleeper(BlockGetter level, Entity entity, boolean detached, boolean mirrored, float partialTick, CallbackInfo callback) {
        CryogenicView.Shot shot = CryogenicView.shot(entity, partialTick);
        if (shot == null) return;
        setRotation(shot.yaw, shot.pitch);
        setPosition(shot.position);
    }
}
