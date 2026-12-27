package vulgate.soak.mixin;

import net.minecraft.world.level.levelgen.WorldOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(WorldOptions.class)
public abstract class StructuresOnMixin {
    @Inject(method = "generateStructures", at = @At("HEAD"), cancellable = true)
    private void vulgate$structuresOn(CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(true);
    }
}
