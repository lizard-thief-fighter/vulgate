package vulgate.mixin;

import vulgate.warpedforest.EndStoneBiomes;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(WorldGenRegion.class)
public abstract class WorldGenRegionMixin {
    @Shadow
    private void markPosForPostprocessing(BlockPos pos) {}

    @Inject(method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z",
            at = @At(value = "RETURN", ordinal = 1))
    private void vulgate$recheckLichen(BlockPos pos, BlockState state, int flags, int limit, CallbackInfoReturnable<Boolean> cir) {
        if (state.is(Blocks.GLOW_LICHEN)) markPosForPostprocessing(pos);
    }

    @ModifyVariable(method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z",
            at = @At("HEAD"), argsOnly = true)
    private BlockState vulgate$netherGround(BlockState state, BlockPos pos) {
        WorldGenRegion region = (WorldGenRegion) (Object) this;
        if (state.is(Blocks.NETHERRACK) && EndStoneBiomes.contains(region, pos)) {
            return Blocks.END_STONE.defaultBlockState();
        }
        if (state.is(Blocks.ROOTED_DIRT) && region.dimensionType().ultraWarm()) return region.getBlockState(pos);
        return state;
    }
}
