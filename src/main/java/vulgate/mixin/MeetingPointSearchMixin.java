package vulgate.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.datafixers.util.Pair;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ChunkGeneratorStructureState.class, priority = 1500)
public abstract class MeetingPointSearchMixin {
    @WrapOperation(method = "findBiome", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/biome/BiomeSource;findBiomeHorizontal(IIIILjava/util/function/Predicate;Lnet/minecraft/util/RandomSource;Lnet/minecraft/world/level/biome/Climate$Sampler;)Lcom/mojang/datafixers/util/Pair;"))
    private Pair<BlockPos, Holder<Biome>> vulgate$skipHopelessSearches(BiomeSource source, int x, int y, int z, int radius, Predicate<Holder<Biome>> biomes,
            RandomSource random, Climate.Sampler sampler, Operation<Pair<BlockPos, Holder<Biome>>> original) {
        if (source.findBiomeHorizontal(x, y, z, radius, 8, biomes, RandomSource.create(0), true, sampler) == null) return null;
        return original.call(source, x, y, z, radius, biomes, random, sampler);
    }
}
