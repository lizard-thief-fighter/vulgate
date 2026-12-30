package vulgate.mixin;

import com.farcr.nomansland.common.extension.ChunkGeneratorStructureStateExtension;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.datafixers.util.Pair;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ChunkGeneratorStructureState.class, priority = 1500)
public abstract class MeetingPointSearchMixin {
    @Unique
    private static final int vulgate$LAST_TRY = 50;
    @Unique
    private static final int[] vulgate$SAMPLES = {14, -4, 32, 5, 23};

    @Shadow
    @Final
    private RandomState randomState;

    @Unique
    private int vulgate$tries;
    @Unique
    private int vulgate$bestSpread = Integer.MAX_VALUE;
    @Unique
    private Pair<BlockPos, Holder<Biome>> vulgate$best;

    @WrapOperation(method = "findBiome", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/biome/BiomeSource;findBiomeHorizontal(IIIILjava/util/function/Predicate;Lnet/minecraft/util/RandomSource;Lnet/minecraft/world/level/biome/Climate$Sampler;)Lcom/mojang/datafixers/util/Pair;"))
    private Pair<BlockPos, Holder<Biome>> vulgate$findFlatSpot(BiomeSource source, int x, int y, int z, int radius, Predicate<Holder<Biome>> biomes,
            RandomSource random, Climate.Sampler sampler, Operation<Pair<BlockPos, Holder<Biome>>> original) {
        vulgate$tries++;
        Pair<BlockPos, Holder<Biome>> found = source.findBiomeHorizontal(x, y, z, radius, 8, biomes, RandomSource.create(0), true, sampler) == null ? null
                : original.call(source, x, y, z, radius, biomes, random, sampler);
        ChunkGenerator generator = ((ChunkGeneratorStructureStateExtension) this).nomansland$chunkGenerator();
        if (generator == null) return found;
        if (found != null) {
            int allowed = 2 + vulgate$tries / 10;
            for (int ring = 0; ring <= 4; ring++) {
                for (int i = -ring; i <= ring; i++) {
                    for (int j = -ring; j <= ring; j++) {
                        if (Math.max(Math.abs(i), Math.abs(j)) != ring) continue;
                        BlockPos pos = found.getFirst().offset(i * 32, 0, j * 32);
                        Holder<Biome> biome = source.getNoiseBiome(pos.getX() >> 2, y >> 2, pos.getZ() >> 2, sampler);
                        if (!biomes.test(biome)) continue;
                        int spread = vulgate$spread(generator, new ChunkPos(pos), vulgate$bestSpread);
                        if (spread >= vulgate$bestSpread) continue;
                        vulgate$bestSpread = spread;
                        vulgate$best = Pair.of(pos, biome);
                        if (spread <= allowed) return vulgate$best;
                    }
                }
            }
            if (vulgate$bestSpread <= allowed) return vulgate$best;
        }
        return vulgate$tries < vulgate$LAST_TRY ? null : vulgate$best;
    }

    @Unique
    private int vulgate$spread(ChunkGenerator generator, ChunkPos chunk, int limit) {
        LevelHeightAccessor heights = LevelHeightAccessor.create(generator.getMinY(), generator.getGenDepth());
        int low = Integer.MAX_VALUE;
        int high = Integer.MIN_VALUE;
        for (int dx : vulgate$SAMPLES) {
            for (int dz : vulgate$SAMPLES) {
                int x = chunk.getMiddleBlockX() + dx;
                int z = chunk.getMiddleBlockZ() + dz;
                int floor = generator.getFirstOccupiedHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, heights, randomState);
                if (floor < generator.getSeaLevel() - 1) return Integer.MAX_VALUE;
                low = Math.min(low, floor);
                high = Math.max(high, floor);
                if (high - low >= limit) return high - low;
            }
        }
        return high - low;
    }
}
