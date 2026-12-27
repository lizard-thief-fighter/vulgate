package vulgate.warpedforest;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import vulgate.Vulgate;

public final class WarpedForestFeature {
    private WarpedForestFeature() {}

    private static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, Vulgate.MOD_ID);

    static {
        FEATURES.register("warpedforest_chorus", () -> new RoofedChorusFeature(NoneFeatureConfiguration.CODEC));
    }

    public static void init(IEventBus modBus) {
        FEATURES.register(modBus);
    }
}
