package vulgate.scenery;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

public class SceneryStructure extends Structure {
    public static final MapCodec<SceneryStructure> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            settingsCodec(instance),
            StructureTemplatePool.CODEC.fieldOf("start_pool").forGetter(s -> s.startPool)
    ).apply(instance, SceneryStructure::new));

    private static final int MAX_FLOOR = 250;
    public static final int MIN_SUPPORTED = 7;
    private static final int HEADROOM = 4;
    private static final int[][] SPOTS = {{8, 8}, {3, 3}, {12, 3}, {3, 12}, {12, 12}};

    private final Holder<StructureTemplatePool> startPool;

    public SceneryStructure(StructureSettings settings, Holder<StructureTemplatePool> startPool) {
        super(settings);
        this.startPool = startPool;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        RandomSource random = context.random();
        StructurePoolElement element = startPool.value().getRandomTemplate(random);
        Rotation rotation = Rotation.getRandom(random);
        BoundingBox shape = element.getBoundingBox(context.structureTemplateManager(), BlockPos.ZERO, rotation);
        ChunkPos chunk = context.chunkPos();
        for (int[] spot : SPOTS) {
            int x = chunk.getMinBlockX() + spot[0] - (shape.minX() + shape.maxX()) / 2;
            int z = chunk.getMinBlockZ() + spot[1] - (shape.minZ() + shape.maxZ()) / 2;
            List<Integer> floors = findFloors(context, shape.moved(x, 0, z));
            if (floors.isEmpty()) continue;
            int floor = floors.get(random.nextInt(floors.size()));
            BlockPos origin = new BlockPos(x, floor - 1, z);
            PoolElementStructurePiece piece = new PoolElementStructurePiece(context.structureTemplateManager(), element, origin,
                    element.getGroundLevelDelta(), rotation,
                    element.getBoundingBox(context.structureTemplateManager(), origin, rotation), LiquidSettings.IGNORE_WATERLOGGING);
            BlockPos middle = new BlockPos(chunk.getMinBlockX() + spot[0], floor, chunk.getMinBlockZ() + spot[1]);
            return Optional.of(new GenerationStub(middle, builder -> builder.addPiece(piece)));
        }
        return Optional.empty();
    }

    private static List<Integer> findFloors(GenerationContext context, BoundingBox box) {
        NoiseColumn[] columns = new NoiseColumn[9];
        int[] xs = {box.minX(), (box.minX() + box.maxX()) / 2, box.maxX()};
        int[] zs = {box.minZ(), (box.minZ() + box.maxZ()) / 2, box.maxZ()};
        for (int i = 0; i < 9; i++) {
            columns[i] = context.chunkGenerator().getBaseColumn(xs[i / 3], zs[i % 3], context.heightAccessor(), context.randomState());
        }
        int lowest = context.chunkGenerator().getSeaLevel() + 1;
        int highest = Math.min(MAX_FLOOR, context.heightAccessor().getMaxBuildHeight() - box.getYSpan() - 6);
        List<Integer> floors = new ArrayList<>();
        for (int y = highest; y >= lowest; y--) {
            if (!isFloor(columns[4], y)) continue;
            int[] heights = new int[9];
            int found = 0;
            for (NoiseColumn column : columns) {
                for (int h = y + 2; h >= y - 2; h--) {
                    if (isFloor(column, h)) {
                        heights[found++] = h;
                        break;
                    }
                }
            }
            if (found < MIN_SUPPORTED) continue;
            Arrays.sort(heights, 0, found);
            int floor = heights[found / 2];
            int supported = 0;
            for (NoiseColumn column : columns) {
                if (isSupported(column, floor)) supported++;
            }
            if (supported >= MIN_SUPPORTED) floors.add(floor);
        }
        return floors;
    }

    private static boolean isSupported(NoiseColumn column, int floor) {
        for (int h = floor - 1; h <= floor + 1; h++) {
            if (isFloor(column, h)) {
                for (int above = h + 1; above < h + HEADROOM; above++) {
                    if (!column.getBlock(above).isAir()) return false;
                }
                return true;
            }
        }
        return false;
    }

    private static boolean isFloor(NoiseColumn column, int y) {
        return column.getBlock(y).isAir() && column.getBlock(y - 1).blocksMotion();
    }

    @Override
    public StructureType<?> type() {
        return SceneryFeature.FLOOR_STRUCTURE.get();
    }
}
