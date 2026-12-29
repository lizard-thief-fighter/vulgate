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
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

@GameTestHolder("vulgate")
@PrefixGameTestTemplate(false)
public final class BoulderTest {
    @GameTest(template = "empty")
    public static void bouldersHaveTheRightOre(GameTestHelper helper) {
        check(helper, "copper_mossy", Set.of("minecraft:copper_ore"), 3200);
        check(helper, "redstone_mossy", Set.of("minecraft:redstone_ore"), 3210);
        check(helper, "zinc_pale", ModList.get().isLoaded("create")
                ? Set.of("vulgate:diorite_zinc_ore", "vulgate:calcite_zinc_ore") : Set.of(), 3220);
        helper.succeed();
    }

    private static void check(GameTestHelper helper, String boulder, Set<String> wanted, int chunk) {
        ServerLevel level = helper.getLevel();
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) level.getChunk(chunk + x, chunk + z);
        BlockPos center = new BlockPos(chunk * 16 + 8, 100, chunk * 16 + 8);
        var feature = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE)
                .get(ResourceLocation.parse("vulgate:boulder/" + boulder));
        helper.assertTrue(feature != null, "missing boulder/" + boulder);
        int rock = 0;
        int[] counts = new int[20];
        Map<String, Integer> ores = new TreeMap<>();
        int fitting = 0;
        int boulders = 0;
        int visible = 0;
        for (int seed = 0; seed < 40; seed++) {
            boolean open = false;
            int rockBefore = rock;
            int before = ores.values().stream().mapToInt(Integer::intValue).sum();
            for (BlockPos pos : BlockPos.betweenClosed(center.offset(-16, -16, -16), center.offset(16, 16, 16))) {
                level.setBlock(pos, (pos.getY() > center.getY() + 3 ? Blocks.AIR : Blocks.DIRT).defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
            feature.place(level, level.getChunkSource().getGenerator(), RandomSource.create(seed), center);
            for (BlockPos pos : BlockPos.betweenClosed(center.offset(-16, -16, -16), center.offset(16, 16, 16))) {
                String id = level.getBlockState(pos).getBlockHolder().getRegisteredName();
                if (id.endsWith("_ore")) {
                    ores.merge(id, 1, Integer::sum);
                    if (level.isEmptyBlock(pos.above())) open = true;
                } else if (!id.equals("minecraft:dirt") && !id.equals("minecraft:air")) {
                    rock++;
                }
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
            int held = ores.values().stream().mapToInt(Integer::intValue).sum() - before;
            if (rock == rockBefore) continue;
            boulders++;
            if (open) visible++;
            counts[Math.min(held, 19)]++;
            if (held >= 4 && held <= 8) fitting++;
        }
        System.out.println(boulders + " " + boulder + " boulders, ore on top of " + visible + ": " + ores + ", by amount " + Arrays.toString(counts));
        helper.assertTrue(rock > 0, "no " + boulder + " boulders");
        helper.assertTrue(ores.keySet().equals(wanted), boulder + " has " + ores);
        helper.assertTrue(boulders >= 5, "only " + boulders + " " + boulder + " boulders");
        helper.assertTrue(wanted.isEmpty() || fitting >= boulders * 0.9, boulder + ": only " + fitting + " of " + boulders + " hold 4 to 8 ore");
        helper.assertTrue(wanted.isEmpty() || visible >= boulders * 0.8, boulder + ": ore only shows on " + visible + " of " + boulders);
    }
}
