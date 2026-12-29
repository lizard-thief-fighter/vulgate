package vulgate.mixin;

import vulgate.cuts.RemovedMaps;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntry;
import net.minecraft.world.level.storage.loot.entries.LootPoolSingletonContainer;
import net.minecraft.world.level.storage.loot.functions.ExplorationMapFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.function.Consumer;

@Mixin(LootPoolSingletonContainer.class)
public class LootPoolSingletonContainerMixin {
    @Shadow @Final protected List<LootItemFunction> functions;

    @Inject(method = "expand", at = @At("HEAD"), cancellable = true)
    private void vulgate$skipRemovedMaps(LootContext context, Consumer<LootPoolEntry> output,
                                         CallbackInfoReturnable<Boolean> cir) {
        for (LootItemFunction function : functions) {
            if (function instanceof ExplorationMapFunction map && RemovedMaps.isRemoved(map.destination)) {
                cir.setReturnValue(false);
                return;
            }
        }
    }
}
