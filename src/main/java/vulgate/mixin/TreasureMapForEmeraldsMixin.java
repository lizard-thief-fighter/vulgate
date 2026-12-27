package vulgate.mixin;

import vulgate.cuts.MapListing;
import vulgate.cuts.RemovedMaps;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(VillagerTrades.TreasureMapForEmeralds.class)
public class TreasureMapForEmeraldsMixin implements MapListing {
    @Shadow @Final private TagKey<Structure> destination;

    @Override
    public TagKey<Structure> vulgate$destination() {
        return destination;
    }

    @Inject(method = "getOffer", at = @At("HEAD"), cancellable = true)
    private void vulgate$noRemovedMap(Entity trader, RandomSource random, CallbackInfoReturnable<MerchantOffer> cir) {
        if (RemovedMaps.isRemoved(destination)) cir.setReturnValue(null);
    }
}
