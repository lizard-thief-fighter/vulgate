package vulgate.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import java.util.Optional;
import net.minecraft.core.HolderGetter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import vulgate.Vulgate;
import vulgate.temple.TempleBridges;

@Mixin(StructureTemplateManager.class)
abstract class StructureTemplateManagerMixin {
    @Shadow
    @Final
    private HolderGetter<Block> blockLookup;

    @ModifyReturnValue(method = "loadFromResource", at = @At("RETURN"))
    private Optional<StructureTemplate> vulgate$templeBridges(Optional<StructureTemplate> template, ResourceLocation id) {
        return Vulgate.structures() ? template.map(t -> TempleBridges.rebuild(id, t, blockLookup)) : template;
    }
}
