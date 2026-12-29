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
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("vulgate")
@PrefixGameTestTemplate(false)
public final class ColonyTest {
    @GameTest(template = "empty")
    public static void coloniesMixWithMushrooms(GameTestHelper helper) {
        if (ModList.get().isLoaded("farmersdelight")) {
            check(helper, "brown", "minecraft:brown_mushroom", "farmersdelight:brown_mushroom_colony", 3100);
            check(helper, "red", "minecraft:red_mushroom", "farmersdelight:red_mushroom_colony", 3110);
            check(helper, "field", "nomansland:field_mushroom", "nomansland:field_mushroom_colony", 3120);
        }
        helper.succeed();
    }

    private static void check(GameTestHelper helper, String name, String mushroom, String colony, int chunk) {
        ServerLevel level = helper.getLevel();
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) level.getChunk(chunk + x, chunk + z);
        BlockPos center = new BlockPos(chunk * 16 + 8, 100, chunk * 16 + 8);
        var feature = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE)
                .get(ResourceLocation.parse("vulgate:colony/" + name));
        helper.assertTrue(feature != null, "missing colony/" + name);
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-8, -1, -8), center.offset(8, -1, 8))) {
            set(level, pos, Blocks.MYCELIUM.defaultBlockState());
        }
        int patches = 40;
        int mushrooms = 0;
        int colonies = 0;
        for (int seed = 0; seed < patches; seed++) {
            feature.place(level, level.getChunkSource().getGenerator(), RandomSource.create(seed), center);
            for (BlockPos pos : BlockPos.betweenClosed(center.offset(-8, 0, -8), center.offset(8, 0, 8))) {
                String id = level.getBlockState(pos).getBlockHolder().getRegisteredName();
                if (id.equals(mushroom)) mushrooms++;
                if (id.equals(colony)) colonies++;
                set(level, pos, Blocks.AIR.defaultBlockState());
            }
        }
        String counts = name + ": " + mushrooms + " mushrooms and " + colonies + " colonies in " + patches + " patches";
        System.out.println(counts);
        helper.assertTrue(colonies > 0 && mushrooms > colonies, counts);
        helper.assertTrue(mushrooms + colonies <= patches * 12, "too big, " + counts);
    }

    private static void set(ServerLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }
}
