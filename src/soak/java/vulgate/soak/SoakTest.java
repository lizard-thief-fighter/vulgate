package vulgate.soak;

import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;

@GameTestHolder("vulgate_soak")
@PrefixGameTestTemplate(false)
public final class SoakTest {
    private static final Logger LOG = LogUtils.getLogger();

    private static StructureStart find(ServerLevel level, String id, BlockPos from) {
        var registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        var holder = registry.getHolderOrThrow(ResourceKey.create(Registries.STRUCTURE, ResourceLocation.parse(id)));
        var found = level.getChunkSource().getGenerator().findNearestMapStructure(level, HolderSet.direct(holder), from, 60, false);
        if (found == null) return null;
        var chunk = level.getChunk(found.getFirst());
        StructureStart start = chunk.getStartForStructure(holder.value());
        return start != null && start.isValid() ? start : null;
    }

    private static Map<Block, Integer> count(ServerLevel level, List<BoundingBox> boxes) {
        Map<Block, Integer> counts = new HashMap<>();
        java.util.Set<BlockPos> seen = new java.util.HashSet<>();
        for (BoundingBox b : boxes) {
            for (BlockPos p : BlockPos.betweenClosed(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ())) {
                if (seen.add(p.immutable())) counts.merge(level.getBlockState(p).getBlock(), 1, Integer::sum);
            }
        }
        return counts;
    }

    private static Map<String, Integer> named(Map<Block, Integer> counts, String... parts) {
        Map<String, Integer> out = new TreeMap<>();
        counts.forEach((block, n) -> {
            String id = BuiltInRegistries.BLOCK.getKey(block).toString();
            for (String part : parts) if (id.contains(part)) out.merge(id, n, Integer::sum);
        });
        return out;
    }

