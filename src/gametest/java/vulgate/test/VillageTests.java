package vulgate.test;

import vulgate.villages.AbandonedVillages;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("vulgate")
@PrefixGameTestTemplate(false)
public final class VillageTests {
    @GameTest(template = "empty")
    public static void abandonedVillageSpiders(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 2, 8));
        BoundingBox box = BoundingBox.fromCorners(pos.offset(-6, -1, -6), pos.offset(6, 8, 6));
        List<EntityType<?>> before = spawnTypes(level, pos);
        helper.assertTrue(before.contains(EntityType.ZOMBIE) && !before.contains(EntityType.CAVE_SPIDER), "odd biome list " + before);

        Runnable remove = village(level, "village/plains/town_centers/plains_fountain_01", box);
        List<EntityType<?>> living = spawnTypes(level, pos);
        remove.run();
        remove = village(level, "village/plains/zombie/town_centers/plains_fountain_01", box);
        List<EntityType<?>> abandoned = spawnTypes(level, pos), above = spawnTypes(level, pos.above(25));
        remove.run();

        helper.assertValueEqual(living, before, "spawns in a living village");
        helper.assertValueEqual(above, before, "spawns above the village");
        helper.assertFalse(abandoned.contains(EntityType.ZOMBIE), "zombies in an abandoned village");
        helper.assertTrue(abandoned.contains(EntityType.ZOMBIE_VILLAGER), "zombie villagers are gone");
        helper.assertTrue(abandoned.contains(EntityType.SPIDER) && abandoned.contains(EntityType.CAVE_SPIDER), "no spiders: " + abandoned);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void tellsAbandonedVillagesApart(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        var source = level.getChunkSource();
        StringBuilder report = new StringBuilder();
        for (var key : List.of(BuiltinStructures.VILLAGE_PLAINS, BuiltinStructures.VILLAGE_DESERT, BuiltinStructures.VILLAGE_SAVANNA,
                BuiltinStructures.VILLAGE_SNOWY, BuiltinStructures.VILLAGE_TAIGA)) {
            int abandoned = 0, living = 0;
            for (long seed = 0; seed < 1500 && (abandoned == 0 || living < 5); seed++) {
                StructureStart start = registry.getOrThrow(key).generate(level.registryAccess(), source.getGenerator(),
                        source.getGenerator().getBiomeSource(), source.randomState(), level.getStructureManager(), seed,
                        new ChunkPos(500, 500), 0, level, biome -> true);
                if (!start.isValid()) continue;
                boolean first = AbandonedVillages.isAbandoned(start);
                boolean any = start.getPieces().stream()
                        .anyMatch(p -> p instanceof PoolElementStructurePiece e && e.getElement().toString().contains("/zombie/"));
                helper.assertValueEqual(first, any, key.location() + " with seed " + seed);
                if (first) abandoned++; else living++;
            }
            report.append(key.location().getPath()).append(' ').append(abandoned).append('/').append(abandoned + living).append("  ");
            helper.assertTrue(abandoned > 0 && living > 0, "no sample: " + report);
        }
        com.mojang.logging.LogUtils.getLogger().info("Abandoned villages generated: {}", report);
        helper.succeed();
    }

    private static List<EntityType<?>> spawnTypes(ServerLevel level, BlockPos pos) {
        var biome = level.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(Biomes.PLAINS);
        return EventHooks.getPotentialSpawns(level, MobCategory.MONSTER, pos, biome.value().getMobSettings().getMobs(MobCategory.MONSTER))
                .unwrap().stream().<EntityType<?>>map(data -> data.type).toList();
    }

    private static Runnable village(ServerLevel level, String centre, BoundingBox box) {
        Structure structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getOrThrow(BuiltinStructures.VILLAGE_PLAINS);
        var element = StructurePoolElement.legacy(centre).apply(StructureTemplatePool.Projection.RIGID);
        var piece = new PoolElementStructurePiece(level.getStructureManager(), element,
                new BlockPos(box.minX(), box.minY(), box.minZ()), 1, Rotation.NONE, box, LiquidSettings.IGNORE_WATERLOGGING);
        ChunkPos origin = new ChunkPos(box.getCenter());
        level.getChunk(origin.x, origin.z)
                .setStartForStructure(structure, new StructureStart(structure, origin, 0, new PiecesContainer(List.of(piece))));
        ChunkPos.rangeClosed(new ChunkPos(box.minX() >> 4, box.minZ() >> 4), new ChunkPos(box.maxX() >> 4, box.maxZ() >> 4))
                .forEach(c -> level.getChunk(c.x, c.z).addReferenceForStructure(structure, origin.toLong()));
        return () -> level.getChunk(origin.x, origin.z).setStartForStructure(structure, StructureStart.INVALID_START);
    }
}
