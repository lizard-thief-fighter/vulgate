package vulgate.test;

import vulgate.fortress.AshPhantomSpawner;
import vulgate.WarpstoneMobs;
import vulgate.fortress.FortressFronts;
import vulgate.fortress.FortressFronts.Front;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.MobSpawnSettings.SpawnerData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.structures.NetherFortressPieces;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("vulgate")
@PrefixGameTestTemplate(false)
public final class FortressTests {
    private static final List<Block> STRIPPED = List.of(Blocks.SPAWNER, Blocks.TRIAL_SPAWNER, Blocks.VAULT);

    @GameTest(template = "empty")
    public static void fortressStripsSpawnersAndVaults(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var degradation = level.registryAccess().registryOrThrow(Registries.PROCESSOR_LIST)
            .getHolderOrThrow(ResourceKey.create(Registries.PROCESSOR_LIST, ResourceLocation.withDefaultNamespace("nether_fortress_generic_degradation")));
        String[] templates = {"spawner/nether_fortress_trial_spawner_blaze", "spawner/nether_fortress_overhaul_spawner",
            "chest/nether_keep_vault", "inside/nether_fortress_blaze_room1"};
        BlockPos origin = helper.absolutePos(new BlockPos(0, 1, 0));
        BoundingBox area = BoundingBox.fromCorners(origin, origin.offset(15, 10, 15));
        for (String name : templates) {
            ResourceLocation id = ResourceLocation.withDefaultNamespace("nether_fortress/" + name);
            var template = level.getStructureManager().get(id).orElseThrow(() -> new AssertionError("missing " + id));
            helper.assertTrue(STRIPPED.stream().anyMatch(b -> !template.filterBlocks(origin, new StructurePlaceSettings(), b).isEmpty()),
                name + " should contain something to strip");
            BlockPos.betweenClosed(origin, origin.offset(15, 10, 15)).forEach(p -> level.setBlock(p, Blocks.AIR.defaultBlockState(), 2));
            StructurePoolElement.single(id.toString(), degradation).apply(StructureTemplatePool.Projection.RIGID).place(
                level.getStructureManager(), level, level.structureManager(), level.getChunkSource().getGenerator(),
                origin, origin, Rotation.NONE, area, level.getRandom(), LiquidSettings.APPLY_WATERLOGGING, false);
            long left = BlockPos.betweenClosedStream(area).filter(p -> STRIPPED.stream().anyMatch(level.getBlockState(p)::is)).count();
            helper.assertTrue(left == 0, name + " still has " + left + " spawners/vaults");
        }
        BlockPos.betweenClosed(origin, origin.offset(15, 10, 15)).forEach(p -> level.setBlock(p, Blocks.AIR.defaultBlockState(), 2));
        helper.succeed();
    }

    private static Set<EntityType<?>> types(List<SpawnerData> list) {
        return list.stream().map(d -> (EntityType<?>) d.type).collect(Collectors.toSet());
    }

