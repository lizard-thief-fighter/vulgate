package vulgate.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.DensityFunction;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import vulgate.spawn.ContinentSpawn;

@Mixin(Climate.Sampler.class)
public abstract class ClimateSamplerMixin {
    @Shadow
    @Final
    private DensityFunction continentalness;

    @Shadow
    @Final
    private DensityFunction weirdness;

    @ModifyReturnValue(method = "findSpawnPosition", at = @At("RETURN"))
    private BlockPos vulgate$spawnOnContinent(BlockPos original) {
        return ContinentSpawn.find(original, continentalness, weirdness);
    }
}
