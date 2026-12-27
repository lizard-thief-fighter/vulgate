package vulgate;

import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;

public final class WarpstoneMobs {
    private WarpstoneMobs() {}

    public static Optional<EntityType<? extends Mob>> stoneGolem() {
        return get("stone_golem");
    }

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

    public static boolean isStoneGolem(Entity entity) {
        return stoneGolem().filter(type -> entity.getType() == type).isPresent();
    }

    public static Mob createGolem(ServerLevel level, EntityType<? extends Mob> type, String variant) {
        Mob golem = type.create(level);
        if (golem != null) setVariant(golem, variant);
        return golem;
    }

    public static void setVariant(Mob golem, String variant) {
        CompoundTag tag = golem.saveWithoutId(new CompoundTag());
        tag.putString("Variant", variant);
        golem.load(tag);
    }
}
