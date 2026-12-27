package vulgate.mixin;

import vulgate.Vulgate;
import vulgate.chamber.HeavyCore;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Structure.class)
public abstract class ChamberStructureMixin {
    @Inject(method = "afterPlace", at = @At("HEAD"))
    private void vulgate$heavyCore(WorldGenLevel level, StructureManager structures, ChunkGenerator generator,
                                     RandomSource random, BoundingBox box, ChunkPos chunk, PiecesContainer pieces,
                                     CallbackInfo ci) {
        if (Vulgate.structures()) HeavyCore.afterPlace((Structure) (Object) this, level, box, pieces);
    }
}
