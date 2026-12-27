package vulgate.mixin;

import vulgate.warpedforest.EndStoneBiomes;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(WorldGenRegion.class)
public abstract class WorldGenRegionMixin {
    @ModifyVariable(method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z",
            at = @At("HEAD"), argsOnly = true)
    private BlockState vulgate$endStoneInsteadOfNetherrack(BlockState state, BlockPos pos) {
        if (state.is(Blocks.NETHERRACK) && EndStoneBiomes.contains((WorldGenRegion) (Object) this, pos)) {
            return Blocks.END_STONE.defaultBlockState();
        }
        return state;
    }
}
