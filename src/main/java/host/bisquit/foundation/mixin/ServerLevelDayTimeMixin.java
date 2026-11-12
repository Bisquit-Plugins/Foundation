package host.bisquit.foundation.mixin;

import host.bisquit.foundation.space.DayLength;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Time set in a space dimension, by sleeping or by command, goes to that dimension's own clock. */
@Mixin(ServerLevel.class)
abstract class ServerLevelDayTimeMixin {
    @Inject(method = "setDayTime", at = @At("HEAD"), cancellable = true)
    private void foundation$ownClock(long time, CallbackInfo callback) {
        if (DayLength.setDayTime((ServerLevel) (Object) this, time)) callback.cancel();
    }
}
