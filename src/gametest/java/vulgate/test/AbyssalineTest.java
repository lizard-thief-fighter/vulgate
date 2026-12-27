package vulgate.test;

import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("vulgate")
@PrefixGameTestTemplate(false)
public final class AbyssalineTest {
    @GameTest(template = "empty", timeoutTicks = 6000)
    public static void packTwistingThicketGenerates(GameTestHelper helper) {
        if (!ModList.get().isLoaded("abyssaline_testworld")) {
            helper.succeed();
            return;
        }
        ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
        var found = nether.findClosestBiome3d(b -> b.unwrapKey().orElseThrow().location().toString()
                .equals("abyssaline:twisting_thicket"), new BlockPos(0, 40, 0), 6400, 32, 16);
        helper.assertTrue(found != null, "no twisting thicket in the pack's Nether");
        BlockPos pos = found.getFirst();
        Map<String, Integer> biomes = new TreeMap<>();
        Map<Block, Integer> blocks = new java.util.HashMap<>();
        for (int cx = -1; cx <= 1; cx++) {
            for (int cz = -1; cz <= 1; cz++) {
                LevelChunk chunk = nether.getChunk((pos.getX() >> 4) + cx, (pos.getZ() >> 4) + cz);
                for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) for (int y = 6; y < 250; y++) {
                    BlockPos p = new BlockPos(chunk.getPos().getMinBlockX() + x, y, chunk.getPos().getMinBlockZ() + z);
                    String biome = nether.getBiome(p).unwrapKey().orElseThrow().location().toString();
                    biomes.merge(biome, 1, Integer::sum);
                    if (biome.equals("abyssaline:twisting_thicket")) blocks.merge(chunk.getBlockState(p).getBlock(), 1, Integer::sum);
                }
            }
        }
        com.mojang.logging.LogUtils.getLogger().info("PACK NETHER at {} biomes={} thicket: endStone={} netherrack={} nylium={} chorus={}",
                pos, biomes, blocks.getOrDefault(Blocks.END_STONE, 0), blocks.getOrDefault(Blocks.NETHERRACK, 0),
                blocks.getOrDefault(Blocks.WARPED_NYLIUM, 0), blocks.getOrDefault(Blocks.CHORUS_PLANT, 0));
        helper.assertTrue(blocks.getOrDefault(Blocks.END_STONE, 0) > 100 * blocks.getOrDefault(Blocks.NETHERRACK, 0) + 100,
                "thicket is not end stone");
        helper.succeed();
    }
}
