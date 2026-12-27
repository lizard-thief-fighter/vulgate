package vulgate.warpedforest;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChorusFlowerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

public class RoofedChorusFeature extends Feature<NoneFeatureConfiguration> {
    public RoofedChorusFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        BlockPos pos = context.origin();
        BlockState soil = level.getBlockState(pos.below());
        if (!soil.is(Blocks.END_STONE) && !soil.is(Blocks.WARPED_NYLIUM)) return false;
        for (int y = 0; y < 3; y++) {
            if (!level.isEmptyBlock(pos.above(y))) return false;
        }
        ChorusFlowerBlock.generatePlant(level, pos, context.random(), 8);
        return true;
    }
}
