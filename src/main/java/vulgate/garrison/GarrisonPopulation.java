package vulgate.garrison;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

public final class GarrisonPopulation {
    private static final String HOME_TAG = "vulgateGarrisonHome";
    private static final int SPAWN_TRIES = 24;

    private final Map<String, List<Long>> closed = new HashMap<>();
    private static final Map<ServerLevel, GarrisonPopulation> LEVELS = new WeakHashMap<>();

    static void levelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % GarrisonConfig.interval() != 0) return;
        if (!GarrisonConfig.managerEnabled() || level.getDifficulty() == Difficulty.PEACEFUL
                || !level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)) return;
        List<Player> players = new ArrayList<>(level.players());
        players.removeIf(Player::isSpectator);
        if (!players.isEmpty()) of(level).check(level, players, GarrisonConfig.settings());
    }

    public static GarrisonPopulation of(ServerLevel level) {
        return LEVELS.computeIfAbsent(level, l -> new GarrisonPopulation());
    }

    static void levelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) LEVELS.remove(level);
    }

    static void death(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof Mob mob) || !(mob.level() instanceof ServerLevel level)
                || !GarrisonMob.isGarrisonType(mob)) return;
        GarrisonPieces.Room room = GarrisonPieces.roomAt(level, mob.blockPosition());
        String home = mob.getPersistentData().getString(HOME_TAG);
        if (!home.isEmpty()) {
            int target = mob.getPersistentData().getInt(HOME_TAG + "Target");
            of(level).close(home, target, level.getGameTime(), level.random, GarrisonConfig.settings());
        } else if (room != null) {
            GarrisonConfig.Settings settings = GarrisonConfig.settings();
            of(level).close(room.key(), room.zone().target(settings), level.getGameTime(), level.random, settings);
        }
    }

    public void close(String room, int target, long now, RandomSource random, GarrisonConfig.Settings settings) {
        if (target <= 0) return;
        List<Long> times = closed.computeIfAbsent(room, k -> new ArrayList<>());
        times.removeIf(t -> t <= now);
        if (times.size() >= target) return;
        long from = times.isEmpty() ? now : times.get(times.size() - 1);
        int refill = Mth.nextInt(random, settings.refillMinTicks(), Math.max(settings.refillMinTicks(), settings.refillMaxTicks()));
        times.add(from + refill / target);
    }

    public int openPlaces(String room, int target, long now) {
        List<Long> times = closed.get(room);
        if (times == null) return target;
        times.removeIf(t -> t <= now);
        return target - times.size();
    }

    public List<Mob> check(ServerLevel level, List<? extends Player> players, GarrisonConfig.Settings settings) {
        List<Mob> spawned = new ArrayList<>();
        List<GarrisonPieces.Room> rooms = roomsNear(level, players, settings);
        if (rooms.isEmpty()) return spawned;

        BoundingBox all = BoundingBox.encapsulatingBoxes(rooms.stream().map(GarrisonPieces.Room::box).toList()).orElseThrow();
        List<Mob> mobs = level.getEntitiesOfClass(Mob.class, AABB.of(all).inflate(8),
                m -> m.isAlive() && GarrisonMob.isGarrisonType(m));
        Map<String, List<Mob>> residents = new HashMap<>();
        for (Mob mob : mobs) {
            String home = mob.getPersistentData().getString(HOME_TAG);
            if (home.isEmpty()) {
                for (GarrisonPieces.Room room : rooms) {
                    if (room.box().isInside(mob.blockPosition())) {
                        home = room.key();
                        break;
                    }
                }
            }
            if (!home.isEmpty()) residents.computeIfAbsent(home, k -> new ArrayList<>()).add(mob);
        }

        int total = residents.values().stream().mapToInt(List::size).sum();
        for (GarrisonPieces.Room room : rooms) {
            if (total >= settings.maxMobs() || spawned.size() >= settings.perCheck()) break;
            List<Mob> here = residents.getOrDefault(room.key(), List.of());
            if (here.size() >= openPlaces(room.key(), room.zone().target(settings), level.getGameTime())) continue;
            GarrisonMob kind = pick(room.zone(), here, level.random);
            if (kind == null) continue;
            Mob mob = trySpawn(level, room, kind, players, settings);
            if (mob != null) {
                spawned.add(mob);
                total++;
            }
        }
        return spawned;
    }

    private static List<GarrisonPieces.Room> roomsNear(ServerLevel level, List<? extends Player> players,
                                                       GarrisonConfig.Settings settings) {
        Structure chamber = GarrisonPieces.chamber(level);
        if (chamber == null) return List.of();
        LongSet origins = new LongOpenHashSet();
        int radius = SectionPos.blockToSectionCoord(settings.range()) + 1;
        for (Player player : players) {
            ChunkPos centre = player.chunkPosition();
            for (int x = centre.x - radius; x <= centre.x + radius; x++) {
                for (int z = centre.z - radius; z <= centre.z + radius; z++) {
                    ChunkAccess chunk = level.getChunkSource().getChunk(x, z, ChunkStatus.FULL, false);
                    if (chunk != null) origins.addAll(chunk.getReferencesForStructure(chamber));
                }
            }
        }
        record Near(GarrisonPieces.Room room, double distance) {}
        List<Near> near = new ArrayList<>();
        for (long origin : origins) {
            ChunkAccess chunk = level.getChunkSource()
                    .getChunk(ChunkPos.getX(origin), ChunkPos.getZ(origin), ChunkStatus.STRUCTURE_STARTS, false);
            StructureStart start = chunk == null ? null : chunk.getStartForStructure(chamber);
            if (start == null || !start.isValid()) continue;
            for (StructurePiece piece : start.getPieces()) {
                double distance = Double.MAX_VALUE;
                AABB box = AABB.of(piece.getBoundingBox());
                for (Player player : players) distance = Math.min(distance, box.distanceToSqr(player.position()));
                if (distance > (double) settings.range() * settings.range()) continue;
                GarrisonPieces.Room room = GarrisonPieces.room(piece);
                if (room != null && room.zone().target(settings) > 0) near.add(new Near(room, distance));
            }
        }
        near.sort(Comparator.comparingDouble(Near::distance));
        return near.stream().map(Near::room).toList();
    }

    @Nullable
    private static GarrisonMob pick(GarrisonZones.Zone zone, List<Mob> here, RandomSource random) {
        List<GarrisonZones.Entry> allowed = zone.entries.stream()
                .filter(e -> here.stream().filter(e.mob()::matches).count() < e.limit()).toList();
        int total = allowed.stream().mapToInt(GarrisonZones.Entry::weight).sum();
        if (total <= 0) return null;
        int roll = random.nextInt(total);
        for (GarrisonZones.Entry entry : allowed) {
            roll -= entry.weight();
            if (roll < 0) return entry.mob();
        }
        return null;
    }

    @Nullable
    private static Mob trySpawn(ServerLevel level, GarrisonPieces.Room room, GarrisonMob kind, List<? extends Player> players,
                                GarrisonConfig.Settings settings) {
        BoundingBox box = room.box();
        RandomSource random = level.random;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < SPAWN_TRIES; i++) {
            pos.set(Mth.nextInt(random, box.minX(), box.maxX()), Mth.nextInt(random, box.minY(), box.maxY()),
                    Mth.nextInt(random, box.minZ(), box.maxZ()));
            if (!level.isPositionEntityTicking(pos)) continue;
            while (pos.getY() > box.minY() && level.getBlockState(pos.below()).isAir()) pos.move(0, -1, 0);
            if (!canSpawnAt(level, pos, kind.type(), players, settings)) continue;

            Mob mob = kind.create(level);
            if (mob == null) return null;
            mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, random.nextFloat() * 360, 0);
            if (!mob.checkSpawnObstruction(level)) continue;
            EventHooks.finalizeMobSpawn(mob, level, level.getCurrentDifficultyAt(pos), MobSpawnType.EVENT, null);
            if (kind == GarrisonMob.GARRISON_SKELETON) GarrisonMob.equipGarrison(mob, random);
            mob.getPersistentData().putString(HOME_TAG, room.key());
            mob.getPersistentData().putInt(HOME_TAG + "Target", room.zone().target(settings));
            return level.addFreshEntity(mob) ? mob : null;
        }
        return null;
    }

    public static boolean canSpawnAt(ServerLevel level, BlockPos pos, EntityType<?> type, List<? extends Player> players,
                                     GarrisonConfig.Settings settings) {
        Vec3 feet = Vec3.atBottomCenterOf(pos);
        AABB body = type.getSpawnAABB(feet.x, feet.y, feet.z);
        if (!SpawnPlacements.isSpawnPositionOk(type, level, pos) || level.getMaxLocalRawBrightness(pos) > settings.maxLight()
                || !level.noCollision(body) || level.containsAnyLiquid(body)) return false;
        boolean close = false;
        for (Player player : players) {
            double distance = player.position().distanceToSqr(feet);
            if (distance < (double) settings.minDistance() * settings.minDistance()) return false;
            close |= distance <= (double) settings.range() * settings.range();
        }
        if (!close) return false;
        for (Player player : players) {
            if (player.position().distanceToSqr(feet) > 128 * 128) continue;
            if (sees(level, player, feet.add(0, 0.2, 0)) || sees(level, player, feet.add(0, body.getYsize() * 0.85, 0))) return false;
        }
        return true;
    }

    private static boolean sees(ServerLevel level, Player player, Vec3 point) {
        Vec3 eye = player.getEyePosition();
        if (!level.hasChunksAt(BlockPos.containing(eye), BlockPos.containing(point))) return true;
        return level.clip(new ClipContext(eye, point, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player)).getType()
                == HitResult.Type.MISS;
    }
}
