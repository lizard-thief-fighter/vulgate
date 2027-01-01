package vulgate.test;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.configurations.GeodeConfiguration;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("vulgate")
@PrefixGameTestTemplate(false)
public final class GeodeTest {
    private static int shellIn(GameTestHelper helper, Block surroundings, String geode, int chunk) {
        ServerLevel level = helper.getLevel();
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) level.getChunk(chunk + x, chunk + z);
        BlockPos center = new BlockPos(chunk * 16 + 8, 100, chunk * 16 + 8);
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-8, -8, -8), center.offset(16, 16, 16))) {
            level.setBlock(pos, surroundings.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        var feature = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE).get(ResourceLocation.parse(geode));
        helper.assertTrue(feature != null, "missing " + geode);
        BlockState outer = ((GeodeConfiguration) feature.config()).geodeBlockSettings.outerLayerProvider.getState(RandomSource.create(1), center);
        boolean placed = feature.place(level, level.getChunkSource().getGenerator(), RandomSource.create(7), center);
        int shell = 0;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-8, -8, -8), center.offset(16, 16, 16))) {
            if (level.getBlockState(pos).equals(outer)) shell++;
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        helper.assertTrue(placed == shell > 0, geode + " reported " + placed + " with a shell of " + shell);
        return shell;
    }

    @GameTest(template = "empty")
    public static void geodesUseTheirOwnInvalidBlocks(GameTestHelper helper) {
        String adamant = ModList.get().isLoaded("create") ? "vulgate:geode/adamant" : "vulgate:geode/adamant_plain";
        helper.assertTrue(shellIn(helper, Blocks.LAVA, adamant, 3000) > 0, "no adamant geode in lava");
        helper.assertTrue(shellIn(helper, Blocks.WATER, adamant, 3010) == 0, "adamant geode in water");
        helper.assertTrue(shellIn(helper, Blocks.STONE, "vulgate:geode/diamond", 3020) > 0, "no diamond geode in stone");
        helper.assertTrue(shellIn(helper, Blocks.LAVA, "vulgate:geode/diamond", 3030) == 0, "diamond geode in lava");
        helper.succeed();
    }
}
