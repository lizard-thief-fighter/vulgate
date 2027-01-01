package vulgate;

import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;

public final class WarpstoneMobs {
    private WarpstoneMobs() {}

    public static Optional<EntityType<? extends Mob>> witheredPiglin() {
        return get("withered_piglin");
    }

    public static Optional<EntityType<? extends Mob>> ashPhantom() {
        return get("ash_phantom");
    }

    @SuppressWarnings("unchecked")
    private static Optional<EntityType<? extends Mob>> get(String name) {
        return BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.fromNamespaceAndPath("warpstone", name))
                .map(type -> (EntityType<? extends Mob>) type);
    }
}
