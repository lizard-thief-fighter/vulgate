package vulgate.golem;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class SpawnConfig {
    private SpawnConfig() {}

    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue REPLACE_ZOMBIES;
    public static final ModConfigSpec.BooleanValue VILLAGE_SPIDERS;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        REPLACE_ZOMBIES = builder.comment("Stone golems spawn in place of zombies, husks, drowned and bogged in the Overworld. Needs Warpstone.")
                .define("replaceZombies", true);
        VILLAGE_SPIDERS = builder.comment("Spiders and cave spiders spawn in abandoned villages in place of zombies, husks and golems.")
                .define("abandonedVillageSpiders", true);
        SPEC = builder.build();
    }
}
