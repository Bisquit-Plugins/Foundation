package host.bisquit.foundation.mixin;

import com.mojang.serialization.Lifecycle;
import net.minecraft.client.gui.screens.worldselection.WorldOpenFlows;
import net.minecraft.world.level.storage.WorldData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(WorldOpenFlows.class)
abstract class WorldOpenFlowsMixin {
    @Redirect(method = "openWorldCheckWorldStemCompatibility", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/storage/WorldData;worldGenSettingsLifecycle()Lcom/mojang/serialization/Lifecycle;"))
    private Lifecycle foundation$dimensionLifecycle(WorldData data) {
        Lifecycle lifecycle = data.worldGenSettingsLifecycle();
        return lifecycle == Lifecycle.experimental() ? Lifecycle.stable() : lifecycle;
    }
}
