package vulgate.mixin;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.structures.OceanRuinPieces;
import net.minecraft.world.level.levelgen.structure.structures.OceanRuinStructure;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import vulgate.Vulgate;

@Mixin(OceanRuinPieces.OceanRuinPiece.class)
abstract class OceanRuinPieceMixin {
    @Shadow
    @Final
    private OceanRuinStructure.Type biomeType;

    @ModifyArg(method = "handleDataMarker", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/ServerLevelAccessor;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"))
    private BlockState vulgate$ruinChest(BlockState state) {
        if (!state.is(Blocks.CHEST) || !Vulgate.structures()) return state;
        if (biomeType == OceanRuinStructure.Type.WARM) return state.getFluidState().createLegacyBlock();
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("woodworks:dark_oak_chest"))
                .map(chest -> chest.withPropertiesOf(state)).orElse(state);
    }
}
