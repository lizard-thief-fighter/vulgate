package vulgate.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.structures.RuinedPortalPiece;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vulgate.Vulgate;

import java.util.List;

@Mixin(RuinedPortalPiece.class)
public abstract class RuinedPortalPieceMixin {
    @Inject(method = "makeSettings(Lnet/minecraft/world/level/block/Mirror;Lnet/minecraft/world/level/block/Rotation;Lnet/minecraft/world/level/levelgen/structure/structures/RuinedPortalPiece$VerticalPlacement;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/levelgen/structure/structures/RuinedPortalPiece$Properties;)Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructurePlaceSettings;", at = @At("RETURN"))
    private static void vulgate$noChests(Mirror mirror, Rotation rotation, RuinedPortalPiece.VerticalPlacement placement, BlockPos pivot,
                                         RuinedPortalPiece.Properties properties, CallbackInfoReturnable<StructurePlaceSettings> cir) {
        if (Vulgate.structures()) cir.getReturnValue().addProcessor(new BlockIgnoreProcessor(List.of(Blocks.CHEST)));
    }
}
