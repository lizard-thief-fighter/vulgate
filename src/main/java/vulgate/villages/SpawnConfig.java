package vulgate.villages;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class SpawnConfig {
    private SpawnConfig() {}

    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue VILLAGE_SPIDERS;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        VILLAGE_SPIDERS = builder.comment("Spiders and cave spiders spawn in abandoned villages in place of zombies and husks.")
                .define("abandonedVillageSpiders", true);
        SPEC = builder.build();
    }
}
