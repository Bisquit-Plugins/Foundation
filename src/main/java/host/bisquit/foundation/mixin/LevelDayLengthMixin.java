package host.bisquit.foundation.mixin;

import host.bisquit.foundation.space.DayLength;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelTimeAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Light, daylight checks and sunrise colors follow the body's own day, as the sky and solar panels already do, and
 * every reading of the time goes to the dimension's own clock.
 */
@Mixin(Level.class)
abstract class LevelDayLengthMixin implements LevelTimeAccess {
    @Override
    public float getTimeOfDay(float partialTick) {
        return DayLength.timeOfDay((Level) (Object) this, LevelTimeAccess.super.getTimeOfDay(partialTick));
    }

    @Override
    public long dayTime() {
        return ((Level) (Object) this).getDayTime();
    }

    @Inject(method = "getDayTime", at = @At("RETURN"), cancellable = true)
    private void foundation$ownClock(CallbackInfoReturnable<Long> callback) {
        callback.setReturnValue(DayLength.dayTime((Level) (Object) this, callback.getReturnValueJ()));
    }
}
