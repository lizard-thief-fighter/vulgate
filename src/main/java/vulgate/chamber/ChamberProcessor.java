package vulgate.chamber;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;

import java.util.IdentityHashMap;
import java.util.Map;

public final class ChamberProcessor extends StructureProcessor {
    public static final ChamberProcessor INSTANCE = new ChamberProcessor();
    private volatile Map<Block, Block> copper;

    private ChamberProcessor() {}

    private static Map<Block, Block> buildCopper() {
        Map<Block, Block> map = new IdentityHashMap<>();
        for (String wax : new String[]{"", "waxed_"}) {
            for (String age : new String[]{"", "exposed_", "weathered_", "oxidized_"}) {
                String prefix = wax + age;
                put(map, wax + (age.isEmpty() ? "copper_block" : age + "copper"), Blocks.TUFF_BRICKS);
                put(map, prefix + "cut_copper", Blocks.POLISHED_TUFF);
                put(map, prefix + "chiseled_copper", Blocks.CHISELED_TUFF);
                put(map, prefix + "copper_grate", Blocks.POLISHED_TUFF);
                put(map, prefix + "cut_copper_stairs", Blocks.POLISHED_TUFF_STAIRS);
                put(map, prefix + "cut_copper_slab", Blocks.POLISHED_TUFF_SLAB);
            }
        }
        return map;
    }

    private static void put(Map<Block, Block> map, String copperName, Block tuff) {
        Block block = BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.withDefaultNamespace(copperName));
        if (block == Blocks.AIR) throw new IllegalStateException("Unknown copper block " + copperName);
        map.put(block, tuff);
    }

    public static boolean keepsCopper(BlockPos pos) {
        long hash = Mth.getSeed(pos.getX() >> 2, pos.getY() >> 2, pos.getZ() >> 2);
        return Math.floorMod(hash >>> 16, 10L) == 0;
    }

    @Override
    public StructureBlockInfo processBlock(LevelReader level, BlockPos offset, BlockPos origin,
                                           StructureBlockInfo original, StructureBlockInfo current, StructurePlaceSettings settings) {
        BlockState state = current.state();
        if (state.is(Blocks.VAULT)) return new StructureBlockInfo(current.pos(), Blocks.CHISELED_TUFF.defaultBlockState(), null);
        if (state.is(Blocks.TRIAL_SPAWNER) || state.is(Blocks.SPAWNER)) {
            return new StructureBlockInfo(current.pos(), Blocks.AIR.defaultBlockState(), null);
        }
        if (copper == null) copper = buildCopper();
        Block tuff = copper.get(state.getBlock());
        if (tuff == null || keepsCopper(current.pos())) return current;
        return new StructureBlockInfo(current.pos(), tuff.withPropertiesOf(state), null);
    }

    @Override
    protected StructureProcessorType<?> getType() {
        return ChamberFeature.PROCESSOR.get();
    }
}
