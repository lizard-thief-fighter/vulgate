package vulgate.river;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryCodecs;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.world.level.levelgen.synth.NormalNoise;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import vulgate.Vulgate;

public final class WaterlineFeature extends Feature<WaterlineFeature.Config> {
    private static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, Vulgate.MOD_ID);
    private static final int SHALLOW = 2;
    private static final int BANK = 3;
    private static final int VIEW = 16;
    private static final int SIZE = 16 + VIEW * 2;
    private static final double OPEN_WATER = 0.42;

    static {
        FEATURES.register("waterline", () -> new WaterlineFeature(Config.CODEC));
    }

    private WaterlineFeature(Codec<Config> codec) {
        super(codec);
    }

    public static void init(IEventBus bus) {
        FEATURES.register(bus);
    }

    @Override
    public boolean place(FeaturePlaceContext<Config> context) {
        WorldGenLevel level = context.level();
        Config config = context.config();
        ChunkAccess chunk = level.getChunk(context.origin());
        int sea = context.chunkGenerator().getSeaLevel();
        if (!hasBank(chunk, sea)) return false;
        int minX = chunk.getPos().getMinBlockX() - VIEW;
        int minZ = chunk.getPos().getMinBlockZ() - VIEW;
        int[] floor = new int[SIZE * SIZE];
        for (int i = 0; i < floor.length; i++) floor[i] = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, minX + i % SIZE, minZ + i / SIZE);
        RandomState state = level.getLevel().getChunkSource().randomState();
        NormalNoise patches = state.getOrCreateNoise(config.patches);
        NormalNoise gaps = state.getOrCreateNoise(config.gaps);
        int reach = Mth.ceil(config.maxWidth) + 1;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        boolean placed = false;
        for (int x = VIEW; x < VIEW + 16; x++) {
            for (int z = VIEW; z < VIEW + 16; z++) {
                int height = floor[z * SIZE + x];
                if (height < sea - SHALLOW || height > sea + BANK) continue;
                double distance = distance(floor, x, z, reach, sea);
                if (distance > reach) continue;
                pos.set(minX + x, height - 1, minZ + z);
                if (gaps.getValue(pos.getX(), 0, pos.getZ()) < config.gapsBelow || !config.biomes.contains(level.getBiome(pos))) continue;
                double width = Mth.clampedLerp(config.minWidth, config.maxWidth, water(floor, x, z, sea) / OPEN_WATER);
                double patch = patches.getValue(pos.getX(), 0, pos.getZ());
                if (distance > width + patch) continue;
                BlockState block = patch > (distance / width - 0.3) * 0.6 ? config.patch : config.soil;
                for (int depth = 0; depth < 2 && chunk.getBlockState(pos).is(config.replaceable); depth++) {
                    if (depth > 0 && FallingBlock.isFree(chunk.getBlockState(pos.below()))) break;
                    level.setBlock(pos, depth == 0 ? block : config.soil, Block.UPDATE_CLIENTS);
                    placed = true;
                    pos.move(0, -1, 0);
                }
            }
        }
        return placed;
    }

    private static boolean hasBank(ChunkAccess chunk, int sea) {
        for (int i = 0; i < 256; i++) {
            int height = chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, i & 15, i >> 4) + 1;
            if (height >= sea - SHALLOW && height <= sea + BANK) return true;
        }
        return false;
    }

    private static double distance(int[] floor, int x, int z, int reach, int sea) {
        if (floor[z * SIZE + x] < sea) return 1;
        int best = Integer.MAX_VALUE;
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                int squared = dx * dx + dz * dz;
                if (squared < best && floor[(z + dz) * SIZE + x + dx] < sea) best = squared;
            }
        }
        return Math.sqrt(best);
    }

    private static double water(int[] floor, int x, int z, int sea) {
        int water = 0;
        int all = 0;
        for (int dx = -VIEW; dx < VIEW; dx += 2) {
            for (int dz = -VIEW; dz < VIEW; dz += 2) {
                if (dx * dx + dz * dz > VIEW * VIEW) continue;
                all++;
                if (floor[(z + dz) * SIZE + x + dx] < sea) water++;
            }
        }
        return (double) water / all;
    }

    public record Config(HolderSet<Biome> biomes, HolderSet<Block> replaceable, BlockState soil, BlockState patch,
                         ResourceKey<NormalNoise.NoiseParameters> patches, ResourceKey<NormalNoise.NoiseParameters> gaps,
                         double gapsBelow, double minWidth, double maxWidth) implements FeatureConfiguration {
        private static final Codec<Config> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                RegistryCodecs.homogeneousList(Registries.BIOME).fieldOf("biomes").forGetter(Config::biomes),
                RegistryCodecs.homogeneousList(Registries.BLOCK).fieldOf("replaceable").forGetter(Config::replaceable),
                BlockState.CODEC.fieldOf("soil").forGetter(Config::soil),
                BlockState.CODEC.fieldOf("patch").forGetter(Config::patch),
                ResourceKey.codec(Registries.NOISE).fieldOf("patches").forGetter(Config::patches),
                ResourceKey.codec(Registries.NOISE).fieldOf("gaps").forGetter(Config::gaps),
                Codec.DOUBLE.fieldOf("gaps_below").forGetter(Config::gapsBelow),
                Codec.DOUBLE.fieldOf("min_width").forGetter(Config::minWidth),
                Codec.doubleRange(1, 8).fieldOf("max_width").forGetter(Config::maxWidth)
        ).apply(instance, Config::new));
    }
}
