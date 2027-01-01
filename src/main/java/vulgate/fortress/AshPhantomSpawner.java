package vulgate.fortress;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import vulgate.WarpstoneMobs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.CustomSpawner;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.level.ModifyCustomSpawnersEvent;

public final class AshPhantomSpawner implements CustomSpawner {
    private AshPhantomSpawner() {}

    public static final int CAP = 4;
    private static final int RANGE = 64;
    private static final int INTERVAL = 100;
    private static final int COOLDOWN = 1200;
    private final Map<UUID, Long> lastSpawn = new HashMap<>();

    static void onCustomSpawners(ModifyCustomSpawnersEvent event) {
        event.addCustomSpawner(new AshPhantomSpawner());
    }

    @Override
    public int tick(ServerLevel level, boolean enemies, boolean friendlies) {
        if (!enemies || level.getGameTime() % INTERVAL != 0 || WarpstoneMobs.ashPhantom().isEmpty()) return 0;
        long now = level.getGameTime();
        int total = 0;
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator() || player.isCreative()) continue;
            Long last = lastSpawn.get(player.getUUID());
            if (last != null && now >= last && now - last < COOLDOWN) continue;
            if (isRoofed(player) || !nearFortress(level, player.blockPosition())) continue;
            int spawned = spawnAround(level, player, level.getRandom());
            if (spawned > 0) lastSpawn.put(player.getUUID(), now);
            total += spawned;
        }
        return total;
    }

    private static boolean isRoofed(Player player) {
        BlockPos head = BlockPos.containing(player.getEyePosition());
        for (int i = 1; i <= 16; i++) {
            if (player.level().getBlockState(head.above(i)).blocksMotion()) return true;
        }
        return false;
    }

    public static boolean nearFortress(ServerLevel level, BlockPos pos) {
        Structure fortress = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(BuiltinStructures.FORTRESS);
        if (fortress == null) return false;
        ChunkPos center = new ChunkPos(pos);
        int radius = RANGE >> 4;
        java.util.Set<StructureStart> seen = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        for (int x = center.x - radius; x <= center.x + radius; x++) {
            for (int z = center.z - radius; z <= center.z + radius; z++) {
                if (!level.hasChunk(x, z)) continue;
                for (StructureStart start : level.structureManager().startsForStructure(new ChunkPos(x, z), s -> s == fortress)) {
                    if (!seen.add(start) || distanceSq(start.getBoundingBox(), pos) > RANGE * RANGE) continue;
                    for (StructurePiece piece : start.getPieces()) {
                        if (distanceSq(piece.getBoundingBox(), pos) <= RANGE * RANGE) return true;
                    }
                }
            }
        }
        return false;
    }

    private static double distanceSq(BoundingBox box, BlockPos pos) {
        double x = pos.getX() - Mth.clamp(pos.getX(), box.minX(), box.maxX());
        double y = pos.getY() - Mth.clamp(pos.getY(), box.minY(), box.maxY());
        double z = pos.getZ() - Mth.clamp(pos.getZ(), box.minZ(), box.maxZ());
        return x * x + y * y + z * z;
    }

    public static int spawnAround(ServerLevel level, Player player, RandomSource random) {
        EntityType<? extends Mob> type = WarpstoneMobs.ashPhantom().orElse(null);
        if (type == null) return 0;
        int present = level.getEntities(type, player.getBoundingBox().inflate(80.0), mob -> true).size();
        int wanted = Math.min(1 + random.nextInt(3), CAP - present);
        int spawned = 0;
        for (int attempt = 0; attempt < 30 && spawned < wanted; attempt++) {
            float angle = random.nextFloat() * Mth.TWO_PI;
            double distance = 10 + random.nextInt(15);
            Vec3 at = player.position().add(Mth.cos(angle) * distance, 4 + random.nextInt(9), Mth.sin(angle) * distance);
            BlockPos pos = BlockPos.containing(at);
            AABB box = type.getSpawnAABB(at.x, at.y, at.z);
            if (!level.isLoaded(pos) || !level.noCollision(box) || level.containsAnyLiquid(box)) continue;
            if (FortressFronts.at(level, pos) != null) continue;
            if (level.clip(new ClipContext(player.getEyePosition(), at, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player))
                    .getType() != HitResult.Type.MISS) continue;
            Mob phantom = type.create(level);
            if (phantom == null) break;
            phantom.moveTo(at.x, at.y, at.z, random.nextFloat() * 360.0F, 0.0F);
            EventHooks.finalizeMobSpawn(phantom, level, level.getCurrentDifficultyAt(pos), MobSpawnType.NATURAL, null);
            level.addFreshEntity(phantom);
            spawned++;
        }
        return spawned;
    }
}
