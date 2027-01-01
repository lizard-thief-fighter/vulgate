package vulgate.test;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IceBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Method;

@GameTestHolder("vulgate")
@PrefixGameTestTemplate(false)
public final class IceTest {
    @GameTest(template = "empty")
    public static void frozenOceanIceStays(GameTestHelper helper) throws ReflectiveOperationException {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        Method melt = IceBlock.class.getDeclaredMethod("melt", BlockState.class, Level.class, BlockPos.class);
        melt.setAccessible(true);
        BlockState ice = Blocks.ICE.defaultBlockState();
        level.setBlock(pos, ice, Block.UPDATE_CLIENTS);
        melt.invoke(ice.getBlock(), ice, level, pos);
        boolean elsewhere = !level.getBlockState(pos).is(Blocks.ICE);
        helper.setBiome(Biomes.FROZEN_OCEAN);
        level.setBlock(pos, ice, Block.UPDATE_CLIENTS);
        melt.invoke(ice.getBlock(), ice, level, pos);
        boolean stays = level.getBlockState(pos).is(Blocks.ICE);
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        helper.assertTrue(elsewhere, "ice does not melt in other biomes");
        helper.assertTrue(stays, "ice melted in the frozen ocean");
        level.setBlock(pos.below(), Blocks.BLUE_ICE.defaultBlockState(), Block.UPDATE_CLIENTS);
        helper.assertTrue(!Blocks.SNOW.defaultBlockState().canSurvive(level, pos), "snow sits on blue ice");
        helper.succeed();
    }
}
