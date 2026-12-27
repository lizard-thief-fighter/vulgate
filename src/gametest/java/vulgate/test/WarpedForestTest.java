package vulgate.test;

import vulgate.warpedforest.EndStoneBiomes;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.FixedBiomeSource;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.WorldGenerationContext;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@GameTestHolder("vulgate")
@PrefixGameTestTemplate(false)
public final class WarpedForestTest {
    private static final Logger LOG = LoggerFactory.getLogger("warpedforest-test");

    @GameTest(template = "empty", timeoutTicks = 2000)
    public static void warpedforest_surface_rule(GameTestHelper helper) {
        ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
        var biomes = nether.registryAccess().registryOrThrow(Registries.BIOME);
        var settings = ((NoiseBasedChunkGenerator) nether.getChunkSource().getGenerator()).generatorSettings();
        for (ResourceKey<Biome> key : List.of(Biomes.WARPED_FOREST, EndStoneBiomes.TWISTING_THICKET)) {
            var holder = biomes.getHolderOrThrow(key);
            var generator = new NoiseBasedChunkGenerator(new FixedBiomeSource(holder), settings);
            var random = nether.getChunkSource().randomState();
            Map<Block, Integer> counts = new HashMap<>();
            for (int cx = 0; cx < 4; cx++) {
                ProtoChunk chunk = new ProtoChunk(new ChunkPos(cx * 7, cx * 3), UpgradeData.EMPTY, nether, biomes, null);
                chunk.fillBiomesFromNoise((x, y, z, sampler) -> holder, random.sampler());
                BlockPos.MutableBlockPos fill = new BlockPos.MutableBlockPos();
                for (int x = 0; x < 16; x++) {
                    for (int z = 0; z < 16; z++) {
                        for (int y = 0; y < 256; y++) {
                            if (y >= 40 && y < 60 || y >= 100 && y < 120 || y >= 180 && y < 200) continue;
                            chunk.setBlockState(fill.set(chunk.getPos().getMinBlockX() + x, y, chunk.getPos().getMinBlockZ() + z),
                                    Blocks.NETHERRACK.defaultBlockState(), false);
                        }
                    }
                }
                Heightmap.primeHeightmaps(chunk, EnumSet.of(Heightmap.Types.WORLD_SURFACE_WG, Heightmap.Types.OCEAN_FLOOR_WG));
                generator.buildSurface(chunk, new WorldGenerationContext(generator, nether), random, nether.structureManager(),
                        new BiomeManager((x, y, z) -> holder, 0L), biomes, Blender.empty());
                BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
                for (int x = 0; x < 16; x++) {
                    for (int z = 0; z < 16; z++) {
                        for (int y = 0; y < 256; y++) {
                            Block block = chunk.getBlockState(pos.set(chunk.getPos().getMinBlockX() + x, y, chunk.getPos().getMinBlockZ() + z)).getBlock();
                            counts.merge(block, 1, Integer::sum);
                            if (y == 0 || y == 255) helper.assertTrue(block == Blocks.BEDROCK, "bedrock hole at y=" + y + ": " + block);
                        }
                    }
                }
            }
            LOG.info("{} surface only: {}", key.location(), counts);
            helper.assertTrue(counts.getOrDefault(Blocks.END_STONE, 0) > 150000, key.location() + " has little end stone");
            helper.assertTrue(!counts.containsKey(Blocks.NETHERRACK), key.location() + " has netherrack");
            helper.assertTrue(counts.containsKey(Blocks.WARPED_NYLIUM), key.location() + " has no nylium");

            var features = holder.value().getGenerationSettings().features().stream()
                    .flatMap(step -> step.stream()).map(feature -> feature.unwrapKey().map(k -> k.location().toString()).orElse(""))
                    .toList();
            for (String id : List.of("vulgate:warpedforest_chorus", "minecraft:ore_debris_small")) {
                helper.assertTrue(features.contains(id), key.location() + " lacks " + id);
            }
            helper.assertFalse(features.contains("abyssaline:pf_terrain/steep_surface_netherrack_warped"), "netherrack patching still on");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 2000)
    public static void warpedforest_worldgen(GameTestHelper helper) {
        checkBiome(helper, Biomes.WARPED_FOREST, 3);
    }

    private static void checkBiome(GameTestHelper helper, ResourceKey<Biome> biome, int radius) {
        ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
        var found = nether.findClosestBiome3d(holder -> holder.is(biome), new BlockPos(0, 64, 0), 6400, 32, 64);
        helper.assertTrue(found != null, "biome not found: " + biome.location());
        int cx = found.getFirst().getX() >> 4, cz = found.getFirst().getZ() >> 4;
        int bottom = nether.getMinBuildHeight();
        int top = bottom + Math.min(nether.getChunkSource().getGenerator().getGenDepth(), nether.getHeight()) - 1;
        Map<Block, Integer> counts = new HashMap<>();
        int columns = 0, badBedrock = 0;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = (cx - radius) * 16; x < (cx + radius + 1) * 16; x++) {
            for (int z = (cz - radius) * 16; z < (cz + radius + 1) * 16; z++) {
                nether.getChunk(x >> 4, z >> 4);
                if (nether.getBiome(pos.set(x, bottom, z)).is(biome) && !nether.getBlockState(pos).is(Blocks.BEDROCK)) badBedrock++;
                if (nether.getBiome(pos.set(x, top, z)).is(biome) && !nether.getBlockState(pos).is(Blocks.BEDROCK)) badBedrock++;
                boolean inside = false;
                for (int y = bottom; y <= top; y++) {
                    if (!nether.getBiome(pos.set(x, y, z)).is(biome)) continue;
                    inside = true;
                    counts.merge(nether.getBlockState(pos).getBlock(), 1, Integer::sum);
                }
                if (inside) columns++;
            }
        }
        int endStone = counts.getOrDefault(Blocks.END_STONE, 0);
        int netherrack = counts.getOrDefault(Blocks.NETHERRACK, 0);
        int chorus = counts.getOrDefault(Blocks.CHORUS_PLANT, 0) + counts.getOrDefault(Blocks.CHORUS_FLOWER, 0);
        int quartzGold = counts.getOrDefault(Blocks.NETHER_QUARTZ_ORE, 0) + counts.getOrDefault(Blocks.NETHER_GOLD_ORE, 0);
        LOG.info("{} top={} columns={} endStone={} netherrack={} nylium={} chorus={} quartzGold={} glowstone={} stems={} badBedrock={}",
                biome.location(), top, columns, endStone, netherrack, counts.getOrDefault(Blocks.WARPED_NYLIUM, 0), chorus,
                quartzGold, counts.getOrDefault(Blocks.GLOWSTONE, 0), counts.getOrDefault(Blocks.WARPED_STEM, 0), badBedrock);
        helper.assertTrue(columns > 256, "too little of the biome sampled: " + columns);
        helper.assertTrue(badBedrock == 0, "bedrock holes: " + badBedrock);
        helper.assertTrue(endStone > 10000, "little end stone: " + endStone);
        helper.assertTrue(netherrack * 1000 < endStone, "netherrack left: " + netherrack + " vs end stone " + endStone);
        helper.assertTrue(counts.getOrDefault(Blocks.WARPED_NYLIUM, 0) > 0, "no nylium floor");
        helper.assertTrue(chorus > 0, "no chorus");
        helper.assertTrue(quartzGold * 1000 < endStone, "quartz/gold in end stone: " + quartzGold);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void warpedforest_chorus_on_nylium(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos soil = new BlockPos(4, 1, 4);
        BlockPos above = soil.above();
        helper.setBlock(soil, Blocks.NETHERRACK);
        helper.assertFalse(Blocks.CHORUS_FLOWER.defaultBlockState().canSurvive(level, helper.absolutePos(above)), "netherrack is not soil");
        helper.setBlock(soil, Blocks.WARPED_NYLIUM);
        helper.assertTrue(Blocks.CHORUS_PLANT.defaultBlockState().canSurvive(level, helper.absolutePos(above)), "chorus plant on nylium");
        helper.setBlock(above, Blocks.CHORUS_FLOWER);
        BlockState flower = helper.getBlockState(above);
        helper.assertTrue(flower.canSurvive(level, helper.absolutePos(above)), "chorus flower on nylium");
        flower.randomTick(level, helper.absolutePos(above), level.random);
        helper.assertBlockPresent(Blocks.CHORUS_PLANT, above);
        helper.assertBlockPresent(Blocks.CHORUS_FLOWER, above.above());
        helper.assertTrue(Blocks.CHORUS_PLANT.defaultBlockState().canSurvive(level, helper.absolutePos(above.east())) , "branch beside stem");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void warpedforest_covered_nylium(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = new BlockPos(4, 1, 4);
        for (var entry : Map.of(Blocks.WARPED_NYLIUM, Blocks.END_STONE, Blocks.CRIMSON_NYLIUM, Blocks.NETHERRACK).entrySet()) {
            helper.setBlock(pos, entry.getKey());
            helper.setBlock(pos.above(), Blocks.STONE);
            helper.getBlockState(pos).randomTick(level, helper.absolutePos(pos), level.random);
            helper.assertBlockPresent(entry.getValue(), pos);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void warpedforest_end_stone_tags(GameTestHelper helper) {
        helper.assertTrue(Blocks.END_STONE.defaultBlockState().is(BlockTags.BASE_STONE_NETHER), "debris accepts end stone");
        helper.assertTrue(Blocks.END_STONE.defaultBlockState().is(BlockTags.NETHER_CARVER_REPLACEABLES), "carvers accept end stone");
        helper.succeed();
    }
}
