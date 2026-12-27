package vulgate.mixin;

import vulgate.Vulgate;
import com.farcr.nomansland.common.block.pots.PotBlock;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(PotBlock.class)
public abstract class GarrisonPotBlockMixin {
    @ModifyArg(method = {"entityInside", "stepOn"}, at = @At(value = "INVOKE",
            target = "Lcom/farcr/nomansland/common/blockentity/PotBlockEntity;wakeUp(Lnet/minecraft/world/entity/LivingEntity;)V"))
    private LivingEntity vulgate$mobDisturber(LivingEntity original, @Local(argsOnly = true) Entity entity) {
        return Vulgate.structures() && entity instanceof Mob mob ? mob : original;
    }
}
