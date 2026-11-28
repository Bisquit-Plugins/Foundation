package host.bisquit.foundation.mixin;

import host.bisquit.foundation.core.test.GameTestSelection;
import java.lang.reflect.Method;
import java.util.Set;
import net.minecraft.gametest.framework.GameTestRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Leaves out the game tests of classes not selected to run; NeoForge only filters by namespace. */
@Mixin(GameTestRegistry.class)
abstract class GameTestRegistrySelectionMixin {
    @Inject(method = "register(Ljava/lang/reflect/Method;Ljava/util/Set;)V", at = @At("HEAD"), cancellable = true)
    private static void foundation$selected(Method method, Set<String> namespaces, CallbackInfo callback) {
        if (!GameTestSelection.accepts(method)) callback.cancel();
    }
}
