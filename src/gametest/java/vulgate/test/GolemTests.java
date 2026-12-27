package vulgate.test;

import vulgate.WarpstoneMobs;
import vulgate.golem.AbandonedVillages;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("vulgate")
@PrefixGameTestTemplate(false)
public final class GolemTests {
    private static Mob spawn(ServerLevel level, EntityType<? extends Mob> type, Vec3 pos, MobSpawnType reason) {
        Mob mob = type.create(level);
        mob.moveTo(pos.x, pos.y, pos.z, 0, 0);
        EventHooks.finalizeMobSpawn(mob, level, level.getCurrentDifficultyAt(mob.blockPosition()), reason, null);
        level.addFreshEntityWithPassengers(mob);
        return mob;
    }

    private static <T extends Entity> List<T> near(ServerLevel level, Class<T> type, Vec3 pos, double radius) {
        return level.getEntitiesOfClass(type, new AABB(pos, pos).inflate(radius));
    }

    private static List<? extends Mob> golems(ServerLevel level, Vec3 pos, double radius) {
        return level.getEntities(WarpstoneMobs.stoneGolem().orElseThrow(), new AABB(pos, pos).inflate(radius), mob -> true);
    }

    private static String variant(Entity golem) {
        return golem.saveWithoutId(new CompoundTag()).getString("Variant");
    }

