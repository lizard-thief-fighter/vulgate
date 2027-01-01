package vulgate.test;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("vulgate")
@PrefixGameTestTemplate(false)
public final class PoolTest {
    @GameTest(template = "empty")
    public static void poolsAreLevelAndClosed(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) level.getChunk(3300 + x, 3300 + z);
        BlockPos center = new BlockPos(3300 * 16 + 8, 100, 3300 * 16 + 8);
        var feature = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE).get(ResourceLocation.parse("vulgate:lush_pool"));
        helper.assertTrue(feature != null, "missing lush_pool");
        String rim = ModList.get().isLoaded("create") ? "create:limestone" : "minecraft:calcite";
        RandomSource random = RandomSource.create(77);
        random.nextLong();
        int pools = 0;
        int water = 0;
        int edges = 0;
        int ringed = 0;
        for (int i = 0; i < 80; i++) {
            double a = random.nextDouble() * 6;
            double b = random.nextDouble() * 6;
            double height = random.nextDouble() * 3;
            for (BlockPos pos : BlockPos.betweenClosed(center.offset(-13, -10, -13), center.offset(13, 8, 13))) {
                double floor = height * (Math.sin(pos.getX() * 0.35 + a) + Math.cos(pos.getZ() * 0.3 + b)) / 2;
                boolean ground = pos.getY() - center.getY() <= floor;
                level.setBlock(pos, (ground ? Blocks.STONE : Blocks.AIR).defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
            if (feature.place(level, level.getChunkSource().getGenerator(), random, center)) pools++;
            for (BlockPos pos : BlockPos.betweenClosed(center.offset(-12, -9, -12), center.offset(12, 7, 12))) {
                if (!level.getFluidState(pos).is(FluidTags.WATER)) continue;
                water++;
                helper.assertTrue(pos.getY() <= center.getY(), "water above the pool");
                helper.assertTrue(pos.getY() == center.getY() || level.getFluidState(pos.above()).is(FluidTags.WATER), "a terrace in the pool");
                for (Direction side : Direction.values()) {
                    if (side == Direction.UP) continue;
                    BlockState next = level.getBlockState(pos.relative(side));
                    if (next.getFluidState().is(FluidTags.WATER)) continue;
                    helper.assertTrue(next.isCollisionShapeFullBlock(level, pos.relative(side)), "the pool leaks into " + next);
                    if (pos.getY() < center.getY() || side == Direction.DOWN) continue;
                    edges++;
                    if (next.getBlockHolder().getRegisteredName().equals(rim)) ringed++;
                }
            }
            for (BlockPos pos : BlockPos.betweenClosed(center.offset(-13, -10, -13), center.offset(13, 8, 13))) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }
        System.out.println(pools + " of 80 pools, " + water + " water, rim on " + ringed + " of " + edges);
        helper.assertTrue(pools >= 40, "only " + pools + " pools");
        helper.assertTrue(ringed == edges, "rim on " + ringed + " of " + edges);
        helper.succeed();
    }
}
