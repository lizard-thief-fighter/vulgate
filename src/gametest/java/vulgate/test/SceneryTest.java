package vulgate.test;

import vulgate.scenery.SceneryFeature;
import vulgate.scenery.SceneryStructure;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

@GameTestHolder("vulgate")
@PrefixGameTestTemplate(false)
public final class SceneryTest {
    private static final List<String> RUINS = List.of("broken_wall", "colonnade", "hut", "gateway", "tower_stub");
    private static final List<String> FOSSILS = List.of("ribcage", "skull", "spine", "fallen_ribs", "claw");

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("vulgate", path);
    }

    private static ResourceKey<LootTable> table(String name) {
        return ResourceKey.create(Registries.LOOT_TABLE, id("scenery/" + name));
    }

    @GameTest(template = "empty")
    public static void sceneryBrushing(GameTestHelper helper) {
        BlockPos pos = new BlockPos(5, 2, 5);
        helper.setBlock(pos, SceneryFeature.SUSPICIOUS_SOUL_SAND.get());
        BlockState state = helper.getBlockState(pos);
        helper.assertTrue(BlockEntityType.BRUSHABLE_BLOCK.isValid(state), "not valid for the brushable block entity");
        BrushableBlockEntity brushable = helper.getBlockEntity(pos);
        brushable.setLootTable(table("fossils"), 42L);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        long time = helper.getLevel().getGameTime();
        int deepest = 0;
        for (int stroke = 1; stroke <= 10; stroke++) {
            boolean done = brushable.brush(time + stroke * 11L, player, net.minecraft.core.Direction.UP);
            helper.assertTrue(done == (stroke == 10), "wrong completion at stroke " + stroke);
            if (!done) {
                int dusted = helper.getBlockState(pos).getValue(BlockStateProperties.DUSTED);
                helper.assertTrue(dusted >= deepest, "dusting went backwards");
                deepest = dusted;
            }
        }
        helper.assertTrue(deepest == 3, "never reached the last dusted stage");
        helper.assertBlockPresent(Blocks.SOUL_SAND, pos);
        List<ItemEntity> drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class,
                new net.minecraft.world.phys.AABB(helper.absolutePos(pos)).inflate(2));
        helper.assertTrue(!drops.isEmpty() && !drops.getFirst().getItem().isEmpty(), "no loot dropped");
        drops.forEach(ItemEntity::discard);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void sceneryLootIsOneModestStack(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (String name : List.of("ruins", "fossils")) {
            LootTable loot = level.getServer().reloadableRegistries().getLootTable(table(name));
            LootParams params = new LootParams.Builder(level)
                    .withParameter(LootContextParams.ORIGIN, Vec3.ZERO)
                    .create(LootContextParamSets.CHEST);
            for (long seed = 1; seed <= 300; seed++) {
                List<ItemStack> items = loot.getRandomItems(params, seed);
                helper.assertTrue(items.size() == 1 && !items.getFirst().isEmpty() && items.getFirst().getCount() <= 6,
                        name + " rolled " + items);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void sceneryDoesNotFall(GameTestHelper helper) {
        BlockPos pos = new BlockPos(8, 6, 8);
        helper.setBlock(pos, SceneryFeature.SUSPICIOUS_SOUL_SAND.get());
        helper.runAfterDelay(20, () -> {
            helper.assertBlockPresent(SceneryFeature.SUSPICIOUS_SOUL_SAND.get(), pos);
            helper.assertEntityNotPresent(EntityType.FALLING_BLOCK);
            helper.assertTrue(SceneryFeature.SUSPICIOUS_SOUL_SAND.get().getSpeedFactor() == Blocks.SOUL_SAND.getSpeedFactor(),
                    "does not slow like soul sand");
            helper.setBlock(pos, Blocks.AIR);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "sceneryTemplates")
    public static void sceneryTemplatesPlace(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (boolean ruin : new boolean[]{true, false}) {
            for (String name : ruin ? RUINS : FOSSILS) {
                StructureTemplate template = level.getStructureManager().get(id("scenery/" + name)).orElse(null);
                helper.assertTrue(template != null, "missing template " + name);
                var size = template.getSize();
                helper.assertTrue(size.getX() <= 16 && size.getZ() <= 16 && size.getY() <= 10, name + " is too big: " + size);
                BlockPos origin = helper.absolutePos(new BlockPos(0, 2, 0));
                template.placeInWorld(level, origin, origin, new StructurePlaceSettings().setKnownShape(true), level.random, 2);
                int solid = 0, suspicious = 0;
                for (BlockPos at : BlockPos.betweenClosed(origin, origin.offset(size.getX() - 1, size.getY() - 1, size.getZ() - 1))) {
                    BlockState state = level.getBlockState(at);
                    if (!state.isAir()) solid++;
                    if (state.is(SceneryFeature.SUSPICIOUS_SOUL_SAND.get())) {
                        suspicious++;
                        BrushableBlockEntity brushable = (BrushableBlockEntity) level.getBlockEntity(at);
                        String stored = brushable.saveWithoutMetadata(level.registryAccess()).getString("LootTable");
                        helper.assertTrue(stored.equals(table(ruin ? "ruins" : "fossils").location().toString()),
                                name + " has loot table '" + stored + "'");
                    }
                    level.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
                }
                helper.assertTrue(solid > 30, name + " placed only " + solid + " blocks");
                helper.assertTrue(suspicious >= 1 && suspicious <= 3, name + " has " + suspicious + " suspicious blocks");
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "sceneryFloor", timeoutTicks = 400)
    public static void sceneryFindsNetherFloors(GameTestHelper helper) {
        ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
        var chunks = nether.getChunkSource();
        for (String kind : List.of("scenery_ruin", "scenery_fossil")) {
            Structure structure = structure(nether, kind).value();
            helper.assertTrue(structure instanceof SceneryStructure, kind + " has the wrong type");
            int found = 0, tried = 0;
            while (found < 12 && tried < 200) {
                ChunkPos chunk = new ChunkPos(tried % 20 * 7 - 70, tried / 20 * 9 - 45);
                tried++;
                StructureStart start = structure.generate(nether.registryAccess(), chunks.getGenerator(),
                        chunks.getGenerator().getBiomeSource(), chunks.randomState(), nether.getStructureManager(),
                        nether.getSeed(), chunk, 0, nether, biome -> true);
                if (!start.isValid()) continue;
                found++;
                BoundingBox box = start.getPieces().getFirst().getBoundingBox();
                int floor = box.minY() + 1;
                helper.assertTrue(floor > chunks.getGenerator().getSeaLevel() && floor <= 250, "floor at " + floor);
                int supported = 0;
                for (BlockPos at : baseSamples(box)) {
                    NoiseColumn column = chunks.getGenerator().getBaseColumn(at.getX(), at.getZ(), nether, chunks.randomState());
                    for (int y = floor - 2; y <= floor; y++) {
                        if (column.getBlock(y).blocksMotion() && column.getBlock(y + 1).isAir()) {
                            supported++;
                            break;
                        }
                    }
                }
                helper.assertTrue(supported >= SceneryStructure.MIN_SUPPORTED, kind + " at " + box + " supported " + supported + "/9");
            }
            System.out.println("[scenery] " + kind + ": " + found + " floors in " + tried + " chunks");
            helper.assertTrue(found >= 12, kind + " found only " + found + " floors in " + tried + " chunks");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "sceneryNatural", timeoutTicks = 400)
    public static void sceneryGeneratesInTheNether(GameTestHelper helper) {
        ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
        for (String kind : List.of("scenery_ruin", "scenery_fossil")) {
            System.out.println("[scenery] searching " + kind);
            Holder<Structure> holder = structure(nether, kind);
            StructureStart start = firstSite(nether, kind, holder.value());
            helper.assertTrue(start != null, "no " + kind + " site near the origin");
            ChunkPos at = start.getChunkPos();
            BoundingBox box = start.getPieces().getFirst().getBoundingBox();
            nether.getChunk(at.x, at.z, ChunkStatus.STRUCTURE_STARTS).setStartForStructure(holder.value(), start);
            box.intersectingChunks().forEach(chunk -> {
                nether.getChunk(chunk.x, chunk.z);
                start.placeInChunk(nether, nether.structureManager(), nether.getChunkSource().getGenerator(), nether.random,
                        new BoundingBox(chunk.getMinBlockX(), nether.getMinBuildHeight(), chunk.getMinBlockZ(),
                                chunk.getMaxBlockX(), nether.getMaxBuildHeight() - 1, chunk.getMaxBlockZ()), chunk);
            });
            int placed = 0;
            for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                BlockState state = nether.getBlockState(pos);
                if (state.is(Blocks.BONE_BLOCK) || state.is(Blocks.POLISHED_BASALT) || state.is(Blocks.NETHER_BRICKS)
                        || state.is(Blocks.POLISHED_BLACKSTONE_BRICKS)) placed++;
            }
            int supported = 0;
            for (BlockPos pos : baseSamples(box)) {
                if (nether.getBlockState(pos).blocksMotion() || nether.getBlockState(pos.below()).blocksMotion()) supported++;
            }
            System.out.println("[scenery] site " + at + " natural " + kind + " at " + box + " blocks " + placed + " supported " + supported);
            helper.assertTrue(placed > 10, kind + " did not generate, blocks " + placed);
            helper.assertTrue(supported >= SceneryStructure.MIN_SUPPORTED, kind + " floats: " + supported + "/9");
        }
        helper.succeed();
    }

    private static StructureStart firstSite(ServerLevel level, String set, Structure structure) {
        var chunks = level.getChunkSource();
        RandomSpreadStructurePlacement placement = (RandomSpreadStructurePlacement) level.registryAccess()
                .registryOrThrow(Registries.STRUCTURE_SET).getOrThrow(ResourceKey.create(Registries.STRUCTURE_SET, id(set)))
                .placement();
        for (int ring = 3; ring <= 30; ring++) {
            for (int x = -ring; x <= ring; x++) {
                for (int z = -ring; z <= ring; z++) {
                    if (Math.max(Math.abs(x), Math.abs(z)) != ring) continue;
                    ChunkPos chunk = placement.getPotentialStructureChunk(level.getSeed(),
                            x * placement.spacing(), z * placement.spacing());
                    if (!placement.isStructureChunk(chunks.getGeneratorState(), chunk.x, chunk.z)) continue;
                    StructureStart start = structure.generate(level.registryAccess(), chunks.getGenerator(), chunks.getGenerator().getBiomeSource(),
                            chunks.randomState(), level.getStructureManager(), level.getSeed(), chunk, 0, level,
                            structure.biomes()::contains);
                    if (start.isValid()) return start;
                }
            }
        }
        return null;
    }

    private static Holder<Structure> structure(ServerLevel level, String name) {
        return level.registryAccess().registryOrThrow(Registries.STRUCTURE)
                .getHolderOrThrow(ResourceKey.create(Registries.STRUCTURE, id(name)));
    }

    private static List<BlockPos> baseSamples(BoundingBox box) {
        List<BlockPos> samples = new ArrayList<>();
        for (int x : new int[]{box.minX(), (box.minX() + box.maxX()) / 2, box.maxX()}) {
            for (int z : new int[]{box.minZ(), (box.minZ() + box.maxZ()) / 2, box.maxZ()}) {
                samples.add(new BlockPos(x, box.minY(), z));
            }
        }
        return samples;
    }
}
