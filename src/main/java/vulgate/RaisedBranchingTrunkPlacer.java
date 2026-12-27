package vulgate;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryCodecs;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.level.LevelSimulatedReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.configurations.TreeConfiguration;
import net.minecraft.world.level.levelgen.feature.foliageplacers.FoliagePlacer;
import net.minecraft.world.level.levelgen.feature.trunkplacers.TrunkPlacerType;
import net.minecraft.world.level.levelgen.feature.trunkplacers.UpwardsBranchingTrunkPlacer;

import java.util.List;
import java.util.function.BiConsumer;

public class RaisedBranchingTrunkPlacer extends UpwardsBranchingTrunkPlacer {
    public static final MapCodec<RaisedBranchingTrunkPlacer> CODEC = RecordCodecBuilder.mapCodec(i -> trunkPlacerParts(i).and(i.group(
            IntProvider.POSITIVE_CODEC.fieldOf("extra_branch_steps").forGetter(p -> p.steps),
            Codec.floatRange(0.0F, 1.0F).fieldOf("place_branch_per_log_probability").forGetter(p -> p.probability),
            IntProvider.NON_NEGATIVE_CODEC.fieldOf("extra_branch_length").forGetter(p -> p.length),
            RegistryCodecs.homogeneousList(Registries.BLOCK).fieldOf("can_grow_through").forGetter(p -> p.growThrough),
            Codec.intRange(0, 32).fieldOf("min_branch_height").forGetter(p -> p.minBranchHeight)
    )).apply(i, RaisedBranchingTrunkPlacer::new));

    private final IntProvider steps;
    private final float probability;
    private final IntProvider length;
    private final HolderSet<Block> growThrough;
    private final int minBranchHeight;

    public RaisedBranchingTrunkPlacer(int height, int randA, int randB, IntProvider steps, float probability, IntProvider length, HolderSet<Block> growThrough, int minBranchHeight) {
        super(height, randA, randB, steps, probability, length, growThrough);
        this.steps = steps;
        this.probability = probability;
        this.length = length;
        this.growThrough = growThrough;
        this.minBranchHeight = minBranchHeight;
    }

    @Override
    protected TrunkPlacerType<?> type() {
        return Vulgate.RAISED_BRANCHING.get();
    }

    @Override
    public List<FoliagePlacer.FoliageAttachment> placeTrunk(LevelSimulatedReader level, BiConsumer<BlockPos, BlockState> setter, RandomSource random, int height, BlockPos pos, TreeConfiguration config) {
        int bare = Math.min(minBranchHeight, height - 1);
        for (int y = 0; y < bare; y++) placeLog(level, setter, random, pos.above(y), config);
        return super.placeTrunk(level, setter, random, height - bare, pos.above(bare), config);
    }
}