    @GameTest(template = "empty", timeoutTicks = 100000, batch = "a")
    public static void soakChamber(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (int i = 0; i < 3; i++) {
            StructureStart start = find(level, "minecraft:trial_chambers", new BlockPos(i * 6000, 0, i * 3000));
            if (start == null) {
                LOG.info("SOAK chamber {}: none", i);
                continue;
            }
            Map<Block, Integer> counts = count(level, start.getPieces().stream().map(StructurePiece::getBoundingBox).toList());
            int copperFull = counts.entrySet().stream().filter(e -> {
                String id = BuiltInRegistries.BLOCK.getKey(e.getKey()).getPath();
                return id.contains("copper") && !id.contains("bulb") && !id.contains("door") && !id.contains("ore");
            }).mapToInt(Map.Entry::getValue).sum();
            int alchemist = 0, concrete = 0;
            for (StructurePiece piece : start.getPieces()) if (piece.toString().contains("lchemist")) alchemist++;
            concrete = named(counts, "concrete").values().stream().mapToInt(Integer::intValue).sum();
            Map<String, int[]> dim = new TreeMap<>();
            for (StructurePiece piece : start.getPieces()) {
                var room = vulgate.garrison.GarrisonPieces.room(piece);
                if (room == null) continue;
                BoundingBox b = piece.getBoundingBox();
                int[] c = dim.computeIfAbsent(room.zone().name, k -> new int[4]);
                c[3]++;
                for (BlockPos p : BlockPos.betweenClosed(b.minX(), b.minY() + 1, b.minZ(), b.maxX(), b.maxY(), b.maxZ())) {
                    if (!level.getBlockState(p).isAir() || !level.getBlockState(p.above()).isAir()
                            || !level.getBlockState(p.below()).isSolidRender(level, p.below())) continue;
                    c[0]++;
                    int light = level.getBrightness(LightLayer.BLOCK, p);
                    if (light <= 7) c[1]++;
                    if (light == 0) c[2]++;
                }
            }
            StringBuilder zones = new StringBuilder();
            dim.forEach((zone, c) -> zones.append(zone).append(" x").append(c[3]).append(": floor ").append(c[0]).append(" dim ")
                    .append(c[1]).append(" dark ").append(c[2]).append("; "));
            StructureStart monolith = null;
            var set = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(ResourceLocation.parse("vulgate:chamber_monolith"));
            monolith = level.getChunk(start.getChunkPos().x, start.getChunkPos().z).getStartForStructure(set);
            LOG.info("SOAK chamber {} at {} pieces={} alchemistPieces={} copper={} tuff={} forbidden={} concrete={} heavyCore={} pots={} monolith={} zones[{}]",
                    i, start.getChunkPos().getWorldPosition(), start.getPieces().size(), alchemist, copperFull,
                    named(counts, "tuff").values().stream().mapToInt(Integer::intValue).sum(),
                    named(counts, "vault", "spawner"), concrete, named(counts, "heavy_core"), named(counts, "_pot"),
                    monolith != null && monolith.isValid() ? monolith.getBoundingBox() : "none", zones);
            helper.assertTrue(named(counts, "vault", "spawner").isEmpty(), "chamber still has " + named(counts, "vault", "spawner"));
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100000, batch = "b")
    public static void soakFortress(GameTestHelper helper) {
        ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
        for (int i = 0; i < 2; i++) {
            StructureStart start = find(nether, "minecraft:fortress", new BlockPos(i * 3000, 0, 0));
            if (start == null) {
                LOG.info("SOAK fortress {}: none", i);
                continue;
            }
            Map<Block, Integer> counts = count(nether, start.getPieces().stream().map(StructurePiece::getBoundingBox).toList());
            Map<String, Integer> fronts = new TreeMap<>();
            for (StructurePiece piece : start.getPieces()) {
                fronts.merge(vulgate.fortress.FortressFronts.frontOf(piece).name(), 1, Integer::sum);
            }
            LOG.info("SOAK fortress {} at {} pieces={} fronts={} forbidden={} box={}", i, start.getChunkPos().getWorldPosition(),
                    start.getPieces().size(), fronts, named(counts, "vault", "spawner"), start.getBoundingBox());
            helper.assertTrue(named(counts, "vault", "spawner").isEmpty(), "fortress still has " + named(counts, "vault", "spawner"));
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100000, batch = "c")
    public static void soakTerrain(GameTestHelper helper) {
        ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
        Map<String, Integer> starts = new TreeMap<>(), biomes = new TreeMap<>();
        var structures = nether.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (int cx = 0; cx < 6; cx++) for (int cz = 0; cz < 6; cz++) {
            var chunk = nether.getChunk(-200 + cx, 100 + cz);
            chunk.getAllStarts().forEach((s, st) -> { if (st.isValid()) starts.merge(structures.getKey(s).toString(), 1, Integer::sum); });
            for (int y = 16; y < 250; y += 32) biomes.merge(nether.getBiome(chunk.getPos().getMiddleBlockPosition(y)).unwrapKey().orElseThrow().location().toString(), 1, Integer::sum);
        }
        LOG.info("SOAK nether 36 chunks: structures={} biomes={}", starts, biomes);
        ServerLevel level = helper.getLevel();
        var ocean = level.findClosestBiome3d(b -> b.is(Biomes.WARM_OCEAN), BlockPos.ZERO, 6400, 64, 64);
        if (ocean != null) {
            int sponges = 0;
            int ox = ocean.getFirst().getX() >> 4, oz = ocean.getFirst().getZ() >> 4, n = 0;
            for (int cx = -5; cx <= 5; cx++) for (int cz = -5; cz <= 5; cz++) {
                var chunk = level.getChunk(ox + cx, oz + cz);
                if (level.getBiome(chunk.getPos().getMiddleBlockPosition(50)).is(Biomes.WARM_OCEAN)) n++;
                for (BlockPos p : BlockPos.betweenClosed(chunk.getPos().getMinBlockX(), 20, chunk.getPos().getMinBlockZ(), chunk.getPos().getMaxBlockX(), 62, chunk.getPos().getMaxBlockZ()))
                    if (chunk.getBlockState(p).is(net.minecraft.world.level.block.Blocks.WET_SPONGE)) sponges++;
            }
            LOG.info("SOAK warm ocean at {}: {} warm chunks, {} sponges", ocean.getFirst(), n, sponges);
        } else LOG.info("SOAK warm ocean: none found");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100000, batch = "d")
    public static void soakScenery(GameTestHelper helper) {
        ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
        var structures = nether.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (var entry : structures.entrySet()) {
            String id = entry.getKey().location().toString();
            if (!id.startsWith("vulgate:") || id.contains("monolith")) continue;
            int good = 0, bad = 0;
            for (int i = 0; i < 3; i++) {
                StructureStart start = find(nether, id, new BlockPos(i * 2500, 60, -i * 1700));
                if (start == null) continue;
                BoundingBox b = start.getPieces().get(0).getBoundingBox();
                int solid = 0, total = 0;
                for (int x = b.minX(); x <= b.maxX(); x++) for (int z = b.minZ(); z <= b.maxZ(); z++) {
                    total++;
                    if (nether.getBlockState(new BlockPos(x, b.minY() - 1, z)).blocksMotion()) solid++;
                }
                int brushable = named(count(nether, List.of(b)), "suspicious").values().stream().mapToInt(Integer::intValue).sum();
                LOG.info("SOAK {} at {} biome={} ground {}/{} brushable={}", id, b.getCenter(),
                        nether.getBiome(b.getCenter()).unwrapKey().orElseThrow().location(), solid, total, brushable);
                if (solid * 10 >= total * 7) good++; else bad++;
            }
            LOG.info("SOAK {}: {} well grounded, {} not", id, good, bad);
        }
        helper.succeed();
    }
}
