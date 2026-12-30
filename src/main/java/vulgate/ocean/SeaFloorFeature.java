package vulgate.ocean;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import vulgate.Vulgate;

public final class SeaFloorFeature extends Feature<NoneFeatureConfiguration> {
    private static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, Vulgate.MOD_ID);
    private static final int DEEPSLATE_BELOW = 16;

    static {
        FEATURES.register("firm_sea_floor", () -> new SeaFloorFeature(NoneFeatureConfiguration.CODEC));
    }

    private SeaFloorFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    public static void init(IEventBus bus) {
        FEATURES.register(bus);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        ChunkAccess chunk = level.getChunk(context.origin());
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        boolean placed = false;
        for (int x = chunk.getPos().getMinBlockX(); x <= chunk.getPos().getMaxBlockX(); x++) {
            for (int z = chunk.getPos().getMinBlockZ(); z <= chunk.getPos().getMaxBlockZ(); z++) {
                pos.set(x, level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) - 1, z);
                BlockState loose = null;
                BlockState here = chunk.getBlockState(pos);
                while (here.getBlock() instanceof FallingBlock && pos.getY() > level.getMinBuildHeight()) {
                    loose = here;
                    here = chunk.getBlockState(pos.move(0, -1, 0));
                }
                if (loose == null || !FallingBlock.isFree(here)) continue;
                pos.move(0, 1, 0);
                level.setBlock(pos, firm(loose, pos.getY()), Block.UPDATE_CLIENTS);
                placed = true;
            }
        }
        return placed;
    }

    private static BlockState firm(BlockState loose, int y) {
        if (loose.is(Blocks.SAND)) return Blocks.SANDSTONE.defaultBlockState();
        if (loose.is(Blocks.RED_SAND)) return Blocks.RED_SANDSTONE.defaultBlockState();
        return (y < DEEPSLATE_BELOW ? Blocks.DEEPSLATE : Blocks.STONE).defaultBlockState();
    }
}
