package vulgate.mixin;

import vulgate.Vulgate;
import com.mojang.datafixers.util.Either;
import vulgate.chamber.ChamberProcessor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SinglePoolElement.class)
public abstract class ChamberSinglePoolElementMixin {
    @Shadow @Final protected Either<ResourceLocation, StructureTemplate> template;

    @Inject(method = "getSettings", at = @At("RETURN"))
    private void vulgate$trialChamberStone(Rotation rotation, BoundingBox box, LiquidSettings liquid, boolean keepJigsaws,
                                             CallbackInfoReturnable<StructurePlaceSettings> cir) {
        if (!Vulgate.structures()) return;
        ResourceLocation id = template.left().orElse(null);
        if (id != null && id.getNamespace().equals("minecraft") && id.getPath().startsWith("trial_chambers/")) {
            cir.getReturnValue().addProcessor(ChamberProcessor.INSTANCE);
        }
    }
}
