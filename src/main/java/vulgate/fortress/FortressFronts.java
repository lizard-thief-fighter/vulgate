package vulgate.fortress;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import vulgate.WarpstoneMobs;
import vulgate.mixin.SinglePoolElementAccessor;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.biome.MobSpawnSettings.SpawnerData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.neoforged.neoforge.event.level.LevelEvent;

public final class FortressFronts {
    private FortressFronts() {}

    public enum Front { INTERIOR, OUTDOOR }

    private static volatile List<String> interiorPrefixes = List.of();

    private static final Set<EntityType<?>> REPLACED = Set.of(EntityType.ZOMBIFIED_PIGLIN, EntityType.SKELETON,
        EntityType.BLAZE, EntityType.WITHER_SKELETON, EntityType.MAGMA_CUBE);

    static final class Loader extends SimpleJsonResourceReloadListener {
        Loader() {
            super(new Gson(), "fortress_front");
        }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
            List<String> prefixes = new ArrayList<>();
            files.values().forEach(file -> GsonHelper.getAsJsonArray(file.getAsJsonObject(), "interior")
                .forEach(e -> prefixes.add(e.getAsString())));
            interiorPrefixes = List.copyOf(prefixes);
            INTERIORS.clear();
        }
    }

    public static Front frontOf(StructurePiece piece) {
        if (piece instanceof PoolElementStructurePiece pooled) {
            if (pooled.getElement() instanceof SinglePoolElement single) {
                String id = ((SinglePoolElementAccessor) single).vulgate$template().left()
                    .map(ResourceLocation::toString).orElse("");
                if (interiorPrefixes.stream().anyMatch(id::startsWith)) return Front.INTERIOR;
            }
            return Front.OUTDOOR;
        }
        return piece.getClass().getSimpleName().startsWith("Castle") ? Front.INTERIOR : Front.OUTDOOR;
    }

    private static final java.util.Map<StructureStart, List<BoundingBox>> INTERIORS =
        java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    private static List<BoundingBox> interiorBoxes(StructureStart start) {
        return INTERIORS.computeIfAbsent(start, s -> s.getPieces().stream()
            .filter(piece -> frontOf(piece) == Front.INTERIOR).map(StructurePiece::getBoundingBox).toList());
    }

    @Nullable
    public static Front at(ServerLevel level, BlockPos pos) {
        Structure fortress = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(BuiltinStructures.FORTRESS);
        if (fortress == null) return null;
        StructureStart start = level.structureManager().getStructureAt(pos, fortress);
        if (!start.isValid()) return null;
        for (BoundingBox box : interiorBoxes(start)) {
            if (box.isInside(pos)) return Front.INTERIOR;
        }
        Front front = level.structureManager().structureHasPieceAt(pos, start) ? Front.OUTDOOR : null;
        if (front == null && level.getBlockState(pos.below()).is(Blocks.NETHER_BRICKS)) front = Front.OUTDOOR;
        return front;
    }

    private static final class Lists {
        static final List<SpawnerData> INTERIOR = Stream.concat(
            WarpstoneMobs.witheredPiglin().stream().map(piglin -> new SpawnerData(piglin, 10, 2, 4)),
            Stream.of(new SpawnerData(EntityType.WITHER_SKELETON, 8, 2, 4), new SpawnerData(EntityType.MAGMA_CUBE, 1, 1, 2))).toList();
        static final List<SpawnerData> OUTDOOR = List.of(
            new SpawnerData(EntityType.BLAZE, 10, 2, 3),
            new SpawnerData(EntityType.WITHER_SKELETON, 9, 3, 5),
            new SpawnerData(EntityType.MAGMA_CUBE, 1, 1, 2));
    }

    public static List<SpawnerData> spawns(Front front) {
        return front == Front.INTERIOR ? Lists.INTERIOR : Lists.OUTDOOR;
    }

    static void onPotentialSpawns(LevelEvent.PotentialSpawns event) {
        if (event.getMobCategory() != MobCategory.MONSTER || !(event.getLevel() instanceof ServerLevel level)) return;
        Front front = at(level, event.getPos());
        if (front == null) return;
        for (SpawnerData data : List.copyOf(event.getSpawnerDataList())) {
            if (REPLACED.contains(data.type)) event.removeSpawnerData(data);
        }
        spawns(front).forEach(event::addSpawnerData);
    }
}
