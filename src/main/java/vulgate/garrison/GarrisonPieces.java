package vulgate.garrison;

import vulgate.mixin.SinglePoolElementAccessor;
import dev.worldgen.lithostitched.worldgen.poolelement.DelegatingPoolElement;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;

public final class GarrisonPieces {
    private GarrisonPieces() {}

    public record Room(BoundingBox box, GarrisonZones.Zone zone) {
        String key() {
            return zone.name + "@" + box.minX() + "," + box.minY() + "," + box.minZ();
        }
    }

    @Nullable
    static Structure chamber(ServerLevel level) {
        return level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(BuiltinStructures.TRIAL_CHAMBERS);
    }

    @Nullable
    public static Room room(StructurePiece piece) {
        if (!(piece instanceof PoolElementStructurePiece pool)) return null;
        ResourceLocation id = template(pool.getElement());
        GarrisonZones.Zone zone = id == null ? null : GarrisonZones.forTemplate(id);
        return zone == null ? null : new Room(piece.getBoundingBox(), zone);
    }

    @Nullable
    private static ResourceLocation template(StructurePoolElement element) {
        if (element instanceof DelegatingPoolElement delegating) return template(delegating.delegate());
        if (element instanceof SinglePoolElement) {
            return ((SinglePoolElementAccessor) element).vulgate$template().left().orElse(null);
        }
        return null;
    }

    @Nullable
    public static Room roomAt(ServerLevel level, BlockPos pos) {
        Structure chamber = chamber(level);
        if (chamber == null || !level.structureManager().getAllStructuresAt(pos).containsKey(chamber)) return null;
        Room best = null;
        for (StructureStart start : level.structureManager().startsForStructure(new ChunkPos(pos), s -> s == chamber)) {
            for (StructurePiece piece : start.getPieces()) {
                if (!piece.getBoundingBox().isInside(pos)) continue;
                Room room = room(piece);
                if (room != null && (best == null || room.zone.population.compareTo(best.zone.population) > 0)) best = room;
            }
        }
        return best;
    }

    static boolean inChamber(ServerLevel level, BlockPos pos) {
        Structure chamber = chamber(level);
        return chamber != null && level.structureManager().getStructureWithPieceAt(pos, chamber).isValid();
    }
}
