package vulgate.test;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import vulgate.crops.DispenserRules;

@GameTestHolder("vulgate")
@PrefixGameTestTemplate(false)
public final class CropTest {
    private static boolean foreign(GameTestHelper helper, Block plant) {
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        return DispenserRules.isForeign(helper.getLevel(), pos, plant.defaultBlockState());
    }

    @GameTest(template = "empty")
    public static void cropsKnowTheirBiomes(GameTestHelper helper) {
        helper.setBiome(Biomes.DESERT);
        helper.assertTrue(foreign(helper, Blocks.WHEAT), "wheat belongs in the desert");
        helper.assertTrue(foreign(helper, Blocks.RED_MUSHROOM), "big mushrooms belong in the desert");
        helper.assertTrue(!foreign(helper, Blocks.GRASS_BLOCK), "grass has a rule");
        helper.setBiome(Biomes.PLAINS);
        helper.assertTrue(!foreign(helper, Blocks.WHEAT), "wheat does not belong in plains");
        helper.assertTrue(foreign(helper, Blocks.SWEET_BERRY_BUSH), "sweet berries belong in plains");
        helper.assertTrue(foreign(helper, Blocks.BAMBOO), "bamboo belongs in plains");
        helper.setBiome(Biomes.TAIGA);
        helper.assertTrue(foreign(helper, Blocks.PUMPKIN_STEM), "pumpkins belong in taigas");
        helper.setBiome(Biomes.JUNGLE);
        helper.assertTrue(!foreign(helper, Blocks.PITCHER_CROP), "pitcher plants do not belong in jungles");
        helper.succeed();
    }
}
