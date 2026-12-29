package vulgate.cuts;

import vulgate.Vulgate;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.StructureTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.levelgen.structure.Structure;

import java.util.Set;

public final class RemovedMaps {
    public static final TagKey<Structure> BELL_SANCTUARY = TagKey.create(Registries.STRUCTURE,
            ResourceLocation.fromNamespaceAndPath("nomansland", "bell_sanctuary"));

    private static final Set<TagKey<Structure>> DESTINATIONS = Set.of(
            BELL_SANCTUARY,
            StructureTags.ON_TREASURE_MAPS,
            StructureTags.ON_OCEAN_EXPLORER_MAPS,
            StructureTags.ON_TRIAL_CHAMBERS_MAPS,
            StructureTags.ON_WOODLAND_EXPLORER_MAPS);

    private RemovedMaps() {}

    public static boolean isRemoved(TagKey<Structure> destination) {
        return Vulgate.structures() && DESTINATIONS.contains(destination);
    }
}
