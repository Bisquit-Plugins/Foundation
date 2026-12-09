package host.bisquit.foundation.mixin;

import host.bisquit.foundation.core.registry.PendingId;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Gives item properties the id of the item a content module is constructing (see PendingId). */
@Mixin(Item.Properties.class)
abstract class ItemPropertiesIdMixin {
    @Shadow
    private ResourceKey<Item> id;

    @Inject(method = "itemIdOrThrow", at = @At("HEAD"))
    private void foundation$pendingId(CallbackInfoReturnable<ResourceKey<Item>> callback) {
        ResourceKey<Item> pending = PendingId.item();
        if (pending != null) id = pending;
    }
}
