package vulgate.chamber;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;

import java.util.Optional;
import java.util.regex.Pattern;

public final class HeavyCore {
    private HeavyCore() {}

    private static final Pattern LARGE_ROOM =
            Pattern.compile("minecraft:trial_chambers/chamber/(chamber_\\d|assembly|eruption|slanted|pedestal)\\]");

    public static Optional<BoundingBox> room(long seed, PiecesContainer pieces) {
        if (pieces.pieces().isEmpty()) return Optional.empty();
        BlockPos start = pieces.pieces().get(0).getBoundingBox().getCenter();
        if (RandomSource.create(Mth.getSeed(start) ^ seed).nextInt(3) != 0) return Optional.empty();
        BoundingBox deepest = null;
        for (StructurePiece piece : pieces.pieces()) {
            if (piece instanceof PoolElementStructurePiece jigsaw && LARGE_ROOM.matcher(jigsaw.getElement().toString()).find()
                    && (deepest == null || piece.getBoundingBox().minY() < deepest.minY())) {
                deepest = piece.getBoundingBox();
            }
        }
        return Optional.ofNullable(deepest);
    }

    public static void afterPlace(Structure structure, WorldGenLevel level, BoundingBox chunkBox, PiecesContainer pieces) {
        ResourceLocation key = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getKey(structure);
        if (key == null || !key.equals(ResourceLocation.withDefaultNamespace("trial_chambers"))) return;
        room(level.getSeed(), pieces).ifPresent(room -> {
            BlockPos centre = room.getCenter();
            if (centre.getX() < chunkBox.minX() || centre.getX() > chunkBox.maxX()
                    || centre.getZ() < chunkBox.minZ() || centre.getZ() > chunkBox.maxZ()) return;
            BlockPos floor = findFloor(level, chunkBox, room, centre);
            if (floor != null) {
                level.setBlock(floor, Blocks.CHISELED_TUFF.defaultBlockState(), 2);
                level.setBlock(floor.above(), Blocks.HEAVY_CORE.defaultBlockState(), 2);
            }
        });
    }

    private static BlockPos findFloor(WorldGenLevel level, BoundingBox chunkBox, BoundingBox room, BlockPos centre) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        BlockPos best = null;
        for (int r = 0; r < 16; r++) {
            for (int x = Math.max(chunkBox.minX(), centre.getX() - r); x <= Math.min(chunkBox.maxX(), centre.getX() + r); x++) {
                for (int z = Math.max(chunkBox.minZ(), centre.getZ() - r); z <= Math.min(chunkBox.maxZ(), centre.getZ() + r); z++) {
                    if (Math.max(Math.abs(x - centre.getX()), Math.abs(z - centre.getZ())) != r
                            || x < room.minX() || x > room.maxX() || z < room.minZ() || z > room.maxZ()) continue;
                    for (int y = room.minY() + 1; y <= room.maxY() - 3 && (best == null || y < best.getY()); y++) {
                        if (level.getBlockState(p.set(x, y - 1, z)).isFaceSturdy(level, p, net.minecraft.core.Direction.UP)
                                && level.getBlockState(p.set(x, y, z)).isAir()
                                && level.getBlockState(p.set(x, y + 1, z)).isAir()
                                && level.getBlockState(p.set(x, y + 2, z)).isAir()) {
                            best = new BlockPos(x, y, z);
                        }
                    }
                }
            }
            if (best != null && best.getY() <= room.minY() + room.getYSpan() / 3) break;
        }
        return best;
    }
}
