package vulgate.garrison;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class GarrisonConfig {
    private GarrisonConfig() {}

    static final ModConfigSpec SPEC;
    private static final ModConfigSpec.BooleanValue MANAGER;
    private static final ModConfigSpec.IntValue INTERVAL, RANGE, MIN_DISTANCE, NORMAL, LARGE, MAX_MOBS, PER_CHECK,
            REFILL_MIN, REFILL_MAX, MAX_LIGHT;
    static final ModConfigSpec.DoubleValue GEAR_DROP_CHANCE;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("Keeps trial chambers populated even when nearby caves fill the monster cap.").push("population");
        MANAGER = b.define("enabled", true);
        INTERVAL = b.comment("Ticks between checks.").defineInRange("checkIntervalTicks", 100, 1, 12000);
        RANGE = b.comment("A room is managed while a player is this close to it.").defineInRange("activationRange", 96, 16, 128);
        MIN_DISTANCE = b.comment("Never spawn closer than this to any player.").defineInRange("minPlayerDistance", 24, 0, 96);
        NORMAL = b.defineInRange("mobsPerNormalRoom", 1, 0, 16);
        LARGE = b.defineInRange("mobsPerLargeRoom", 3, 0, 32);
        MAX_MOBS = b.comment("Cap on garrison mobs in all managed rooms together.").defineInRange("maxMobs", 24, 0, 256);
        PER_CHECK = b.defineInRange("maxSpawnsPerCheck", 4, 1, 64);
        REFILL_MIN = b.comment("A cleared room refills over a time between these two.").defineInRange("refillMinSeconds", 300, 0, 7200);
        REFILL_MAX = b.defineInRange("refillMaxSeconds", 600, 0, 7200);
        MAX_LIGHT = b.comment("Brightest spot the manager spawns in.").defineInRange("maxLight", 7, 0, 15);
        b.pop();
        GEAR_DROP_CHANCE = b.comment("Drop chance of each piece of garrison skeleton gear.")
                .defineInRange("garrisonGearDropChance", 0.03, 0.0, 1.0);
        SPEC = b.build();
    }

    public record Settings(int range, int minDistance, int normal, int large, int maxMobs, int perCheck,
                           int refillMinTicks, int refillMaxTicks, int maxLight) {}

    static boolean managerEnabled() {
        return MANAGER.get();
    }

    static int interval() {
        return INTERVAL.get();
    }

    public static Settings settings() {
        return new Settings(RANGE.get(), MIN_DISTANCE.get(), NORMAL.get(), LARGE.get(), MAX_MOBS.get(), PER_CHECK.get(),
                REFILL_MIN.get() * 20, REFILL_MAX.get() * 20, MAX_LIGHT.get());
    }
}
