package vulgate.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.farcr.nomansland.common.world.feature.FallenTreeFeature", remap = false)
public abstract class FallenTreeFeatureMixin {
    @WrapOperation(method = "place", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/Block;defaultBlockState()Lnet/minecraft/world/level/block/state/BlockState;"))
    private BlockState vulgate$logs(Block block, Operation<BlockState> original) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(block);
        if (!id.getPath().endsWith("_wood")) return original.call(block);
        Block log = BuiltInRegistries.BLOCK.getOptional(id.withPath(p -> p.substring(0, p.length() - 4) + "log")).orElse(block);
        return original.call(log.defaultBlockState().hasProperty(RotatedPillarBlock.AXIS) ? log : block);
    }
}
