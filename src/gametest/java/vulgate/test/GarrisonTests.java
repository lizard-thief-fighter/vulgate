package vulgate.test;

import com.farcr.nomansland.common.block.pots.PotBlock;
import com.farcr.nomansland.common.blockentity.PotBlockEntity;
import com.farcr.nomansland.common.block.pots.PotModifier;
import com.farcr.nomansland.common.entity.living_pot.LivingPot;
import vulgate.garrison.GarrisonConfig;
import vulgate.garrison.GarrisonMob;
import vulgate.garrison.GarrisonPopulation;
import vulgate.garrison.GarrisonZones;
import com.mojang.authlib.GameProfile;
import vulgate.WarpstoneMobs;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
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
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("vulgate")
@PrefixGameTestTemplate(false)
public final class GarrisonTests {
    private static final String CHAMBER = "minecraft:trial_chambers/";
    private static final GarrisonConfig.Settings SETTINGS = new GarrisonConfig.Settings(96, 4, 1, 3, 24, 4, 6000, 12000, 7);

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void garrisonBreezePlacement(GameTestHelper helper) {
        room(helper);
        helper.runAfterDelay(40, () -> {
            ServerLevel level = helper.getLevel();
            BlockPos dark = helper.absolutePos(new BlockPos(10, 2, 7));
            BlockPos lit = helper.absolutePos(new BlockPos(2, 2, 7));
            helper.setBlock(new BlockPos(2, 2, 8), Blocks.TORCH);
            helper.assertTrue(rules(level, dark, MobSpawnType.NATURAL), "breeze must spawn in a dark room");
            helper.assertTrue(SpawnPlacements.isSpawnPositionOk(EntityType.BREEZE, level, dark), "floor is a valid position");
            helper.assertFalse(SpawnPlacements.isSpawnPositionOk(EntityType.BREEZE, level, dark.above()), "not in mid air");
            helper.runAfterDelay(20, () -> {
                helper.assertFalse(rules(level, lit, MobSpawnType.NATURAL), "no natural breeze in bright light");
                helper.assertTrue(rules(level, lit, MobSpawnType.TRIAL_SPAWNER), "trial spawners must ignore light");
                helper.succeed();
            });
        });
    }

    private static boolean rules(ServerLevel level, BlockPos pos, MobSpawnType reason) {
        return SpawnPlacements.checkSpawnRules(EntityType.BREEZE, level, reason, pos, level.random);
    }

