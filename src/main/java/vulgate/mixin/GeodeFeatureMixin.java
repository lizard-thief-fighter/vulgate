package vulgate.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.GeodeFeature;
import net.minecraft.world.level.levelgen.feature.configurations.GeodeConfiguration;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GeodeFeature.class)
public abstract class GeodeFeatureMixin {
    @ModifyExpressionValue(method = "place", at = @At(value = "FIELD", target = "Lnet/minecraft/tags/BlockTags;GEODE_INVALID_BLOCKS:Lnet/minecraft/tags/TagKey;"))
    private TagKey<Block> vulgate$useConfiguredInvalidBlocks(TagKey<Block> original, @Local(argsOnly = true) FeaturePlaceContext<GeodeConfiguration> context) {
        return context.config().geodeBlockSettings.invalidBlocks;
    }
}
