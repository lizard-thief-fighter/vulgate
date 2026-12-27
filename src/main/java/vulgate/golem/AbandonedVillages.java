package vulgate.golem;

import vulgate.WarpstoneMobs;
import java.util.List;
import java.util.Map;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.biome.MobSpawnSettings.SpawnerData;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.neoforged.neoforge.event.level.LevelEvent;

public final class AbandonedVillages {
    private AbandonedVillages() {}

    private static final SpawnerData SPIDERS = new SpawnerData(EntityType.SPIDER, 50, 2, 4);
    private static final SpawnerData CAVE_SPIDERS = new SpawnerData(EntityType.CAVE_SPIDER, 45, 2, 4);

    public static void potentialSpawns(LevelEvent.PotentialSpawns event) {
        if (event.getMobCategory() != MobCategory.MONSTER || !SpawnConfig.VILLAGE_SPIDERS.get()
                || !(event.getLevel() instanceof ServerLevel level) || !contains(level, event.getPos())) return;
        boolean replaced = false;
        for (SpawnerData data : List.copyOf(event.getSpawnerDataList())) {
            if (data.type == EntityType.ZOMBIE || data.type == EntityType.HUSK || WarpstoneMobs.stoneGolem().filter(golem -> data.type == golem).isPresent()) {
                replaced |= event.removeSpawnerData(data);
            }
        }
        if (!replaced) return;
        event.addSpawnerData(SPIDERS);
        event.addSpawnerData(CAVE_SPIDERS);
    }

    static boolean contains(ServerLevel level, BlockPos pos) {
        Map<Structure, LongSet> here = level.structureManager().getAllStructuresAt(pos);
        if (here.isEmpty()) return false;
        var registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (Structure structure : here.keySet()) {
            if (!registry.wrapAsHolder(structure).is(StructureTags.VILLAGE)) continue;
            for (StructureStart start : level.structureManager().startsForStructure(SectionPos.of(pos), structure)) {
                if (start.isValid() && start.getBoundingBox().isInside(pos) && isAbandoned(start)) return true;
            }
        }
        return false;
    }

    public static boolean isAbandoned(StructureStart start) {
        StructurePiece centre = start.getPieces().getFirst();
        return centre instanceof PoolElementStructurePiece piece && piece.getElement().toString().contains("/zombie/");
    }
}