    @GameTest(template = "empty")
    public static void golemReplacesNaturalZombie(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Vec3 base = helper.absoluteVec(new Vec3(8, 2, 8));
        for (MobSpawnType reason : new MobSpawnType[] {MobSpawnType.NATURAL, MobSpawnType.CHUNK_GENERATION}) {
            for (int y : new int[] {20, -20}) {
                Vec3 pos = new Vec3(base.x, y, base.z);
                for (int i = 0; i < 40; i++) {
                    Mob zombie = spawn(level, EntityType.ZOMBIE, pos, reason);
                    helper.assertFalse(zombie.isAddedToLevel(), "zombie was added for " + reason);
                }
                List<? extends Mob> golems = golems(level, pos, 2);
                helper.assertValueEqual(golems.size(), 40, "golems for " + reason);
                String expected = y < 0 ? "deepslate" : "stone";
                helper.assertTrue(golems.stream().allMatch(g -> variant(g).equals(expected)), "wrong variant at y " + y);
                helper.assertTrue(golems.stream().noneMatch(g -> g.isBaby() || g.isPassenger()), "baby or jockey golem");
                golems.forEach(Entity::discard);
                helper.assertTrue(near(level, net.minecraft.world.entity.animal.Chicken.class, pos, 6).isEmpty(), "chicken leaked");
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void golemLeavesOtherZombiesAlone(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Vec3 pos = helper.absoluteVec(new Vec3(8, 2, 8));
        for (MobSpawnType reason : new MobSpawnType[] {MobSpawnType.EVENT, MobSpawnType.SPAWN_EGG, MobSpawnType.COMMAND,
                MobSpawnType.REINFORCEMENT, MobSpawnType.CONVERSION, MobSpawnType.STRUCTURE}) {
            Mob zombie = spawn(level, EntityType.ZOMBIE, pos, reason);
            helper.assertTrue(zombie.isAddedToLevel(), "zombie removed for " + reason);
            zombie.discard();
        }
        for (EntityType<? extends Mob> type : List.of(EntityType.SKELETON, EntityType.STRAY, EntityType.ZOMBIE_VILLAGER)) {
            Mob mob = spawn(level, type, pos, MobSpawnType.NATURAL);
            helper.assertTrue(mob.isAddedToLevel(), "natural " + type + " removed");
            mob.discard();
        }
        ServerLevel nether = level.getServer().getLevel(Level.NETHER);
        nether.getChunk(0, 0);
        Mob netherZombie = spawn(nether, EntityType.ZOMBIE, new Vec3(8, 70, 8), MobSpawnType.NATURAL);
        helper.assertFalse(netherZombie.isSpawnCancelled(), "nether zombie replaced");
        netherZombie.discard();
        helper.assertTrue(golems(level, pos, 6).isEmpty(), "a golem appeared");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void golemAbandonedVillageSpiders(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 2, 8));
        BoundingBox box = BoundingBox.fromCorners(pos.offset(-6, -1, -6), pos.offset(6, 8, 6));
        List<EntityType<?>> before = spawnTypes(level, pos);
        helper.assertTrue(before.contains(EntityType.ZOMBIE) && !before.contains(EntityType.CAVE_SPIDER), "odd biome list " + before);

        Runnable remove = village(level, "village/plains/town_centers/plains_fountain_01", box);
        List<EntityType<?>> living = spawnTypes(level, pos);
        remove.run();
        remove = village(level, "village/plains/zombie/town_centers/plains_fountain_01", box);
        List<EntityType<?>> abandoned = spawnTypes(level, pos), above = spawnTypes(level, pos.above(30));
        remove.run();

        helper.assertValueEqual(living, before, "spawns in a living village");
        helper.assertValueEqual(above, before, "spawns above the village");
        helper.assertFalse(abandoned.contains(EntityType.ZOMBIE), "zombies in an abandoned village");
        helper.assertTrue(abandoned.contains(EntityType.ZOMBIE_VILLAGER), "zombie villagers are gone");
        helper.assertTrue(abandoned.contains(EntityType.SPIDER) && abandoned.contains(EntityType.CAVE_SPIDER), "no spiders: " + abandoned);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void golemMatchesTheMobItReplaces(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Vec3 base = helper.absoluteVec(new Vec3(8, 2, 8));
        var expected = java.util.Map.of(EntityType.HUSK, "sandstone",
                EntityType.BOGGED, "tuff", EntityType.DROWNED, "prismarine");
        expected.forEach((type, variant) -> {
            for (int y : new int[] {40, -30}) {
                Vec3 pos = new Vec3(base.x, y, base.z);
                helper.assertFalse(spawn(level, type, pos, MobSpawnType.NATURAL).isAddedToLevel(), type + " was added");
                List<? extends Mob> golems = golems(level, pos, 2);
                helper.assertValueEqual(golems.size(), 1, "golems for " + type);
                helper.assertValueEqual(variant(golems.getFirst()), variant, "variant for " + type);
                golems.forEach(Entity::discard);
            }
        });
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void golemOceanRuins(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var source = level.getChunkSource();
        ChunkPos at = new ChunkPos(700, 700);
        ChunkPos.rangeClosed(at, 3).forEach(c -> level.getChunk(c.x, c.z));
        java.util.List<Entity> placed = new java.util.ArrayList<>();
        java.util.function.Consumer<net.neoforged.neoforge.event.entity.EntityJoinLevelEvent> listener = event -> {
            if (event.getEntity().chunkPosition().getChessboardDistance(at) < 8) placed.add(event.getEntity());
        };
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                net.neoforged.neoforge.event.entity.EntityJoinLevelEvent.class, listener);
        try {
            Structure ruin = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getOrThrow(BuiltinStructures.OCEAN_RUIN_COLD);
            for (long seed = 0; seed < 40; seed++) {
                StructureStart start = ruin.generate(level.registryAccess(), source.getGenerator(), source.getGenerator().getBiomeSource(),
                        source.randomState(), level.getStructureManager(), seed, at, 0, level, biome -> true);
                if (!start.isValid()) continue;
                ChunkPos.rangeClosed(at, 3).forEach(c -> start.placeInChunk(level, level.structureManager(), source.getGenerator(),
                        level.getRandom(), new BoundingBox(c.getMinBlockX(), -64, c.getMinBlockZ(), c.getMaxBlockX(), 319, c.getMaxBlockZ()), c));
            }
        } finally {
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(listener);
        }
        long golems = placed.stream().filter(e -> WarpstoneMobs.isStoneGolem(e) && variant(e).equals("prismarine")).count();
        long drowned = placed.stream().filter(e -> e.getType() == EntityType.DROWNED).count();
        placed.forEach(Entity::discard);
        helper.assertTrue(golems > 0 && drowned == 0, golems + " golems and " + drowned + " drowned");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void golemTellsAbandonedVillagesApart(GameTestHelper helper) {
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

    private static Mob spawnFromSpawner(ServerLevel level, SpawnerBlockEntity spawner, Vec3 pos) {
        Mob zombie = EntityType.ZOMBIE.create(level);
        zombie.moveTo(pos.x, pos.y, pos.z, 0, 0);
        EventHooks.finalizeMobSpawnSpawner(zombie, level, level.getCurrentDifficultyAt(zombie.blockPosition()),
                MobSpawnType.SPAWNER, null, spawner.getSpawner(), true);
        level.addFreshEntity(zombie);
        return zombie;
    }

    @GameTest(template = "empty")
    public static void golemReplacesPlainSpawnerOnly(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos rel = new BlockPos(8, 2, 8);
        helper.setBlock(rel, Blocks.SPAWNER);
        SpawnerBlockEntity spawner = helper.getBlockEntity(rel);
        spawner.setEntityId(EntityType.ZOMBIE, level.getRandom());
        Vec3 pos = helper.absoluteVec(new Vec3(10, 2, 8));
        for (int i = 0; i < 10; i++) {
            helper.assertFalse(spawnFromSpawner(level, spawner, pos).isAddedToLevel(), "plain spawner zombie added");
        }
        List<? extends Mob> golems = golems(level, pos, 2);
        helper.assertValueEqual(golems.size(), 6, "golems capped at MaxNearbyEntities");
        golems.forEach(Entity::discard);

        CompoundTag tag = spawner.saveWithoutMetadata(level.registryAccess());
        tag.getCompound("SpawnData").getCompound("entity").putBoolean("IsBaby", true);
        tag.remove("SpawnPotentials");
        spawner.loadWithComponents(tag, level.registryAccess());
        Mob custom = spawnFromSpawner(level, spawner, pos);
        helper.assertTrue(custom.isAddedToLevel(), "custom spawner zombie was replaced");
        custom.discard();
        helper.setBlock(rel, Blocks.AIR);
        helper.succeed();
    }
}
