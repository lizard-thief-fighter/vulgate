package vulgate.mixin;

import com.farcr.nomansland.common.blockentity.PotBlockEntity;
import com.farcr.nomansland.common.entity.living_pot.LivingPot;
import com.llamalad7.mixinextras.sugar.Local;
import vulgate.garrison.GarrisonPotAnger;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PotBlockEntity.class)
public abstract class GarrisonPotBlockEntityMixin {
    @Inject(method = "wakeUp", at = @At(value = "INVOKE",
            target = "Lcom/farcr/nomansland/common/entity/living_pot/LivingPot;startWakeUp()V"))
    private void vulgate$angerInTrialChamber(LivingEntity disturber, CallbackInfo ci, @Local LivingPot pot) {
        GarrisonPotAnger.onWoken(pot, disturber);
    }
}
