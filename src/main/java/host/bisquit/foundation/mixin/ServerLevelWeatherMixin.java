package host.bisquit.foundation.mixin;

import host.bisquit.foundation.weather.WeatherFeature;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Space dimensions with weather of their own skip vanilla's weather cycle, which follows the Overworld's. */
@Mixin(ServerLevel.class)
abstract class ServerLevelWeatherMixin {
    @Inject(method = "advanceWeatherCycle", at = @At("HEAD"), cancellable = true)
    private void foundation$ownWeather(CallbackInfo callback) {
        if (WeatherFeature.drivesWeather((ServerLevel) (Object) this)) callback.cancel();
    }
}
