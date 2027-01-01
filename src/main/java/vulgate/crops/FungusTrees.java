package vulgate.crops;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.features.TreeFeatures;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockGrowFeatureEvent;

public final class FungusTrees {
    private static final ResourceLocation WARPED = ResourceLocation.parse("abyssaline:cf_foliage/trees/warped_fungus");
    private static final ResourceLocation CRIMSON = TreeFeatures.CRIMSON_FUNGUS.location();
    private static final float HUGE = 0.1F;
    private static final int TRIES = 4;

    private FungusTrees() {
    }

    public static void init() {
        NeoForge.EVENT_BUS.addListener(FungusTrees::onGrow);
    }

    private static void onGrow(BlockGrowFeatureEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        BlockPos pos = event.getPos();
        RandomSource random = event.getRandom();
        BlockState fungus = level.getBlockState(pos);
        if (fungus.is(Blocks.WARPED_FUNGUS)) {
            if (random.nextFloat() < HUGE && grow(level, random, pos, fungus, WARPED.withSuffix("_huge")) || grow(level, random, pos, fungus, WARPED)) {
                event.setCanceled(true);
            }
        } else if (fungus.is(Blocks.CRIMSON_FUNGUS) && random.nextFloat() < HUGE && grow(level, thick(random), pos, fungus, CRIMSON)) {
            event.setCanceled(true);
        }
    }

    private static boolean grow(ServerLevel level, RandomSource random, BlockPos pos, BlockState fungus, ResourceLocation tree) {
        var feature = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE).get(tree);
        if (feature == null) return false;
        BlockState ground = level.getBlockState(pos.below());
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_INVISIBLE);
        boolean grown = false;
        for (int i = 0; i < TRIES && !grown; i++) grown = feature.place(level, level.getChunkSource().getGenerator(), random, pos);
        if (!grown) {
            level.setBlock(pos, fungus, Block.UPDATE_INVISIBLE);
            return false;
        }
        if (!level.getBlockState(pos.below()).equals(ground)) level.setBlockAndUpdate(pos.below(), ground);
        if (level.isEmptyBlock(pos)) level.sendBlockUpdated(pos, fungus, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        return true;
    }

    private static RandomSource thick(RandomSource random) {
        while (true) {
            long seed = random.nextLong();
            RandomSource roll = RandomSource.create(seed);
            roll.nextInt(10);
            roll.nextInt(12);
            if (roll.nextFloat() < 0.06F) return RandomSource.create(seed);
        }
    }
}
