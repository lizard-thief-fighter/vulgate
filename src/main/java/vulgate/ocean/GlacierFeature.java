package vulgate.ocean;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.world.level.levelgen.synth.NormalNoise;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import vulgate.Vulgate;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public final class GlacierFeature extends Feature<GlacierFeature.Config> {
    private static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, Vulgate.MOD_ID);
    private static final BlockState PACKED = Blocks.PACKED_ICE.defaultBlockState();
    private static final BlockState BLUE = Blocks.BLUE_ICE.defaultBlockState();
    private static final BlockState CLEAR = Blocks.ICE.defaultBlockState();
    private static final BlockState SNOW = Blocks.SNOW_BLOCK.defaultBlockState();

    private static final double BEHIND = 0.15;

    private final ThreadLocal<Shape> shapes = new ThreadLocal<>();

    static {
        FEATURES.register("glacier", () -> new GlacierFeature(Config.CODEC));
    }

    private GlacierFeature(Codec<Config> codec) {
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
        RandomState state = level.getLevel().getChunkSource().randomState();
        Shape shape = shape(state, config);
        Core core = config.core.orElse(null);
        int sea = context.chunkGenerator().getSeaLevel();
        int margin = core == null ? 2 : Math.max(2, core.shell);
        int size = 16 + 2 * margin;
        int minX = chunk.getPos().getMinBlockX();
        int minZ = chunk.getPos().getMinBlockZ();
        int[] top = new int[size * size];
        int[] keel = new int[size * size];
        boolean any = false;
        for (int i = 0; i < top.length; i++) {
            DensityFunction.SinglePointContext at = new DensityFunction.SinglePointContext(minX + i % size - margin, 0, minZ + i / size - margin);
            top[i] = (int) Math.round(shape.top.compute(at));
            if (top[i] < 1) continue;
            keel[i] = (int) Math.round(shape.keel.compute(at));
            any = true;
        }
        if (!any) return false;
        NormalNoise waves = state.getOrCreateNoise(config.waves);
        NormalNoise areas = core == null ? null : state.getOrCreateNoise(core.areas);
        NormalNoise windows = core == null ? null : state.getOrCreateNoise(core.windows);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        boolean placed = false;
        for (int i = 0; i < 256; i++) {
            int x = i & 15;
            int z = i >> 4;
            int column = (z + margin) * size + x + margin;
            int height = top[column];
            if (height < 1 || chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z) >= sea - 1) continue;
            int rise = 0;
            for (int dz = -2; dz <= 2; dz++) {
                for (int dx = -2; dx <= 2; dx++) {
                    rise = Math.max(rise, top[column + dz * size + dx] - height);
                }
            }
            int snow = rise > 3 ? 0 : 2;
            boolean chosen = core != null && areas.getValue(minX + x, 0, minZ + z) > core.areasAbove;
            int high = chosen ? inner(top, column, size, core.shell) : 0;
            int low = chosen ? inner(keel, column, size, core.shell) : 0;
            double blue = config.blueHeight + waves.getValue(minX + x, 0, minZ + z) * config.waveHeight;
            for (int y = height - 1; y >= -keel[column]; y--) {
                pos.set(minX + x, sea + y, minZ + z);
                if (level.isOutsideBuildHeight(pos)) continue;
                BlockState here = chunk.getBlockState(pos);
                if (!here.isAir() && !here.is(Blocks.WATER) && !here.is(Blocks.ICE)) break;
                boolean open = open(top, keel, column, size, y);
                double window = chosen ? windows.getValue(pos.getX(), pos.getY(), pos.getZ()) - core.windowsAbove : -1;
                BlockState block = (blue - y) / config.blend + 0.5 > context.random().nextDouble() ? BLUE : PACKED;
                if (y >= height - snow) block = SNOW;
                else if (chosen && (y < high && y >= -low || !open && window > -BEHIND)) block = core.block;
                else if (window > 0) block = CLEAR;
                chunk.setBlockState(pos, block, false);
                placed = true;
            }
        }
        return placed;
    }

    private static boolean open(int[] top, int[] keel, int column, int size, int y) {
        return outside(top, keel, column, y + 1) || outside(top, keel, column, y - 1)
                || outside(top, keel, column - 1, y) || outside(top, keel, column + 1, y)
                || outside(top, keel, column - size, y) || outside(top, keel, column + size, y);
    }

    private static boolean outside(int[] top, int[] keel, int column, int y) {
        return y >= top[column] || y < -keel[column];
    }

    private static int inner(int[] reach, int column, int size, int shell) {
        int least = Integer.MAX_VALUE;
        for (int dz = -shell; dz <= shell; dz++) {
            for (int dx = -shell; dx <= shell; dx++) {
                if (dx * dx + dz * dz <= shell * shell + 1) least = Math.min(least, reach[column + dz * size + dx]);
            }
        }
        return least - shell;
    }

    private Shape shape(RandomState state, Config config) {
        Shape current = shapes.get();
        if (current != null && current.state == state && current.config == config) return current;
        Map<DensityFunction, DensityFunction> shared = new HashMap<>();
        DensityFunction.Visitor seeded = new DensityFunction.Visitor() {
            @Override
            public DensityFunction apply(DensityFunction function) {
                return function instanceof DensityFunctions.MarkerOrMarked marker ? shared.computeIfAbsent(marker.wrapped(), Column::new) : function;
            }

            @Override
            public DensityFunction.NoiseHolder visitNoise(DensityFunction.NoiseHolder holder) {
                return new DensityFunction.NoiseHolder(holder.noiseData(), state.getOrCreateNoise(holder.noiseData().unwrapKey().orElseThrow()));
            }
        };
        current = new Shape(state, config, config.top.mapAll(seeded), config.keel.mapAll(seeded));
        shapes.set(current);
        return current;
    }

    private static final class Column implements DensityFunction.SimpleFunction {
        private final DensityFunction function;
        private int x = Integer.MIN_VALUE;
        private int z;
        private double value;

        private Column(DensityFunction function) {
            this.function = function;
        }

        @Override
        public double compute(DensityFunction.FunctionContext at) {
            if (at.blockX() != x || at.blockZ() != z) {
                value = function.compute(at);
                x = at.blockX();
                z = at.blockZ();
            }
            return value;
        }

        @Override
        public double minValue() {
            return function.minValue();
        }

        @Override
        public double maxValue() {
            return function.maxValue();
        }

        @Override
        public KeyDispatchDataCodec<? extends DensityFunction> codec() {
            return function.codec();
        }
    }

    private record Shape(RandomState state, Config config, DensityFunction top, DensityFunction keel) {
    }

    public record Core(BlockState block, int shell, ResourceKey<NormalNoise.NoiseParameters> areas, double areasAbove,
                       ResourceKey<NormalNoise.NoiseParameters> windows, double windowsAbove) {
        private static final Codec<Core> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockState.CODEC.fieldOf("block").forGetter(Core::block),
                Codec.intRange(1, 8).fieldOf("shell").forGetter(Core::shell),
                ResourceKey.codec(Registries.NOISE).fieldOf("areas").forGetter(Core::areas),
                Codec.DOUBLE.fieldOf("areas_above").forGetter(Core::areasAbove),
                ResourceKey.codec(Registries.NOISE).fieldOf("windows").forGetter(Core::windows),
                Codec.DOUBLE.fieldOf("windows_above").forGetter(Core::windowsAbove)
        ).apply(instance, Core::new));
    }

    public record Config(DensityFunction top, DensityFunction keel, ResourceKey<NormalNoise.NoiseParameters> waves, double waveHeight, double blueHeight, double blend, Optional<Core> core) implements FeatureConfiguration {
        private static final Codec<Config> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("top").forGetter(Config::top),
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("keel").forGetter(Config::keel),
                ResourceKey.codec(Registries.NOISE).fieldOf("waves").forGetter(Config::waves),
                Codec.DOUBLE.fieldOf("wave_height").forGetter(Config::waveHeight),
                Codec.DOUBLE.fieldOf("blue_height").forGetter(Config::blueHeight),
                Codec.doubleRange(1, 64).fieldOf("blend").forGetter(Config::blend),
                Core.CODEC.optionalFieldOf("core").forGetter(Config::core)
        ).apply(instance, Config::new));
    }
}
