package vulgate.golem;

import vulgate.WarpstoneMobs;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;

public final class ZombieReplacement {
    private ZombieReplacement() {}

    public static void onFinalizeSpawn(FinalizeSpawnEvent event) {
        MobSpawnType reason = event.getSpawnType();
        EntityType<?> type = event.getEntity().getType();
        String variant = replacing(type, event.getY());
        EntityType<? extends Mob> golemType = WarpstoneMobs.stoneGolem().orElse(null);
        if (variant == null || golemType == null || event.isSpawnCancelled()) return;
        if (reason != MobSpawnType.NATURAL && reason != MobSpawnType.CHUNK_GENERATION && reason != MobSpawnType.SPAWNER) return;
        ServerLevelAccessor level = event.getLevel();
        if (level.getLevel().dimension() != Level.OVERWORLD || !SpawnConfig.REPLACE_ZOMBIES.get()) return;

        CompoundTag spawner = null;
        if (reason == MobSpawnType.SPAWNER) {
            spawner = spawnerData(event);
            if (spawner == null || !isPlain(type, spawner)) return;
        }

        event.setCanceled(true);
        event.setSpawnCancelled(true);
        if (spawner != null && spawnerIsFull(event, spawner, golemType)) return;

        Mob golem = WarpstoneMobs.createGolem(level.getLevel(), golemType, variant);
        golem.moveTo(event.getX(), event.getY(), event.getZ(), event.getEntity().getYRot(), 0.0F);
        EventHooks.finalizeMobSpawn(golem, level, event.getDifficulty(), reason, null);
        level.addFreshEntity(golem);
        if (reason == MobSpawnType.SPAWNER) golem.spawnAnim();
    }

    private static String replacing(EntityType<?> type, double y) {
        if (type == EntityType.ZOMBIE) return y < 0 ? "deepslate" : "stone";
        if (type == EntityType.HUSK) return "sandstone";
        if (type == EntityType.BOGGED) return "tuff";
        if (type == EntityType.DROWNED) return "prismarine";
        return null;
    }

    private static CompoundTag spawnerData(FinalizeSpawnEvent event) {
        if (event.getSpawner() == null) return null;
        return event.getSpawner().map(
                block -> block.saveWithoutMetadata(event.getLevel().registryAccess()),
                entity -> entity.saveWithoutId(new CompoundTag()));
    }

    private static boolean isPlain(EntityType<?> type, CompoundTag spawner) {
        CompoundTag data = spawner.getCompound("SpawnData");
        CompoundTag entity = data.getCompound("entity");
        return entity.size() == 1 && entity.getString("id").equals(EntityType.getKey(type).toString()) && !data.contains("equipment");
    }

    private static boolean spawnerIsFull(FinalizeSpawnEvent event, CompoundTag spawner, EntityType<? extends Mob> golem) {
        int range = spawner.contains("SpawnRange") ? spawner.getShort("SpawnRange") : 4;
        int max = spawner.contains("MaxNearbyEntities") ? spawner.getShort("MaxNearbyEntities") : 6;
        AABB area = event.getSpawner().map(
                block -> new AABB(block.getBlockPos()),
                entity -> new AABB(entity.blockPosition())).inflate(range);
        return event.getLevel().getEntities(golem, area, mob -> true).size() >= max;
    }
}
