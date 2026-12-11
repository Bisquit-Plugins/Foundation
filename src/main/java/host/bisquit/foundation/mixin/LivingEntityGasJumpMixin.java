package host.bisquit.foundation.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import host.bisquit.foundation.fluid.GasFluid;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.Fluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LivingEntity.class)
abstract class LivingEntityGasJumpMixin {
    @ModifyExpressionValue(method = "aiStep", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/EntityFluidInteraction;getFluidsToJumpIn(D)Ljava/util/List;"))
    private List<Holder<Fluid>> foundation$jumpFluids(List<Holder<Fluid>> fluids) {
        return GasFluid.jumpFluids((LivingEntity) (Object) this, fluids);
    }
}
