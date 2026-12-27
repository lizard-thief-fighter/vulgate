package vulgate.chamber;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;

import java.util.Optional;

public class MonolithStructure extends Structure {
    public static final MapCodec<MonolithStructure> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            settingsCodec(instance),
            StructureTemplatePool.CODEC.fieldOf("start_pool").forGetter(s -> s.startPool)
    ).apply(instance, MonolithStructure::new));

    private static final int CHAMBER_Y = -30;
    private static final int SIZE = 5;
    private static final int[][] SPOTS = {{5, 5}, {1, 1}, {10, 1}, {1, 10}, {10, 10}, {5, 1}, {1, 5}, {10, 5}, {5, 10}};

    private final Holder<StructureTemplatePool> startPool;

    public MonolithStructure(StructureSettings settings, Holder<StructureTemplatePool> startPool) {
        super(settings);
        this.startPool = startPool;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        ChunkPos chunk = context.chunkPos();
        if (!context.validBiome().test(context.biomeSource().getNoiseBiome(QuartPos.fromBlock(chunk.getMinBlockX()),
                QuartPos.fromBlock(CHAMBER_Y), QuartPos.fromBlock(chunk.getMinBlockZ()), context.randomState().sampler()))) {
            return Optional.empty();
        }
        int x = chunk.getMinBlockX() + SPOTS[0][0], z = chunk.getMinBlockZ() + SPOTS[0][1];
        for (int[] spot : SPOTS) {
            int sx = chunk.getMinBlockX() + spot[0], sz = chunk.getMinBlockZ() + spot[1];
            if (isDry(context, sx, sz)) {
                x = sx;
                z = sz;
                break;
            }
        }
        int ground = context.chunkGenerator().getFirstFreeHeight(x + SIZE / 2, z + SIZE / 2,
                Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState());
        StructurePoolElement element = startPool.value().getRandomTemplate(context.random());
        BlockPos corner = new BlockPos(x, ground - 1, z);
        PoolElementStructurePiece piece = new PoolElementStructurePiece(context.structureTemplateManager(), element, corner,
                element.getGroundLevelDelta(), Rotation.NONE,
                element.getBoundingBox(context.structureTemplateManager(), corner, Rotation.NONE), LiquidSettings.IGNORE_WATERLOGGING);
        return Optional.of(new GenerationStub(new BlockPos(x + SIZE / 2, ground, z + SIZE / 2), builder -> builder.addPiece(piece)));
    }

    private static boolean isDry(GenerationContext context, int x, int z) {
        for (int[] corner : new int[][]{{0, 0}, {SIZE - 1, 0}, {0, SIZE - 1}, {SIZE - 1, SIZE - 1}, {SIZE / 2, SIZE / 2}}) {
            int surface = context.chunkGenerator().getFirstFreeHeight(x + corner[0], z + corner[1],
                    Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState());
            int floor = context.chunkGenerator().getFirstFreeHeight(x + corner[0], z + corner[1],
                    Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState());
            if (surface != floor) return false;
        }
        return true;
    }

    @Override
    public StructureType<?> type() {
        return ChamberFeature.MONOLITH.get();
    }
}
