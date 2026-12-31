package vulgate;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class NmlBiomes {
    private static final String FILE = "nomansland-common.toml";
    private static final Pattern SECTION = Pattern.compile("\\s*\\[(.+)]\\s*");
    private static final Pattern ENABLED = Pattern.compile("(\\s*\\w+\\s*=\\s*)true(\\s*(?:#.*)?)");

    private static boolean disabled;

    private NmlBiomes() {}

    static void disable() {
        Path path = FMLPaths.CONFIGDIR.get().resolve(FILE);
        try {
            if (Files.exists(path)) turnOff(path);
            else create(path);
        } catch (IOException e) {
            Vulgate.LOGGER.error("Couldn't turn off biomes in {}", FILE, e);
        }
    }

    private static void create(Path path) throws IOException {
        Files.createDirectories(path.getParent());
        try (InputStream in = NmlBiomes.class.getResourceAsStream("/" + FILE)) {
            Files.copy(in, path);
        }
        Vulgate.LOGGER.info("Created {}", FILE);
    }

    private static void turnOff(Path path) throws IOException {
        List<String> lines = new ArrayList<>(Files.readAllLines(path));
        String section = "";
        for (int i = 0; i < lines.size(); i++) {
            Matcher header = SECTION.matcher(lines.get(i));
            if (header.matches()) section = header.group(1);
            Matcher value = ENABLED.matcher(lines.get(i));
            if (!section.equals("biomes") || !value.matches()) continue;
            lines.set(i, value.group(1) + "false" + value.group(2));
            disabled = true;
        }
        if (!disabled) return;
        Files.write(path, lines);
        Vulgate.LOGGER.warn("No Man's Land biomes were on in {}, turned them off", FILE);
    }

    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!disabled || !(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.server.isDedicatedServer() && !player.hasPermissions(2)) return;
        disabled = false;
        player.sendSystemMessage(Component.translatable("vulgate.configs.biomes", FILE).withStyle(ChatFormatting.YELLOW));
    }
}