    @GameTest(template = "empty")
    public static void fortressSpawnListsFollowThePiece(GameTestHelper helper) {
        ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
        Structure fortress = nether.registryAccess().registryOrThrow(Registries.STRUCTURE).getOrThrow(BuiltinStructures.FORTRESS);
        ChunkPos at = new ChunkPos(640, 640);
        var source = nether.getChunkSource();
        StructureStart start = fortress.generate(nether.registryAccess(), source.getGenerator(), source.getGenerator().getBiomeSource(),
            source.randomState(), nether.getStructureManager(), nether.getSeed(), at, 0, nether, biome -> true);
        helper.assertTrue(start.isValid(), "fortress did not generate");
        nether.getChunk(at.x, at.z, ChunkStatus.STRUCTURE_STARTS).setStartForStructure(fortress, start);
        List<SpawnerData> original = fortress.spawnOverrides().get(MobCategory.MONSTER).spawns().unwrap();

        Set<Front> seen = EnumSet.noneOf(Front.class);
        for (StructurePiece piece : start.getPieces()) {
            if (seen.contains(FortressFronts.frontOf(piece))) continue;
            BlockPos pos = piece.getBoundingBox().getCenter();
            nether.getChunk(pos.getX() >> 4, pos.getZ() >> 4).addReferenceForStructure(fortress, at.toLong());
            Front front = FortressFronts.at(nether, pos);
            if (front != FortressFronts.frontOf(piece)) continue;
            seen.add(front);
            Set<EntityType<?>> spawns = types(EventHooks.getPotentialSpawns(nether, MobCategory.MONSTER, pos,
                net.minecraft.util.random.WeightedRandomList.create(original)).unwrap());
            var first = EventHooks.getPotentialSpawns(nether, MobCategory.MONSTER, pos,
                net.minecraft.util.random.WeightedRandomList.create(original)).unwrap();
            var second = EventHooks.getPotentialSpawns(nether, MobCategory.MONSTER, pos,
                net.minecraft.util.random.WeightedRandomList.create(original)).unwrap();
            helper.assertTrue(second.containsAll(first), front + " spawn entries change between queries");
            boolean inside = front == Front.INTERIOR;
            helper.assertTrue(spawns.contains(WarpstoneMobs.witheredPiglin().orElseThrow()) == inside, front + " piglins: " + spawns);
            helper.assertTrue(spawns.contains(EntityType.BLAZE) != inside, front + " blazes: " + spawns);
            helper.assertTrue(spawns.contains(EntityType.WITHER_SKELETON), front + " wither skeletons: " + spawns);
            helper.assertTrue(!spawns.contains(EntityType.ZOMBIFIED_PIGLIN), front + " still has zombified piglins");
            helper.assertTrue(AshPhantomSpawner.nearFortress(nether, pos), "should be near the fortress");
        }
        helper.assertTrue(seen.size() == 2, "expected both fronts, saw " + seen);
        helper.assertTrue(!AshPhantomSpawner.nearFortress(nether, new BlockPos(-20000, 60, -20000)), "far away is not near");

        BlockPos away = helper.absolutePos(new BlockPos(2, 2, 2));
        Set<EntityType<?>> untouched = types(EventHooks.getPotentialSpawns(helper.getLevel(), MobCategory.MONSTER, away,
            net.minecraft.util.random.WeightedRandomList.create(original)).unwrap());
        helper.assertTrue(untouched.contains(EntityType.ZOMBIFIED_PIGLIN), "changed spawns outside fortress");

        StructurePiece bridge = new NetherFortressPieces.StartPiece(helper.getLevel().getRandom(), 0, 0);
        StructurePiece castle = new NetherFortressPieces.CastleStalkRoom(1, new BoundingBox(0, 0, 0, 12, 13, 12), Direction.NORTH);
        helper.assertTrue(FortressFronts.frontOf(bridge) == Front.OUTDOOR, "vanilla bridge is outdoor");
        helper.assertTrue(FortressFronts.frontOf(castle) == Front.INTERIOR, "vanilla castle is interior");
        helper.succeed();
    }

    @GameTest(template = "empty", skyAccess = true, batch = "fortress_patrol")
    public static void fortressAshPhantomPatrolCap(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockPos feet = helper.absolutePos(new BlockPos(8, 14, 8));
        player.moveTo(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5);
        int first = AshPhantomSpawner.spawnAround(level, player, level.getRandom());
        helper.assertTrue(first >= 1 && first <= 3, "first wave was " + first);
        int total = first;
        for (int i = 0; i < 8; i++) total += AshPhantomSpawner.spawnAround(level, player, level.getRandom());
        helper.assertTrue(total == AshPhantomSpawner.CAP, "cap not held: " + total);
        level.getEntities(WarpstoneMobs.ashPhantom().orElseThrow(), player.getBoundingBox().inflate(80), mob -> true).forEach(Mob::discard);
        helper.succeed();
    }
}
