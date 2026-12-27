package vulgate;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.electronwill.nightconfig.toml.TomlParser;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class TunedConfigs {
    private static final String SEEN = "vulgate_configs_seen";
    private static final int SHOWN = 6;
    private static final String NML = "nomansland-common.toml";
    private static final Pattern SECTION = Pattern.compile("\\s*\\[(.+)]\\s*");
    private static final Pattern ENABLED = Pattern.compile("(\\s*\\w+\\s*=\\s*)true(\\s*(?:#.*)?)");
    private static final JsonObject TUNED = load();

    private static boolean disabledBiomes;

    private record Difference(String file, String key, String value, String tuned) {}

    private TunedConfigs() {}

    private static JsonObject load() {
        try (Reader reader = new InputStreamReader(TunedConfigs.class.getResourceAsStream("/tuned_configs.json"), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Path path(String file) {
        return FMLPaths.CONFIGDIR.get().resolve(file);
    }

    static void writeMissing() {
        for (Map.Entry<String, JsonElement> e : TUNED.entrySet()) {
            Path path = path(e.getKey());
            if (Files.exists(path)) continue;
            JsonObject values = e.getValue().getAsJsonObject();
            try {
                Files.createDirectories(path.getParent());
                Files.writeString(path, e.getKey().endsWith(".toml") ? toml(values) : new GsonBuilder().setPrettyPrinting().create().toJson(values));
                Vulgate.LOGGER.info("Created {}", e.getKey());
            } catch (IOException ex) {
                Vulgate.LOGGER.error("Couldn't create {}", e.getKey(), ex);
            }
        }
    }

    static void disableBiomes() {
        try {
            List<String> lines = new ArrayList<>(Files.readAllLines(path(NML)));
            String section = "";
            for (int i = 0; i < lines.size(); i++) {
                Matcher header = SECTION.matcher(lines.get(i));
                if (header.matches()) section = header.group(1);
                Matcher value = ENABLED.matcher(lines.get(i));
                if (!section.equals("biomes") || !value.matches()) continue;
                lines.set(i, value.group(1) + "false" + value.group(2));
                disabledBiomes = true;
            }
            if (!disabledBiomes) return;
            Files.write(path(NML), lines);
            Vulgate.LOGGER.warn("No Man's Land biomes were on in {}, turned them off", NML);
        } catch (IOException e) {
            Vulgate.LOGGER.error("Couldn't turn off biomes in {}", NML, e);
        }
    }

    private static String toml(JsonObject values) {
        StringBuilder out = new StringBuilder();
        values.entrySet().forEach(section -> {
            out.append('[').append(section.getKey()).append("]\n");
            section.getValue().getAsJsonObject().entrySet().forEach(v -> out.append(v.getKey()).append(" = ").append(v.getValue()).append('\n'));
        });
        return out.toString();
    }

    private static JsonObject read(String file) throws IOException {
        try (Reader reader = Files.newBufferedReader(path(file))) {
            return file.endsWith(".toml") ? json(new TomlParser().parse(reader)) : JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    private static JsonObject json(UnmodifiableConfig config) {
        JsonObject out = new JsonObject();
        config.valueMap().forEach((key, value) -> {
            if (value instanceof UnmodifiableConfig c) out.add(key, json(c));
            else if (value instanceof Boolean b) out.addProperty(key, b);
            else if (value instanceof Number n) out.addProperty(key, n);
        });
        return out;
    }

    private static List<Difference> differences() {
        List<Difference> out = new ArrayList<>();
        for (Map.Entry<String, JsonElement> e : TUNED.entrySet()) {
            try {
                compare(e.getKey(), "", e.getValue().getAsJsonObject(), read(e.getKey()), out);
            } catch (IOException | RuntimeException ex) {
                Vulgate.LOGGER.warn("Couldn't read {}", e.getKey(), ex);
            }
        }
        return out;
    }

    private static void compare(String file, String prefix, JsonObject tuned, JsonObject actual, List<Difference> out) {
        for (Map.Entry<String, JsonElement> e : tuned.entrySet()) {
            JsonElement value = actual.get(e.getKey());
            if (value == null) continue;
            String key = prefix + e.getKey();
            if (e.getValue().isJsonObject()) {
                if (value.isJsonObject()) compare(file, key + ".", e.getValue().getAsJsonObject(), value.getAsJsonObject(), out);
            } else if (!same(e.getValue().getAsJsonPrimitive(), value)) {
                out.add(new Difference(file, key, value.toString(), e.getValue().toString()));
            }
        }
    }

    private static boolean same(JsonPrimitive tuned, JsonElement value) {
        if (tuned.isNumber() && value instanceof JsonPrimitive p && p.isNumber()) return Math.abs(tuned.getAsDouble() - p.getAsDouble()) < 1.0E-4;
        return tuned.equals(value);
    }

    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.server.isDedicatedServer() && !player.hasPermissions(2)) return;
        if (disabledBiomes) {
            disabledBiomes = false;
            player.sendSystemMessage(Component.translatable("vulgate.configs.biomes", NML).withStyle(ChatFormatting.YELLOW));
        }
        List<Difference> differences = differences();
        CompoundTag data = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        int hash = differences.hashCode();
        if (differences.isEmpty() || data.contains(SEEN) && data.getInt(SEEN) == hash) return;
        data.putInt(SEEN, hash);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, data);

        player.sendSystemMessage(Component.translatable("vulgate.configs.differ").withStyle(ChatFormatting.YELLOW));
        for (int i = 0; i < differences.size(); i++) {
            Difference d = differences.get(i);
            Vulgate.LOGGER.warn("{}: {} is {}, meant to be {}", d.file, d.key, d.value, d.tuned);
            if (i < SHOWN) player.sendSystemMessage(Component.translatable("vulgate.configs.entry", d.file, d.key, d.value, d.tuned).withStyle(ChatFormatting.GRAY));
        }
        if (differences.size() > SHOWN) player.sendSystemMessage(Component.translatable("vulgate.configs.more", differences.size() - SHOWN).withStyle(ChatFormatting.GRAY));
    }
}
