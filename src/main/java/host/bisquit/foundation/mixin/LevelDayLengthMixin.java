package host.bisquit.foundation.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import host.bisquit.foundation.space.DayLength;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelTimeAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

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

    @ModifyReturnValue(method = "getDayTime", at = @At("RETURN"))
    private long foundation$ownClock(long shared) {
        return DayLength.dayTime((Level) (Object) this, shared);
    }
}
