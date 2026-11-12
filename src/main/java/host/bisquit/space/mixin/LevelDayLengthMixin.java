package host.bisquit.space.mixin;

import host.bisquit.space.space.DayLength;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelTimeAccess;
import org.spongepowered.asm.mixin.Mixin;

/** Light, daylight checks and sunrise colors follow the body's own day, as the sky and solar panels already do. */
@Mixin(Level.class)
abstract class LevelDayLengthMixin implements LevelTimeAccess {
    @Override
    public float getTimeOfDay(float partialTick) {
        return DayLength.timeOfDay((Level) (Object) this, LevelTimeAccess.super.getTimeOfDay(partialTick));
    }
}
