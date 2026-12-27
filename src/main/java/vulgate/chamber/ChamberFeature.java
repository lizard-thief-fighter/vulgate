package vulgate.chamber;

import com.mojang.serialization.MapCodec;
import vulgate.Vulgate;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElementType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ChamberFeature {
    private ChamberFeature() {}

    private static final DeferredRegister<StructureProcessorType<?>> PROCESSORS =
            DeferredRegister.create(Registries.STRUCTURE_PROCESSOR, Vulgate.MOD_ID);
    private static final DeferredRegister<StructurePoolElementType<?>> ELEMENTS =
            DeferredRegister.create(Registries.STRUCTURE_POOL_ELEMENT, Vulgate.MOD_ID);
    private static final DeferredRegister<StructureType<?>> STRUCTURES =
            DeferredRegister.create(Registries.STRUCTURE_TYPE, Vulgate.MOD_ID);

    public static final DeferredHolder<StructureProcessorType<?>, StructureProcessorType<ChamberProcessor>> PROCESSOR =
            PROCESSORS.register("chamber_stone", () -> () -> MapCodec.unit(ChamberProcessor.INSTANCE));
    public static final DeferredHolder<StructurePoolElementType<?>, StructurePoolElementType<AlchemistElement>> ALCHEMIST_ELEMENT =
            ELEMENTS.register("chamber_alchemist", () -> () -> AlchemistElement.CODEC);
    public static final DeferredHolder<StructureType<?>, StructureType<MonolithStructure>> MONOLITH =
            STRUCTURES.register("chamber_monolith", () -> () -> MonolithStructure.CODEC);

    public static void init(IEventBus modBus) {
        PROCESSORS.register(modBus);
        ELEMENTS.register(modBus);
        STRUCTURES.register(modBus);
    }
}
