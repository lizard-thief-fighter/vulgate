package vulgate.caves;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryCodecs;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.world.level.levelgen.synth.NormalNoise;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import vulgate.Vulgate;

import java.util.Arrays;
import java.util.Optional;

public final class CavePatchesFeature extends Feature<CavePatchesFeature.Config> {
    private static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, Vulgate.MOD_ID);

    static {
        FEATURES.register("cave_patches", () -> new CavePatchesFeature(Config.CODEC));
    }

    private CavePatchesFeature(Codec<Config> codec) {
        super(codec);
    }

    public static void init(IEventBus bus) {
        FEATURES.register(bus);
    }

    @Override
    public boolean place(FeaturePlaceContext<Config> context) {
        WorldGenLevel level = context.level();
        Config config = context.config();
        RandomSource random = context.random();
        ChunkAccess chunk = level.getChunk(context.origin());
        RandomState state = level.getLevel().getChunkSource().randomState();
        Icicles icicles = config.icicles.orElse(null);
        int[] roof = new int[256];
        int top = level.getMinBuildHeight();
        for (int i = 0; i < 256; i++) {
            roof[i] = chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, i & 15, i >> 4) - config.cover;
            top = Math.max(top, roof[i]);
        }
        if (!config.reaches(chunk, roof)) return false;
        Grid patches = new Grid(state.getOrCreateNoise(config.patches), chunk, config.stretch);
        Grid icicleNoise = icicles == null ? null : new Grid(state.getOrCreateNoise(icicles.noise), chunk, 1);
        byte[] columns = new byte[24 * 24];
        int minX = chunk.getPos().getMinBlockX();
        int minZ = chunk.getPos().getMinBlockZ();
        BlockPos.MutableBlockPos open = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos wall = new BlockPos.MutableBlockPos();
        boolean placed = false;
        for (int index = 0; index < chunk.getSectionsCount(); index++) {
            int bottom = chunk.getSectionYFromSectionIndex(index) << 4;
            if (bottom > top) break;
            if (bottom + 16 < config.minY) continue;
            LevelChunkSection section = chunk.getSection(index);
            if (!section.maybeHas(CavePatchesFeature::isOpen)) continue;
            for (int y = Math.max(bottom, config.minY - 1); y < bottom + 16; y++) {
                for (int i = 0; i < 256; i++) {
                    if (y > roof[i]) continue;
                    BlockState here = section.getBlockState(i & 15, y & 15, i >> 4);
                    if (!isOpen(here)) continue;
                    open.set(minX + (i & 15), y, minZ + (i >> 4));
                    for (Direction side : Direction.values()) {
                        if (side == Direction.DOWN && !config.floors) continue;
                        int depth = config.depth > 2 && random.nextBoolean() ? config.depth - 1 : config.depth;
                        wall.set(open);
                        for (int d = 0; d < depth; d++) {
                            wall.move(side);
                            if (cover(level, chunk, config, patches, columns, wall)) placed = true;
                            else if (level.isOutsideBuildHeight(wall) || !config.paints(read(level, chunk, wall))) break;
                        }
                    }
                    if (icicles != null && here.isAir()) placed |= hang(level, chunk, config, icicles, icicleNoise, random, columns, open, wall);
                }
            }
        }
        return placed;
    }

    private static boolean isOpen(BlockState state) {
        return state.isAir() || state.is(Blocks.WATER);
    }

    private static boolean cover(WorldGenLevel level, ChunkAccess chunk, Config config, Grid noise, byte[] columns, BlockPos pos) {
        if (pos.getY() < config.minY || level.isOutsideBuildHeight(pos) || !read(level, chunk, pos).is(config.replaceable)) return false;
        double value = noise.at(pos);
        if (value < config.rimAbove || !config.inBiome(level, chunk, columns, pos)) return false;
        if (!config.floors && isOpen(read(level, chunk, pos.above()))) return false;
        Skin skin = value < config.coreAbove ? config.rim : config.center.isPresent() && value >= config.centerAbove ? config.center.get() : config.core;
        level.setBlock(pos, skin.at(level, pos), Block.UPDATE_CLIENTS);
        return true;
    }

    private static boolean hang(WorldGenLevel level, ChunkAccess chunk, Config config, Icicles icicles, Grid noise, RandomSource random, byte[] columns, BlockPos pos, BlockPos.MutableBlockPos above) {
        above.setWithOffset(pos, Direction.UP);
        if (pos.getY() < config.minY || level.isOutsideBuildHeight(above) || read(level, chunk, above).isAir()) return false;
        double chance = (noise.at(pos) - icicles.above) * icicles.density;
        if (chance <= 0 || random.nextDouble() >= Math.min(chance, icicles.limit)) return false;
        if (!icicles.block.canSurvive(level, pos) || !config.inBiome(level, chunk, columns, pos)) return false;
        level.setBlock(pos, icicles.block, Block.UPDATE_CLIENTS);
        return true;
    }

    private static BlockState read(WorldGenLevel level, ChunkAccess chunk, BlockPos pos) {
        boolean inside = pos.getX() >> 4 == chunk.getPos().x && pos.getZ() >> 4 == chunk.getPos().z;
        return inside ? chunk.getBlockState(pos) : level.getBlockState(pos);
    }

    private static final class Grid {
        private final NormalNoise noise;
        private final double stretch;
        private final int x;
        private final int y;
        private final int z;
        private final double[] values;

        private Grid(NormalNoise noise, ChunkAccess chunk, double stretch) {
            this.noise = noise;
            this.stretch = stretch;
            x = chunk.getPos().getMinBlockX() - 4;
            y = chunk.getMinBuildHeight() - 4;
            z = chunk.getPos().getMinBlockZ() - 4;
            values = new double[7 * 7 * (chunk.getHeight() / 4 + 3)];
            Arrays.fill(values, Double.NaN);
        }

        private double corner(int i, int j, int k) {
            int index = (j * 7 + k) * 7 + i;
            double value = values[index];
            if (value != value) values[index] = value = noise.getValue((x + i * 4) / stretch, y + j * 4, (z + k * 4) / stretch);
            return value;
        }

        private double at(BlockPos pos) {
            int dx = pos.getX() - x;
            int dy = pos.getY() - y;
            int dz = pos.getZ() - z;
            int i = dx >> 2;
            int j = dy >> 2;
            int k = dz >> 2;
            return Mth.lerp3((dx & 3) / 4.0, (dy & 3) / 4.0, (dz & 3) / 4.0,
                    corner(i, j, k), corner(i + 1, j, k), corner(i, j + 1, k), corner(i + 1, j + 1, k),
                    corner(i, j, k + 1), corner(i + 1, j, k + 1), corner(i, j + 1, k + 1), corner(i + 1, j + 1, k + 1));
        }
    }

    public record Skin(BlockState block, Optional<BlockState> covered, Optional<BlockState> hanging) {
        private static final Codec<Skin> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockState.CODEC.fieldOf("block").forGetter(Skin::block),
                BlockState.CODEC.optionalFieldOf("covered").forGetter(Skin::covered),
                BlockState.CODEC.optionalFieldOf("hanging").forGetter(Skin::hanging)
        ).apply(instance, Skin::new));

        private BlockState at(WorldGenLevel level, BlockPos pos) {
            if (hanging.isPresent() && FallingBlock.isFree(level.getBlockState(pos.below()))) return hanging.get();
            if (covered.isPresent() && !level.getBlockState(pos.above()).isAir()) return covered.get();
            return block;
        }
    }

    public record Icicles(ResourceKey<NormalNoise.NoiseParameters> noise, BlockState block, double above, double density, double limit) {
        private static final Codec<Icicles> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ResourceKey.codec(Registries.NOISE).fieldOf("noise").forGetter(Icicles::noise),
                BlockState.CODEC.fieldOf("block").forGetter(Icicles::block),
                Codec.DOUBLE.fieldOf("above").forGetter(Icicles::above),
                Codec.DOUBLE.fieldOf("density").forGetter(Icicles::density),
                Codec.DOUBLE.fieldOf("limit").forGetter(Icicles::limit)
        ).apply(instance, Icicles::new));
    }

    public record Config(HolderSet<Biome> biomes, boolean belowBiome, HolderSet<Block> replaceable,
                         ResourceKey<NormalNoise.NoiseParameters> patches, Optional<Skin> center, double centerAbove,
                         Skin core, double coreAbove, Skin rim, double rimAbove,
                         Optional<Icicles> icicles, int cover, int minY,
                         int depth, boolean floors, double stretch) implements FeatureConfiguration {
        private static final Codec<Config> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                RegistryCodecs.homogeneousList(Registries.BIOME).fieldOf("biomes").forGetter(Config::biomes),
                Codec.BOOL.optionalFieldOf("below_biome", false).forGetter(Config::belowBiome),
                RegistryCodecs.homogeneousList(Registries.BLOCK).fieldOf("replaceable").forGetter(Config::replaceable),
                ResourceKey.codec(Registries.NOISE).fieldOf("patches").forGetter(Config::patches),
                Skin.CODEC.optionalFieldOf("center").forGetter(Config::center),
                Codec.DOUBLE.optionalFieldOf("center_above", 0.0).forGetter(Config::centerAbove),
                Skin.CODEC.fieldOf("core").forGetter(Config::core),
                Codec.DOUBLE.fieldOf("core_above").forGetter(Config::coreAbove),
                Skin.CODEC.fieldOf("rim").forGetter(Config::rim),
                Codec.DOUBLE.fieldOf("rim_above").forGetter(Config::rimAbove),
                Icicles.CODEC.optionalFieldOf("icicles").forGetter(Config::icicles),
                Codec.INT.fieldOf("cover").forGetter(Config::cover),
                Codec.INT.fieldOf("min_y").forGetter(Config::minY),
                Codec.intRange(1, 4).optionalFieldOf("depth", 1).forGetter(Config::depth),
                Codec.BOOL.optionalFieldOf("floors", true).forGetter(Config::floors),
                Codec.DOUBLE.optionalFieldOf("stretch", 1.0).forGetter(Config::stretch)
        ).apply(instance, Config::new));

        private boolean paints(BlockState state) {
            return state.is(core.block.getBlock()) || state.is(rim.block.getBlock()) || center.isPresent() && state.is(center.get().block.getBlock());
        }

        private boolean reaches(ChunkAccess chunk, int[] roof) {
            if (!belowBiome) {
                for (LevelChunkSection section : chunk.getSections()) {
                    if (section.getBiomes().maybeHas(biomes::contains)) return true;
                }
                return false;
            }
            for (int i = 0; i < 256; i++) {
                if ((i & 3) != 0 || (i >> 4 & 3) != 0) continue;
                int x = chunk.getPos().getMinBlockX() + (i & 15);
                int z = chunk.getPos().getMinBlockZ() + (i >> 4);
                if (biomes.contains(chunk.getNoiseBiome(x >> 2, roof[i] + cover >> 2, z >> 2))) return true;
            }
            return false;
        }

        private boolean inBiome(WorldGenLevel level, ChunkAccess chunk, byte[] columns, BlockPos pos) {
            if (!belowBiome) return biomes.contains(level.getBiome(pos));
            int column = (pos.getZ() - chunk.getPos().getMinBlockZ() + 4) * 24 + pos.getX() - chunk.getPos().getMinBlockX() + 4;
            if (columns[column] == 0) {
                int surface = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, pos.getX(), pos.getZ());
                columns[column] = (byte) (biomes.contains(level.getBiome(pos.atY(surface))) ? 1 : 2);
            }
            return columns[column] == 1 && !level.getBiome(pos).is(Biomes.DEEP_DARK);
        }
    }
}
