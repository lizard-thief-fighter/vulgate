package vulgate.cuts;

import net.minecraft.world.entity.npc.VillagerTrades;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.village.VillagerTradesEvent;
import net.neoforged.neoforge.event.village.WandererTradesEvent;

import java.util.List;

public final class CutsFeature {
    private CutsFeature() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (VillagerTradesEvent event) ->
                event.getTrades().values().forEach(CutsFeature::removeMapTrades));
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (WandererTradesEvent event) -> {
            removeMapTrades(event.getGenericTrades());
            removeMapTrades(event.getRareTrades());
        });
    }

    private static void removeMapTrades(List<VillagerTrades.ItemListing> trades) {
        trades.removeIf(trade -> trade instanceof MapListing map && RemovedMaps.isRemoved(map.vulgate$destination()));
    }
}
