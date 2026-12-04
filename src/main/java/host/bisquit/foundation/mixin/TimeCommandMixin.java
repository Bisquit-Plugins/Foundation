package host.bisquit.foundation.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;
import host.bisquit.foundation.space.DayLength;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.commands.TimeCommand;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** {@code /time set} and {@code /time add} change a space dimension's own clock only when run from inside it. */
@Mixin(TimeCommand.class)
abstract class TimeCommandMixin {
    @WrapWithCondition(method = {"setTime", "addTime"},
        at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;setDayTime(J)V"))
    private static boolean foundation$sourceClock(ServerLevel level, long time, @Local(argsOnly = true) CommandSourceStack source) {
        return DayLength.timeCommandReaches(level, source.getLevel());
    }
}
