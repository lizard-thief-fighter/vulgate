package vulgate.caves;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import vulgate.Vulgate;

public final class RoofSpikeFeature extends Feature<RoofSpikeFeature.Config> {
    private static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, Vulgate.MOD_ID);
    private static final int OPEN = 24;
    private static final int UNEVEN = 4;

    static {
        FEATURES.register("roof_spike", () -> new RoofSpikeFeature(Config.CODEC));
    }

    private RoofSpikeFeature(Codec<Config> codec) {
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
        BlockPos base = roof(level, context.origin());
        if (base == null || !level.getBlockState(base.above()).is(config.replaceable)) return false;
        BlockPos tip = base.offset(random.nextInt(17) - 8, -10 - random.nextInt(10), random.nextInt(17) - 8);
        int length = length(base, tip);
        for (int i = 0; i <= length; i++) if (!level.isEmptyBlock(along(base, tip, (double) i / length))) return false;

        int radius = 1 + random.nextInt(2);
        patch(level, config, random, base, radius + 1.5);
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                if (x * x + z * z > radius * radius) continue;
                BlockPos start = base.offset(x, 0, z);
                for (int i = 1; i <= UNEVEN && level.isEmptyBlock(start.above(i)); i++) setBlock(level, start.above(i), config.base);
                line(level, config, random, start, tip);
            }
        }
        return true;
    }

    private static BlockPos roof(WorldGenLevel level, BlockPos origin) {
        int bottom = level.getMinBuildHeight();
        BlockPos.MutableBlockPos pos = origin.mutable().setY(bottom + level.dimensionType().logicalHeight() - 1);
        int open = 0;
        boolean covered = false;
        for (; pos.getY() > bottom; pos.move(0, -1, 0)) {
            if (!level.isEmptyBlock(pos)) {
                covered = true;
                open = 0;
            } else if (covered && ++open == OPEN) {
                return pos.above(OPEN - 1).immutable();
            }
        }
        return null;
    }

    private void patch(WorldGenLevel level, Config config, RandomSource random, BlockPos base, double size) {
        int reach = Mth.ceil(size);
        for (int x = -reach; x <= reach; x++) {
            for (int z = -reach; z <= reach; z++) {
                double distance = Math.sqrt(x * x + z * z) + random.nextDouble() * 0.9;
                if (distance > size) continue;
                BlockPos.MutableBlockPos pos = base.offset(x, -UNEVEN, z).mutable();
                int steps = 0;
                while (steps++ < 2 * UNEVEN && level.isEmptyBlock(pos)) pos.move(0, 1, 0);
                if (!level.isEmptyBlock(pos.below())) continue;
                int depth = distance < size - 1 ? 2 : 1;
                for (int i = 0; i < depth && level.getBlockState(pos).is(config.replaceable); i++) {
                    setBlock(level, pos, config.base);
                    pos.move(0, 1, 0);
                }
            }
        }
    }

    private void line(WorldGenLevel level, Config config, RandomSource random, BlockPos from, BlockPos to) {
        int length = length(from, to);
        for (int i = 0; i <= length; i++) {
            double way = (double) i / length;
            BlockPos pos = along(from, to, way);
            if (!level.isEmptyBlock(pos)) continue;
            double shade = way + random.nextDouble() * 0.3 - 0.15;
            setBlock(level, pos, shade < 0.34 ? config.base : shade < 0.67 ? config.middle : config.tip);
        }
    }

    private static int length(BlockPos from, BlockPos to) {
        return Mth.ceil(Math.sqrt(from.distSqr(to)));
    }

    private static BlockPos along(BlockPos from, BlockPos to, double way) {
        return BlockPos.containing(Mth.lerp(way, from.getX(), to.getX()) + 0.5, Mth.lerp(way, from.getY(), to.getY()) + 0.5,
                Mth.lerp(way, from.getZ(), to.getZ()) + 0.5);
    }

    public record Config(TagKey<Block> replaceable, BlockState base, BlockState middle, BlockState tip) implements FeatureConfiguration {
        static final Codec<Config> CODEC = RecordCodecBuilder.create(i -> i.group(
                TagKey.hashedCodec(Registries.BLOCK).fieldOf("replaceable").forGetter(Config::replaceable),
                BlockState.CODEC.fieldOf("base").forGetter(Config::base),
                BlockState.CODEC.fieldOf("middle").forGetter(Config::middle),
                BlockState.CODEC.fieldOf("tip").forGetter(Config::tip)
        ).apply(i, Config::new));
    }
}
