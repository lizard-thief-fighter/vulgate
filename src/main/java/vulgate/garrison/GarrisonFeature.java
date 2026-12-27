package vulgate.garrison;

import vulgate.Vulgate;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

public final class GarrisonFeature {
    private GarrisonFeature() {}

    public static void init(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, GarrisonConfig.SPEC, "vulgate-garrison.toml");
        if (!Vulgate.structures()) return;
        modBus.addListener(GarrisonSpawns::registerPlacements);
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent event) -> event.addListener(new GarrisonZones()));
        NeoForge.EVENT_BUS.addListener(GarrisonSpawns::potentialSpawns);
        NeoForge.EVENT_BUS.addListener(GarrisonSpawns::finalizeSpawn);
        NeoForge.EVENT_BUS.addListener(GarrisonSpawns::joinLevel);
        NeoForge.EVENT_BUS.addListener(GarrisonPopulation::levelTick);
        NeoForge.EVENT_BUS.addListener(GarrisonPopulation::death);
        NeoForge.EVENT_BUS.addListener(GarrisonPopulation::levelUnload);
    }
}
