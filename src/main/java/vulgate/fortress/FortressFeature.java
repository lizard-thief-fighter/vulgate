package vulgate.fortress;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import vulgate.Vulgate;

public final class FortressFeature {
    private FortressFeature() {}

    private static final DeferredRegister<StructureProcessorType<?>> PROCESSORS =
        DeferredRegister.create(Registries.STRUCTURE_PROCESSOR, Vulgate.MOD_ID);

    static {
        PROCESSORS.register("fortress_strip", () -> FortressStripProcessor.TYPE);
    }

    public static void init(IEventBus modBus) {
        PROCESSORS.register(modBus);
        if (!Vulgate.structures()) return;
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent event) -> event.addListener(new FortressFronts.Loader()));
        NeoForge.EVENT_BUS.addListener(FortressFronts::onPotentialSpawns);
        NeoForge.EVENT_BUS.addListener(AshPhantomSpawner::onLevelTick);
    }
}
