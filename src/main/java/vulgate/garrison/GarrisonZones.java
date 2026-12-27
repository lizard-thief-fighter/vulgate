package vulgate.garrison;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.biome.MobSpawnSettings;

public final class GarrisonZones extends SimpleJsonResourceReloadListener {
    public enum Population { NONE, NORMAL, LARGE }

    public record Entry(GarrisonMob mob, int weight, int min, int max, int limit) {}

    public static final class Zone {
        public final String name;
        public final Population population;
        public final List<Entry> entries;
        private final List<String> templates;
        private List<MobSpawnSettings.SpawnerData> spawners;

        private Zone(String name, Population population, List<String> templates, List<Entry> entries) {
            this.name = name;
            this.population = population;
            this.templates = templates;
            this.entries = entries;
        }

        public int target(GarrisonConfig.Settings settings) {
            return switch (population) {
                case NONE -> 0;
                case NORMAL -> settings.normal();
                case LARGE -> settings.large();
            };
        }

        List<MobSpawnSettings.SpawnerData> spawners() {
            if (spawners == null) {
                List<MobSpawnSettings.SpawnerData> list = new ArrayList<>();
                List<EntityType<?>> done = new ArrayList<>();
                for (Entry entry : entries) {
                    EntityType<?> type = entry.mob.type();
                    if (done.contains(type)) continue;
                    done.add(type);
                    int weight = 0, min = entry.min, max = entry.max;
                    for (Entry other : entries) {
                        if (other.mob.type() != type) continue;
                        weight += other.weight;
                        min = Math.min(min, other.min);
                        max = Math.max(max, other.max);
                    }
                    list.add(new MobSpawnSettings.SpawnerData(type, weight, min, max));
                }
                spawners = list;
            }
            return spawners;
        }

        boolean rollGarrison(RandomSource random) {
            int garrison = weight(GarrisonMob.GARRISON_SKELETON), bow = weight(GarrisonMob.BOW_SKELETON);
            return garrison > 0 && random.nextInt(garrison + bow) < garrison;
        }

        private int weight(GarrisonMob mob) {
            return entries.stream().filter(e -> e.mob == mob).mapToInt(Entry::weight).sum();
        }
    }

    private static volatile List<Zone> zones = List.of();

    public GarrisonZones() {
        super(new Gson(), "garrison_zones");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        List<Zone> loaded = new ArrayList<>();
        files.forEach((id, element) -> {
            try {
                JsonObject json = element.getAsJsonObject();
                List<String> templates = new ArrayList<>();
                GsonHelper.getAsJsonArray(json, "templates").forEach(t -> templates.add(t.getAsString()));
                List<Entry> entries = new ArrayList<>();
                for (JsonElement spawn : GsonHelper.getAsJsonArray(json, "spawns")) {
                    JsonObject s = spawn.getAsJsonObject();
                    GarrisonMob mob = GarrisonMob.byName(GsonHelper.getAsString(s, "mob"));
                    if (mob.type() == null) continue;
                    entries.add(new Entry(mob, GsonHelper.getAsInt(s, "weight"),
                            GsonHelper.getAsInt(s, "min", 1), GsonHelper.getAsInt(s, "max", 1),
                            GsonHelper.getAsInt(s, "limit", Integer.MAX_VALUE)));
                }
                Population population = Population.valueOf(GsonHelper.getAsString(json, "population").toUpperCase(Locale.ROOT));
                loaded.add(new Zone(id.getPath(), population, templates, entries));
            } catch (RuntimeException e) {
                LogUtils.getLogger().error("Bad garrison zone {}", id, e);
            }
        });
        zones = loaded;
    }

    @Nullable
    public static Zone forTemplate(ResourceLocation template) {
        String id = template.toString();
        Zone best = null;
        int bestScore = -1;
        for (Zone zone : zones) {
            for (String pattern : zone.templates) {
                boolean prefix = pattern.endsWith("/");
                if (prefix ? id.startsWith(pattern) : id.equals(pattern)) {
                    int score = prefix ? pattern.length() : Integer.MAX_VALUE;
                    if (score > bestScore) {
                        bestScore = score;
                        best = zone;
                    }
                }
            }
        }
        return best;
    }
}
