package vulgate.fortress;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;

public final class FortressStripProcessor extends StructureProcessor {
    public static final FortressStripProcessor INSTANCE = new FortressStripProcessor();
    private static final MapCodec<FortressStripProcessor> CODEC = MapCodec.unit(INSTANCE);
    static final StructureProcessorType<FortressStripProcessor> TYPE = () -> CODEC;

    @Override
    public StructureBlockInfo processBlock(LevelReader level, BlockPos offset, BlockPos pos, StructureBlockInfo original,
            StructureBlockInfo placed, StructurePlaceSettings settings) {
        if (placed.state().is(Blocks.SPAWNER) || placed.state().is(Blocks.TRIAL_SPAWNER)) {
            return new StructureBlockInfo(placed.pos(), Blocks.AIR.defaultBlockState(), null);
        }
        if (placed.state().is(Blocks.VAULT)) {
            return new StructureBlockInfo(placed.pos(), Blocks.NETHER_BRICKS.defaultBlockState(), null);
        }
        return placed;
    }

    @Override
    protected StructureProcessorType<?> getType() {
        return TYPE;
    }
}
