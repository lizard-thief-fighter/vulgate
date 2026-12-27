package vulgate.test;

import vulgate.Vulgate;
import vulgate.chamber.AlchemistElement;
import vulgate.chamber.HeavyCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import dev.worldgen.lithostitched.worldgen.poolelement.DelegatingPoolElement;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;

@GameTestHolder("vulgate")
@PrefixGameTestTemplate(false)
public final class ChamberTest {
    private static boolean fullCopper(BlockState state) {
        String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        return path.contains("copper") && !path.contains("bulb") && !path.contains("door");
    }

    private static boolean dungeonBlock(BlockState state) {
        return state.is(Blocks.VAULT) || state.is(Blocks.TRIAL_SPAWNER) || state.is(Blocks.SPAWNER);
    }

    private static boolean marker(BlockState state) {
        return state.is(Blocks.BLUE_CONCRETE) || state.is(Blocks.RED_CONCRETE)
                || state.is(Blocks.YELLOW_CONCRETE) || state.is(Blocks.ORANGE_CONCRETE);
    }

    private static int count(ServerLevel level, BoundingBox box, Predicate<BlockState> test) {
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            if (test.test(level.getBlockState(p))) n++;
        }
        return n;
    }

    @GameTest(template = "empty")
    public static void chamberStripsVanillaPieces(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var templates = level.getStructureManager();
        int column = 0;
        int copperBefore = 0, copperAfter = 0, dungeonBefore = 0, dungeonAfter = 0;
        for (String name : new String[]{"chamber/pedestal", "chamber/assembly", "chamber/chamber_8", "reward/vault",
                "reward/ominous_vault", "spawner/melee/zombie", "spawner/breeze/breeze"}) {
            ResourceLocation id = ResourceLocation.withDefaultNamespace("trial_chambers/" + name);
            var template = templates.getOrCreate(id);
            BlockPos raw = new BlockPos(30000 + column, 100, 30000);
            BlockPos processed = raw.offset(0, 0, 100);
            column += 64;
            template.placeInWorld(level, raw, raw, new StructurePlaceSettings().setKnownShape(true), level.getRandom(), 2);
            StructurePoolElement element = StructurePoolElement.single(id.toString()).apply(StructureTemplatePool.Projection.RIGID);
            element.place(templates, level, level.structureManager(), level.getChunkSource().getGenerator(), processed, processed,
                    Rotation.NONE, BoundingBox.infinite(), level.getRandom(), LiquidSettings.IGNORE_WATERLOGGING, false);
            BoundingBox a = template.getBoundingBox(new StructurePlaceSettings(), raw);
            BoundingBox b = template.getBoundingBox(new StructurePlaceSettings(), processed);
            copperBefore += count(level, a, ChamberTest::fullCopper);
            copperAfter += count(level, b, ChamberTest::fullCopper);
            dungeonBefore += count(level, a, ChamberTest::dungeonBlock);
            dungeonAfter += count(level, b, ChamberTest::dungeonBlock);
        }
        log("copper " + copperBefore + " -> " + copperAfter + ", vaults/spawners " + dungeonBefore + " -> " + dungeonAfter);
        helper.assertTrue(dungeonBefore >= 4, "expected vaults and spawners in the raw templates, got " + dungeonBefore);
        helper.assertTrue(dungeonAfter == 0, "vaults or spawners survived: " + dungeonAfter);
        helper.assertTrue(copperBefore > 500, "raw rooms should be copper heavy, got " + copperBefore);
        double kept = copperAfter / (double) copperBefore;
        helper.assertTrue(kept > 0.02 && kept < 0.2, "kept copper share " + kept);
        helper.succeed();
    }

    private static void log(String text) {
        com.mojang.logging.LogUtils.getLogger().info("[chamber test] {}", text);
    }

    private static StructureStart generate(ServerLevel level, ResourceLocation id, ChunkPos chunk, long seed) {
        Structure structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE)
                .getOrThrow(ResourceKey.create(Registries.STRUCTURE, id));
        var source = level.getChunkSource();
        return structure.generate(level.registryAccess(), source.getGenerator(), source.getGenerator().getBiomeSource(),
                source.randomState(), level.getStructureManager(), seed, chunk, 0, level, biome -> true);
    }

    private static StructurePoolElement alchemist(StructurePoolElement element) {
        return element instanceof DelegatingPoolElement wrapper ? wrapper.delegate() : element;
    }

    private static Map<String, Integer> alchemistPieces(StructureStart start) {
        Map<String, Integer> found = new HashMap<>();
        for (StructurePiece piece : start.getPieces()) {
            if (piece instanceof PoolElementStructurePiece jigsaw && alchemist(jigsaw.getElement()) instanceof AlchemistElement element) {
                found.merge(element.location().getPath(), 1, Integer::sum);
            }
        }
        return found;
    }

    private static final ResourceLocation TRIALS = ResourceLocation.withDefaultNamespace("trial_chambers");
    private static final String PASSAGE = "chamber/alchemist_passage";
    private static final String SANCTUM = "alchemist_ruins/moon_sanctum_1";

    @GameTest(template = "empty", timeoutTicks = 1200)
    public static void chamberBranchesIntoAlchemistRooms(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int[] passageCounts = new int[4];
        int[] roomCounts = new int[4];
        int sanctums = 0, cores = 0;
        int samples = 40;
        for (int i = 0; i < samples; i++) {
            StructureStart start = generate(level, TRIALS, new ChunkPos(i * 40, -3000), level.getSeed() + i);
            helper.assertTrue(start.isValid(), "trial chamber did not generate");
            Map<String, Integer> found = alchemistPieces(start);
            int passages = found.getOrDefault(PASSAGE, 0);
            int rooms = found.values().stream().mapToInt(Integer::intValue).sum() - passages;
            helper.assertTrue(passages <= 3 && rooms <= 3, "too many alchemist pieces: " + found);
            helper.assertTrue(found.getOrDefault(SANCTUM, 0) <= 1, "two moon sanctums");
            passageCounts[passages]++;
            roomCounts[rooms]++;
            sanctums += found.getOrDefault(SANCTUM, 0);
            var pieces = new net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer(start.getPieces());
            if (HeavyCore.room(level.getSeed(), pieces).isPresent()) cores++;
        }
        log("of " + samples + ": passages 0..3 " + java.util.Arrays.toString(passageCounts)
                + ", rooms 0..3 " + java.util.Arrays.toString(roomCounts) + ", sanctums " + sanctums + ", heavy core " + cores);
        helper.assertTrue(samples - roomCounts[0] >= samples * 3 / 4, "too few chambers have an alchemist room");
        helper.assertTrue(sanctums > 0, "moon sanctum never appeared");
        helper.assertTrue(cores >= samples / 8 && cores <= samples * 5 / 8, "heavy core rate " + cores + "/" + samples);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 1200)
    public static void chamberPlacesWholeDungeon(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        StructureStart start = null;
        for (int i = 0; i < 60; i++) {
            StructureStart candidate = generate(level, TRIALS, new ChunkPos(2500, 2500), level.getSeed() + i);
            var pieces = new net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer(candidate.getPieces());
            if (HeavyCore.room(level.getSeed(), pieces).isPresent() && alchemistPieces(candidate).containsKey(SANCTUM)) {
                start = candidate;
                break;
            }
        }
        helper.assertTrue(start != null, "no seed with both a heavy core room and a moon sanctum");
        BoundingBox box = BoundingBox.encapsulatingBoxes(start.getPieces().stream().map(StructurePiece::getBoundingBox).toList()).orElseThrow();
        for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) {
            for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                start.placeInChunk(level, level.structureManager(), level.getChunkSource().getGenerator(), RandomSource.create(7),
                        new BoundingBox(cx << 4, level.getMinBuildHeight(), cz << 4, (cx << 4) + 15, level.getMaxBuildHeight() - 1, (cz << 4) + 15),
                        new ChunkPos(cx, cz));
            }
        }
        var context = net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext.fromLevel(level);
        var saved = new net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer(start.getPieces()).save(context);
        var loaded = net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer.load((net.minecraft.nbt.ListTag) saved, context);
        helper.assertTrue(loaded.pieces().size() == start.getPieces().size(), "pieces lost on save and load");
        int markers = 0;
        for (StructurePiece piece : start.getPieces()) {
            if (piece instanceof PoolElementStructurePiece jigsaw && alchemist(jigsaw.getElement()) instanceof AlchemistElement) {
                markers += count(level, piece.getBoundingBox(), ChamberTest::marker);
            }
        }
        int dungeon = count(level, box, ChamberTest::dungeonBlock);
        int cores = count(level, box, s -> s.is(Blocks.HEAVY_CORE));
        int pots = count(level, box, s -> {
            ResourceLocation key = BuiltInRegistries.BLOCK.getKey(s.getBlock());
            return key.getNamespace().equals("nomansland") && key.getPath().contains("pot");
        });
        log("whole dungeon " + box + ": markers " + markers + ", vaults/spawners " + dungeon + ", heavy cores " + cores + ", alchemist pot blocks " + pots);
        helper.assertTrue(markers == 0, "concrete placeholders left: " + markers);
        helper.assertTrue(dungeon == 0, "vaults or spawners left: " + dungeon);
        helper.assertTrue(cores == 1, "heavy cores: " + cores);
        helper.assertTrue(pots > 0, "no pots were made from the placeholders");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void chamberMonolithStandsOverIt(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var sets = level.registryAccess().registryOrThrow(Registries.STRUCTURE_SET);
        var chambers = sets.get(TRIALS).placement();
        var monoliths = sets.get(Vulgate.id("chamber_monolith")).placement();
        var a = (net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement) chambers;
        var b = (net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement) monoliths;
        helper.assertValueEqual(a.spacing(), 64, "chamber spacing");
        for (long seed = 0; seed < 5; seed++) {
            for (int x = -200; x <= 200; x += 34) {
                for (int z = -200; z <= 200; z += 34) {
                    helper.assertTrue(a.getPotentialStructureChunk(seed, x, z).equals(b.getPotentialStructureChunk(seed, x, z)),
                            "monolith chunk differs from chamber chunk");
                }
            }
        }
        for (int i = 0; i < 8; i++) {
            ChunkPos chunk = new ChunkPos(3000 + i * 3, -2500);
            StructureStart start = generate(level, Vulgate.id("chamber_monolith"), chunk, level.getSeed() + i);
            helper.assertTrue(start.isValid() && start.getPieces().size() == 1, "monolith did not generate");
            BoundingBox box = start.getPieces().get(0).getBoundingBox();
            helper.assertTrue(box.minX() >= chunk.getMinBlockX() && box.maxX() <= chunk.getMaxBlockX()
                    && box.minZ() >= chunk.getMinBlockZ() && box.maxZ() <= chunk.getMaxBlockZ(), "monolith leaves its chunk");
            start.placeInChunk(level, level.structureManager(), level.getChunkSource().getGenerator(), RandomSource.create(1),
                    new BoundingBox(chunk.getMinBlockX(), level.getMinBuildHeight(), chunk.getMinBlockZ(),
                            chunk.getMaxBlockX(), level.getMaxBuildHeight() - 1, chunk.getMaxBlockZ()), chunk);
            BlockPos peak = new BlockPos(box.minX(), box.minY(), box.minZ());
            for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                if (!level.getBlockState(p).isAir() && p.getY() > peak.getY()) peak = p.immutable();
            }
            int above = peak.getY() - box.minY();
            helper.assertTrue(above >= 5 && above <= 9, "monolith height above its buried layer: " + above);
            int surface = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, peak.getX(), peak.getZ());
            helper.assertTrue(surface == peak.getY() + 1, "monolith is not exposed on the surface");
            helper.assertTrue(count(level, box, ChamberTest::fullCopper) >= 1, "no weathered copper on the monolith");
        }
        helper.succeed();
    }
}
