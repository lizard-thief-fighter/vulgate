package vulgate.caves;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import vulgate.Vulgate;

public final class RingedPoolFeature extends Feature<RingedPoolFeature.Config> {
    private static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, Vulgate.MOD_ID);
    private static final int REACH = 11;
    private static final int WIDTH = 2 * REACH + 1;
    private static final int STEP = 2;
    private static final int DROP = 3;

    static {
        FEATURES.register("ringed_pool", () -> new RingedPoolFeature(Config.CODEC));
    }

    private RingedPoolFeature(Codec<Config> codec) {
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
        BlockPos center = context.origin();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        double length = config.radius.sample(random);
        double wide = Math.max(3, length * (0.65 + random.nextDouble() * 0.35));
        double turn = random.nextDouble() * Math.PI;
        double wave = random.nextDouble() * Mth.TWO_PI;
        double[] reach = new double[WIDTH * WIDTH];
        boolean[] water = new boolean[WIDTH * WIDTH];
        int wanted = 0;
        int fitting = 0;
        for (int i = 0; i < reach.length; i++) {
            int x = i % WIDTH - REACH;
            int z = i / WIDTH - REACH;
            double angle = Math.atan2(z, x) - turn;
            double u = Math.cos(angle) / length;
            double v = Math.sin(angle) / wide;
            reach[i] = Math.sqrt((x * x + z * z) * (u * u + v * v)) * (1 + 0.12 * Math.sin(3 * angle + wave) + 0.06 * Math.sin(5 * angle - wave));
            if (reach[i] >= 1 || Math.abs(x) > REACH - 2 || Math.abs(z) > REACH - 2) continue;
            wanted++;
            water[i] = fits(level, pos, center.getX() + x, center.getY(), center.getZ() + z);
            if (water[i]) fitting++;
        }
        if (fitting < 16 || fitting < wanted * config.fit) return false;
        for (int x = -REACH; x <= REACH; x++) {
            for (int z = -REACH; z <= REACH; z++) {
                if (reach[(z + REACH) * WIDTH + x + REACH] > 1.6) continue;
                for (int y = -DROP; y <= DROP + 1; y++) {
                    if (!level.getFluidState(pos.setWithOffset(center, x, y, z)).isEmpty()) return false;
                }
            }
        }
        for (int i = 0; i < water.length; i++) {
            if (water[i] && !joined(water, i)) water[i] = false;
        }
        for (int i = 0; i < reach.length; i++) {
            int x = i % WIDTH - REACH;
            int z = i / WIDTH - REACH;
            if (Math.abs(x) == REACH || Math.abs(z) == REACH || water[i] || !beside(water, i)) continue;
            pos.setWithOffset(center, x, 0, z);
            for (int y = 0; y >= -DROP - 1; y--) {
                pos.setY(center.getY() + y);
                if (y >= -1 || !solid(level, pos)) put(level, pos, config.rim.getState(random, pos));
            }
            for (int y = STEP; y > 0; y--) {
                pos.setY(center.getY() + y);
                if (solid(level, pos)) {
                    if (y == 1) put(level, pos, config.rim.getState(random, pos));
                } else if (!level.getBlockState(pos).isAir() && level.getBlockState(pos.below()).is(config.rim.getState(random, pos).getBlock())) {
                    put(level, pos, Blocks.AIR.defaultBlockState());
                }
            }
        }
        for (int i = 0; i < reach.length; i++) {
            if (!water[i]) continue;
            int x = i % WIDTH - REACH;
            int z = i / WIDTH - REACH;
            int depth = reach[i] < 0.45 ? 3 : reach[i] < 0.75 ? 2 : 1;
            for (int y = STEP + 1; y > 0; y--) put(level, pos.setWithOffset(center, x, y, z), Blocks.AIR.defaultBlockState());
            for (int y = 0; y >= -DROP - 1; y--) {
                pos.setWithOffset(center, x, y, z);
                if (y > -depth) put(level, pos, Blocks.WATER.defaultBlockState());
                else if (y == -depth || !solid(level, pos)) put(level, pos, config.floor.getState(random, pos));
            }
        }
        for (int i = 0; i < reach.length; i++) {
            if (!water[i] || reach[i] < 0.75 || random.nextFloat() >= config.plantChance) continue;
            BlockPos plant = center.offset(i % WIDTH - REACH, 0, i / WIDTH - REACH);
            if (!config.plant.value().place(level, context.chunkGenerator(), random, plant)) continue;
            BlockState placed = level.getBlockState(plant);
            if (placed.hasProperty(BlockStateProperties.WATERLOGGED)) level.setBlock(plant, placed.setValue(BlockStateProperties.WATERLOGGED, true), Block.UPDATE_CLIENTS);
        }
        return true;
    }

    private static boolean fits(WorldGenLevel level, BlockPos.MutableBlockPos pos, int x, int y, int z) {
        for (int up = 1; up <= STEP + 2; up++) {
            pos.set(x, y + up, z);
            if (level.getBlockState(pos).is(BlockTags.FEATURES_CANNOT_REPLACE)) return false;
            if (up > STEP && solid(level, pos)) return false;
        }
        boolean ground = false;
        for (int down = 0; down <= DROP + 1; down++) {
            pos.set(x, y - down, z);
            if (level.getBlockState(pos).is(BlockTags.FEATURES_CANNOT_REPLACE)) return false;
            ground |= solid(level, pos);
        }
        return ground;
    }

    private static boolean joined(boolean[] water, int i) {
        int near = 0;
        for (int side : new int[]{-1, 1, -WIDTH, WIDTH}) if (water[i + side]) near++;
        return near >= 2;
    }

    private static boolean beside(boolean[] water, int i) {
        for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++) if (water[i + dz * WIDTH + dx]) return true;
        return false;
    }

    private static boolean solid(WorldGenLevel level, BlockPos pos) {
        return level.getBlockState(pos).isCollisionShapeFullBlock(level, pos);
    }

    private static void put(WorldGenLevel level, BlockPos pos, BlockState state) {
        BlockState before = level.getBlockState(pos);
        if (before != state && !before.is(BlockTags.FEATURES_CANNOT_REPLACE)) level.setBlock(pos, state, Block.UPDATE_CLIENTS);
    }

    public record Config(IntProvider radius, double fit, BlockStateProvider rim, BlockStateProvider floor,
                         Holder<PlacedFeature> plant, float plantChance) implements FeatureConfiguration {
        private static final Codec<Config> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                IntProvider.codec(3, 8).fieldOf("radius").forGetter(Config::radius),
                Codec.DOUBLE.fieldOf("fit").forGetter(Config::fit),
                BlockStateProvider.CODEC.fieldOf("rim").forGetter(Config::rim),
                BlockStateProvider.CODEC.fieldOf("floor").forGetter(Config::floor),
                PlacedFeature.CODEC.fieldOf("plant").forGetter(Config::plant),
                Codec.floatRange(0, 1).fieldOf("plant_chance").forGetter(Config::plantChance)
        ).apply(instance, Config::new));
    }
}
