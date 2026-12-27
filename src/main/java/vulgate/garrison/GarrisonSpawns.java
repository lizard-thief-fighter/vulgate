package vulgate.garrison;

import vulgate.WarpstoneMobs;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.monster.breeze.Breeze;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

final class GarrisonSpawns {
    private GarrisonSpawns() {}

    private static final String EQUIP_TAG = "vulgateGarrisonEquip";

    static void registerPlacements(RegisterSpawnPlacementsEvent event) {
        event.register(EntityType.BREEZE, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                GarrisonSpawns::breezeRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }

    private static boolean breezeRules(EntityType<Breeze> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos,
                                       RandomSource random) {
        if (MobSpawnType.isSpawner(reason)) return true;
        return level.getDifficulty() != Difficulty.PEACEFUL
                && level.getMaxLocalRawBrightness(pos) < 8
                && Mob.checkMobSpawnRules(type, level, reason, pos, random);
    }

    static void potentialSpawns(LevelEvent.PotentialSpawns event) {
        if (event.getMobCategory() != MobCategory.MONSTER || !(event.getLevel() instanceof ServerLevel level)) return;
        GarrisonPieces.Room room = GarrisonPieces.roomAt(level, event.getPos());
        if (room == null) return;
        for (MobSpawnSettings.SpawnerData data : java.util.List.copyOf(event.getSpawnerDataList())) {
            event.removeSpawnerData(data);
        }
        room.zone().spawners().forEach(event::addSpawnerData);
    }

    static void finalizeSpawn(FinalizeSpawnEvent event) {
        Mob mob = event.getEntity();
        if (event.getSpawnType() != MobSpawnType.NATURAL || !(mob instanceof Skeleton || WarpstoneMobs.isStoneGolem(mob))) return;
        ServerLevel level = event.getLevel().getLevel();
        GarrisonPieces.Room room = GarrisonPieces.roomAt(level, BlockPos.containing(event.getX(), event.getY(), event.getZ()));
        if (room == null) return;
        if (WarpstoneMobs.isStoneGolem(mob)) {
            WarpstoneMobs.setVariant(mob, "tuff");
        } else if (room.zone().rollGarrison(mob.getRandom())) {
            mob.getPersistentData().putBoolean(EQUIP_TAG, true);
        }
    }

    static void joinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof Skeleton skeleton)) return;
        if (skeleton.getPersistentData().getBoolean(EQUIP_TAG)) {
            skeleton.getPersistentData().remove(EQUIP_TAG);
            GarrisonMob.equipGarrison(skeleton, skeleton.getRandom());
        }
    }
}
