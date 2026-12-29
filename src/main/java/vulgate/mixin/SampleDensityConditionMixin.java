package vulgate.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.level.levelgen.SurfaceRules;
import org.spongepowered.asm.mixin.Mixin;
import vulgate.surface.LazyCondition;

@Mixin(targets = "dev.worldgen.lithostitched.impl.worldgen.surface.condition.SampleDensityCondition")
public abstract class SampleDensityConditionMixin {
    @WrapMethod(method = "apply(Lnet/minecraft/world/level/levelgen/SurfaceRules$Context;)Lnet/minecraft/world/level/levelgen/SurfaceRules$Condition;")
    private SurfaceRules.Condition vulgate$setUpWhenNeeded(SurfaceRules.Context context, Operation<SurfaceRules.Condition> original) {
        return new LazyCondition(() -> original.call(context));
    }
}
