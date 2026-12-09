package host.bisquit.foundation.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import host.bisquit.foundation.fluid.SpaceFluidType;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.fluids.FluidType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LivingEntity.class)
abstract class LivingEntityGasJumpMixin {
    @ModifyExpressionValue(method = "aiStep", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/EntityFluidInteraction;getMaxHeightFluidType()Lnet/neoforged/neoforge/fluids/FluidType;"))
    private FluidType foundation$jumpFluid(FluidType type) {
        return SpaceFluidType.jumpFluid((LivingEntity) (Object) this, type);
    }
}
