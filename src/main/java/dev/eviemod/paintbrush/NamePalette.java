package dev.eviemod.paintbrush;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;

final class NamePalette {
    // Vanilla formatting codes 0–f, in the order used by text.code.0–15.
    static final List<TextColor> COLORS = List.of(
        TextColor.BLACK, TextColor.DARK_BLUE, TextColor.DARK_GREEN, TextColor.DARK_AQUA,
        TextColor.DARK_RED, TextColor.DARK_PURPLE, TextColor.GOLD, TextColor.GRAY,
        TextColor.DARK_GRAY, TextColor.BLUE, TextColor.GREEN, TextColor.AQUA,
        TextColor.RED, TextColor.LIGHT_PURPLE, TextColor.YELLOW, TextColor.WHITE);
    private static volatile Map<String, TextColor> overrides = Map.of();

    static void register() {
        ResourceLoader.get(PackType.CLIENT_RESOURCES).registerReloadListener(
            Identifier.fromNamespaceAndPath("eviemod", "name_palette"), (ResourceManagerReloadListener) manager -> {
                var file = manager.getResource(Identifier.withDefaultNamespace("optifine/color.properties"));
                overrides = Map.of();
                if (file.isEmpty()) return;
                try (var reader = file.get().openAsReader()) {
                    var properties = new Properties();
                    properties.load(reader);
                    overrides = parse(properties);
                } catch (IOException | IllegalArgumentException ignored) {
                    // An unreadable optional pack palette leaves vanilla colours intact.
                }
            });
    }

    static Map<String, TextColor> parse(Properties properties) {
        var result = new HashMap<String, TextColor>();
        for (int i = 0; i < COLORS.size(); i++) {
            Integer rgb = ColorOverrides.parseHex(properties.getProperty("text.code." + i, "").trim());
            if (rgb != null) result.put(COLORS.get(i).serialize(), TextColor.fromRgb(rgb));
        }
        return Map.copyOf(result);
    }

    static TextColor resolve(TextColor preset) {
        return overrides.getOrDefault(preset.serialize(), preset);
    }
}
