package vulgate.temple;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import vulgate.Vulgate;

import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;

public final class TempleBridges extends StructureProcessor {
    private static final MapCodec<TempleBridges> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            BlockState.CODEC.fieldOf("along_x").forGetter(p -> p.alongX),
            BlockState.CODEC.fieldOf("along_z").forGetter(p -> p.alongZ)
    ).apply(i, TempleBridges::new));
    private static final DeferredRegister<StructureProcessorType<?>> TYPES =
            DeferredRegister.create(Registries.STRUCTURE_PROCESSOR, Vulgate.MOD_ID);
    private static final Supplier<StructureProcessorType<TempleBridges>> TYPE = TYPES.register("temple_bridges", () -> () -> CODEC);

    private final BlockState alongX;
    private final BlockState alongZ;

    private TempleBridges(BlockState alongX, BlockState alongZ) {
        this.alongX = alongX;
        this.alongZ = alongZ;
    }

    public static void init(IEventBus bus) {
        TYPES.register(bus);
    }

    @Override
    public List<StructureBlockInfo> finalizeProcessing(ServerLevelAccessor level, BlockPos offset, BlockPos pos, List<StructureBlockInfo> original,
                                                       List<StructureBlockInfo> placed, StructurePlaceSettings settings) {
        Set<BlockPos> campfires = placed.stream().filter(b -> isUnlitCampfire(b.state())).map(StructureBlockInfo::pos).collect(Collectors.toSet());
        if (campfires.size() < 2) return placed;
        return placed.stream().map(b -> campfires.contains(b.pos()) && hasNeighbour(campfires, b.pos()) ? platform(b) : b)
                .collect(Collectors.toList());
    }

    private static boolean isUnlitCampfire(BlockState state) {
        return state.is(Blocks.CAMPFIRE) && !state.getValue(CampfireBlock.LIT);
    }

    private static boolean hasNeighbour(Set<BlockPos> campfires, BlockPos pos) {
        return Direction.Plane.HORIZONTAL.stream().anyMatch(d -> campfires.contains(pos.relative(d)));
    }

    private StructureBlockInfo platform(StructureBlockInfo campfire) {
        boolean x = campfire.state().getValue(CampfireBlock.FACING).getAxis() == Direction.Axis.X;
        return new StructureBlockInfo(campfire.pos(), x ? alongX : alongZ, null);
    }

    @Override
    protected StructureProcessorType<?> getType() {
        return TYPE.get();
    }
}
