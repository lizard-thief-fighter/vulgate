package vulgate.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.IceBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = IceBlock.class, priority = 900)
abstract class IceBlockMixin {
    @Inject(method = "melt", at = @At("HEAD"), cancellable = true)
    private void vulgate$staysFrozen(BlockState state, Level level, BlockPos pos, CallbackInfo info) {
        if (level.getBrightness(LightLayer.BLOCK, pos) <= 11 - state.getLightBlock(level, pos) && level.getBiome(pos).is(Biomes.FROZEN_OCEAN)) info.cancel();
    }
}
