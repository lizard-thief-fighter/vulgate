package vulgate.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Arrays;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.SurfaceRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import vulgate.Vulgate;

@Pseudo
@Mixin(targets = "com.farcr.nomansland.common.world.generation.NMLSurfaceRules", remap = false)
public abstract class NMLSurfaceRulesMixin {
    @WrapOperation(method = "register", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/SurfaceRules;isBiome([Lnet/minecraft/resources/ResourceKey;)Lnet/minecraft/world/level/levelgen/SurfaceRules$ConditionSource;"))
    private static SurfaceRules.ConditionSource vulgate$noStonyShore(ResourceKey<Biome>[] biomes, Operation<SurfaceRules.ConditionSource> original) {
        if (Arrays.stream(biomes).noneMatch(Biomes.STONY_SHORE::equals)) return original.call((Object) biomes);
        ResourceKey<Biome>[] rest = Arrays.stream(biomes).filter(b -> !b.equals(Biomes.STONY_SHORE)).toArray(ResourceKey[]::new);
        if (rest.length == 0) rest = new ResourceKey[]{ResourceKey.create(Registries.BIOME, Vulgate.id("none"))};
        return original.call((Object) rest);
    }
}
