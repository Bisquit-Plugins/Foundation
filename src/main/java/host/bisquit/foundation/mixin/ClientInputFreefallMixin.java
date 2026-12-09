package host.bisquit.foundation.mixin;

import net.minecraft.client.player.ClientInput;
import net.minecraft.world.phys.Vec2;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Lets freefall slow the movement input it reads in {@code MovementInputUpdateEvent}; the vector has no setter. */
@Mixin(ClientInput.class)
public interface ClientInputFreefallMixin {
    @Accessor("moveVector")
    void foundation$setMoveVector(Vec2 moveVector);
}
