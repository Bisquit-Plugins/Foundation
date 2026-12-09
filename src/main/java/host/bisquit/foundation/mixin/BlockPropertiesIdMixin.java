package host.bisquit.foundation.mixin;

import host.bisquit.foundation.core.registry.PendingId;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Gives block properties the id of the block a content module is constructing (see PendingId). */
@Mixin(BlockBehaviour.Properties.class)
abstract class BlockPropertiesIdMixin {
    @Shadow
    private ResourceKey<Block> id;

    @Inject(method = {"effectiveDrops", "effectiveDescriptionId"}, at = @At("HEAD"))
    private void foundation$pendingId(CallbackInfoReturnable<?> callback) {
        ResourceKey<Block> pending = PendingId.block();
        if (pending != null) id = pending;
    }
}