    @GameTest(template = "empty")
    public static void garrisonPieceLists(GameTestHelper helper) {
        expect(helper, CHAMBER + "chamber/pedestal", "great_rooms");
        expect(helper, CHAMBER + "chamber/assembly", "great_rooms");
        expect(helper, CHAMBER + "chamber/assembly/cover_1", "great_room_parts");
        expect(helper, CHAMBER + "chamber/chamber_1", "deep_rooms");
        expect(helper, CHAMBER + "chamber/addon/c1_breeze", "deep_parts");
        expect(helper, CHAMBER + "corridor/straight_3", "corridors");
        expect(helper, CHAMBER + "corridor/addon/wall", "corridor_parts");
        expect(helper, CHAMBER + "hallway/straight", "hallways");
        expect(helper, CHAMBER + "hallway/rubble", "hallway_parts");
        expect(helper, CHAMBER + "intersection/intersection_2", "intersections");
        expect(helper, "nomansland:alchemist_ruins/rooms/small/pool_1", "alchemist_rooms");
        expect(helper, "vulgate:chamber/alchemist_passage", "hallways");
        helper.assertTrue(GarrisonZones.forTemplate(ResourceLocation.parse(CHAMBER + "reward/vault")) == null, "unlisted piece");

        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 2, 8));
        check(helper, "corridor/straight_1", pos, List.of(EntityType.SKELETON, EntityType.SILVERFISH));
        check(helper, "chamber/chamber_1", pos, List.of(EntityType.BREEZE, EntityType.SKELETON));
        check(helper, "intersection/intersection_1", pos, List.of(golem(), EntityType.SKELETON));
        check(helper, "reward/vault", pos, List.of());
        helper.succeed();
    }

    private static EntityType<?> golem() {
        return GarrisonMob.TUFF_GOLEM.type();
    }

    private static void expect(GameTestHelper helper, String template, String zone) {
        GarrisonZones.Zone found = GarrisonZones.forTemplate(ResourceLocation.parse(template));
        helper.assertTrue(found != null && found.name.equals(zone), template + " should be in " + zone);
    }

    private static void check(GameTestHelper helper, String piece, BlockPos pos, List<EntityType<?>> expected) {
        Runnable remove = chamber(helper, CHAMBER + piece, new BoundingBox(pos).inflatedBy(1));
        List<EntityType<?>> types = naturalTypes(helper.getLevel(), pos);
        remove.run();
        helper.assertTrue(types.size() == expected.size() && types.containsAll(expected), piece + " spawns " + types);
    }

    private static List<EntityType<?>> naturalTypes(ServerLevel level, BlockPos pos) {
        var list = level.getChunkSource().getGenerator()
                .getMobsAt(level.getBiome(pos), level.structureManager(), MobCategory.MONSTER, pos);
        return EventHooks.getPotentialSpawns(level, MobCategory.MONSTER, pos, list).unwrap().stream()
                .map(data -> data.type).collect(Collectors.toList());
    }

    @GameTest(template = "empty")
    public static void garrisonSkeletonGear(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(new BlockPos(8, 2, 8));
        Runnable remove = chamber(helper, CHAMBER + "chamber/chamber_1", new BoundingBox(pos).inflatedBy(1));
        for (int i = 0; i < 8; i++) {
            Skeleton skeleton = natural(helper, EntityType.SKELETON.create(helper.getLevel()), pos);
            var weapon = skeleton.getMainHandItem();
            helper.assertTrue(weapon.is(Items.IRON_SWORD) || weapon.is(Items.STONE_SWORD), "sword, got " + weapon);
            int pieces = 0;
            for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                var armor = skeleton.getItemBySlot(slot);
                if (armor.isEmpty()) continue;
                pieces++;
                helper.assertTrue(BuiltInRegistries.ITEM.getKey(armor.getItem()).getPath().startsWith("chainmail_"), "chainmail only");
                helper.assertTrue(armor.getDamageValue() > 0, "armor is worn");
            }
            helper.assertTrue(pieces > 0, "at least one armor piece");
            skeleton.discard();
        }
        remove.run();

        remove = chamber(helper, CHAMBER + "corridor/straight_1", new BoundingBox(pos).inflatedBy(1));
        Skeleton archer = natural(helper, EntityType.SKELETON.create(helper.getLevel()), pos);
        helper.assertTrue(archer.getMainHandItem().is(Items.BOW), "passage skeletons keep their bow");
        archer.discard();
        remove.run();

        remove = chamber(helper, CHAMBER + "hallway/straight", new BoundingBox(pos).inflatedBy(1));
        Mob golem = natural(helper, WarpstoneMobs.createGolem(helper.getLevel(), WarpstoneMobs.stoneGolem().orElseThrow(), "stone"), pos);
        helper.assertTrue(golem.saveWithoutId(new net.minecraft.nbt.CompoundTag()).getString("Variant").equals("tuff"), "natural golems in a chamber are tuff");
        golem.discard();
        remove.run();
        helper.succeed();
    }

    private static <T extends Mob> T natural(GameTestHelper helper, T mob, BlockPos pos) {
        ServerLevel level = helper.getLevel();
        mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        EventHooks.finalizeMobSpawn(mob, level, level.getCurrentDifficultyAt(pos), MobSpawnType.NATURAL, null);
        level.addFreshEntity(mob);
        return mob;
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void garrisonPopulation(GameTestHelper helper) {
        room(helper);
        helper.runAfterDelay(40, () -> {
            ServerLevel level = helper.getLevel();
            BoundingBox box = BoundingBox.fromCorners(helper.absolutePos(new BlockPos(7, 2, 2)),
                    helper.absolutePos(new BlockPos(13, 5, 13)));
            Player player = player(helper, new BlockPos(2, 2, 7));
            BlockPos inside = helper.absolutePos(new BlockPos(10, 2, 7));
            helper.assertTrue(GarrisonPopulation.canSpawnAt(level, inside, EntityType.SKELETON, List.of(player), SETTINGS),
                    "hidden dark spot");
            var far = new GarrisonConfig.Settings(96, 24, 1, 3, 24, 4, 6000, 12000, 7);
            helper.assertFalse(GarrisonPopulation.canSpawnAt(level, inside, EntityType.SKELETON, List.of(player), far),
                    "too close to a player");
            var watcher = player(helper, new BlockPos(7, 2, 13));
            helper.assertFalse(GarrisonPopulation.canSpawnAt(level, inside, EntityType.SKELETON, List.of(player, watcher), SETTINGS),
                    "in sight of a second player");

            Runnable remove = chamber(helper, CHAMBER + "chamber/assembly", box);
            var population = GarrisonPopulation.of(level);
            var capped = new GarrisonConfig.Settings(96, 4, 1, 3, 2, 4, 6000, 12000, 7);
            helper.assertTrue(new GarrisonPopulation().check(level, List.of(player), far).isEmpty(), "nothing within 24 blocks");

            int count = 0;
            List<Mob> first = population.check(level, List.of(player), capped);
            helper.assertTrue(first.size() == 1, "one mob per room and check, got " + first.size());
            count += first.size();
            for (int i = 0; i < 6; i++) count += population.check(level, List.of(player), capped).size();
            helper.assertTrue(count == 2, "cap of two, got " + count);
            for (int i = 0; i < 6; i++) count += population.check(level, List.of(player), SETTINGS).size();
            helper.assertTrue(count == 3, "large room holds three, got " + count);

            List<Mob> mobs = level.getEntitiesOfClass(Mob.class, AABB.of(box));
            helper.assertTrue(mobs.size() == 3, "three mobs in the room, got " + mobs.size());
            first.get(0).kill();
            helper.assertTrue(population.check(level, List.of(player), SETTINGS).isEmpty(), "no instant refill after a death");

            mobs.stream().filter(Mob::isAlive).findFirst().orElseThrow().discard();
            helper.assertTrue(population.check(level, List.of(player), SETTINGS).size() == 1, "despawned mob is replaced");

            String key = "test-room";
            long now = 1000;
            var cooled = new GarrisonPopulation();
            for (int i = 0; i < 3; i++) cooled.close(key, 3, now, level.random, SETTINGS);
            helper.assertTrue(cooled.openPlaces(key, 3, now + 1999) == 0, "cleared room stays empty at first");
            helper.assertTrue(cooled.openPlaces(key, 3, now + 5999) < 3, "and is not full before five minutes");
            helper.assertTrue(cooled.openPlaces(key, 3, now + 12000) == 3, "and full again after ten");

            level.getEntitiesOfClass(Mob.class, AABB.of(box)).forEach(Mob::discard);
            remove.run();
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void garrisonPotAnger(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "garrison-test"));
        player.getAbilities().invulnerable = false;
        level.players().add(player);
        try {
            BlockPos near = helper.absolutePos(new BlockPos(4, 2, 8));
            player.moveTo(near.getX() + 0.5, near.getY(), near.getZ() + 0.5);
            Mob breeze = EntityType.BREEZE.create(level);
            BlockPos at = new BlockPos(9, 2, 8);

            LivingPot outside = wake(helper, at, pot -> pot.wakeUp(breeze));
            helper.assertTrue(outside.getPersistentAngerTarget() == null, "outside a chamber a pot stays neutral");
            outside.discard();

            Runnable remove = chamber(helper, CHAMBER + "chamber/chamber_1", new BoundingBox(helper.absolutePos(at)).inflatedBy(1));
            LivingPot blown = wake(helper, at, pot -> pot.wakeUp(breeze));
            helper.assertTrue(player.getUUID().equals(blown.getPersistentAngerTarget()), "breeze wakes an angry pot");
            blown.discard();

            Mob zombie = EntityType.ZOMBIE.create(level);
            LivingPot stepped = wake(helper, at, pot -> pot.getBlockState().getBlock()
                    .stepOn(level, pot.getBlockPos(), pot.getBlockState(), zombie));
            helper.assertTrue(player.getUUID().equals(stepped.getPersistentAngerTarget()), "a mob's step wakes an angry pot");
            stepped.discard();

            LivingPot rung = wake(helper, at, pot -> pot.wakeUp(null));
            helper.assertTrue(rung.getPersistentAngerTarget() == null, "no mob, no anger");
            rung.discard();

            BlockPos far = helper.absolutePos(new BlockPos(9, 2, 8)).offset(13, 0, 0);
            player.moveTo(far.getX() + 0.5, far.getY(), far.getZ() + 0.5);
            LivingPot lonely = wake(helper, at, pot -> pot.wakeUp(breeze));
            helper.assertTrue(lonely.getPersistentAngerTarget() == null, "nobody within twelve blocks");
            lonely.discard();
            remove.run();
        } finally {
            level.players().remove(player);
        }
        helper.succeed();
    }

    private static LivingPot wake(GameTestHelper helper, BlockPos relative, java.util.function.Consumer<PotBlockEntity> how) {
        PotBlock block = BuiltInRegistries.BLOCK.stream()
                .filter(b -> b instanceof PotBlock && b.getClass() == PotBlock.class).map(b -> (PotBlock) b).findFirst().orElseThrow();
        helper.setBlock(relative, block);
        PotBlockEntity pot = helper.getBlockEntity(relative);
        pot.addModifier(PotModifier.ALIVE);
        how.accept(pot);
        List<LivingPot> woken = helper.getLevel()
                .getEntitiesOfClass(LivingPot.class, new AABB(helper.absolutePos(relative)).inflate(0.5));
        helper.assertTrue(woken.size() == 1, "one living pot, got " + woken.size());
        return woken.get(0);
    }

    private static void room(GameTestHelper helper) {
        for (int x = 6; x <= 14; x++) {
            for (int z = 1; z <= 14; z++) {
                for (int y = 2; y <= 6; y++) {
                    if (x == 6 || x == 14 || z == 1 || z == 14 || y == 6) helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
                }
            }
        }
    }

    private static Player player(GameTestHelper helper, BlockPos relative) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockPos pos = helper.absolutePos(relative);
        player.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        return player;
    }

    private static Runnable chamber(GameTestHelper helper, String template, BoundingBox box) {
        ServerLevel level = helper.getLevel();
        Structure structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getOrThrow(BuiltinStructures.TRIAL_CHAMBERS);
        StructurePoolElement element = StructurePoolElement.single(template).apply(StructureTemplatePool.Projection.RIGID);
        var piece = new PoolElementStructurePiece(level.getStructureManager(), element, new BlockPos(box.minX(), box.minY(), box.minZ()),
                1, Rotation.NONE, box, LiquidSettings.IGNORE_WATERLOGGING);
        ChunkPos origin = new ChunkPos(box.getCenter());
        level.getChunk(origin.x, origin.z)
                .setStartForStructure(structure, new StructureStart(structure, origin, 0, new PiecesContainer(List.of(piece))));
        ChunkPos.rangeClosed(new ChunkPos(box.minX() >> 4, box.minZ() >> 4), new ChunkPos(box.maxX() >> 4, box.maxZ() >> 4))
                .forEach(c -> level.getChunk(c.x, c.z).addReferenceForStructure(structure, origin.toLong()));
        return () -> level.getChunk(origin.x, origin.z).setStartForStructure(structure, StructureStart.INVALID_START);
    }
}
