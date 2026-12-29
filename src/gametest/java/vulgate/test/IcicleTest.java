package vulgate.test;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("vulgate")
@PrefixGameTestTemplate(false)
public final class IcicleTest {
    @GameTest(template = "empty")
    public static void iciclesHoldOnToSolidBlocks(GameTestHelper helper) {
        for (Block block : new Block[]{Blocks.STONE, Blocks.CALCITE, Blocks.OAK_PLANKS, Blocks.PACKED_ICE, Blocks.OAK_FENCE}) {
            helper.assertTrue(holds(helper, block, Direction.DOWN), "no icicle under " + block);
        }
        helper.assertTrue(holds(helper, Blocks.STONE, Direction.UP), "no icicle on top of stone");
        for (Block block : new Block[]{Blocks.AIR, Blocks.WATER, Blocks.OAK_LEAVES, Blocks.SHORT_GRASS}) {
            helper.assertTrue(!holds(helper, block, Direction.DOWN), "icicle under " + block);
        }
        helper.succeed();
    }

    private static boolean holds(GameTestHelper helper, Block block, Direction tip) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
        BlockPos support = pos.relative(tip.getOpposite());
        BlockState before = level.getBlockState(support);
        level.setBlock(support, block.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        boolean holds = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("nomansland:icicles")).defaultBlockState()
                .setValue(BlockStateProperties.VERTICAL_DIRECTION, tip).canSurvive(level, pos);
        level.setBlock(support, before, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        return holds;
    }
}
