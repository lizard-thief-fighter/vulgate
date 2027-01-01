package vulgate.fortress;

import net.neoforged.neoforge.common.NeoForge;

public final class FortressFeature {
    private FortressFeature() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(FortressFronts::onPotentialSpawns);
        NeoForge.EVENT_BUS.addListener(AshPhantomSpawner::onCustomSpawners);
    }
}
