package dev.eviemod.features.slayer;

import java.util.List;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;

final class SvenEncounter {
    static boolean bossName(String name) {
        return plain(name).contains("Packmaster Soul");
    }

    private static final Pattern OWNER = Pattern.compile("([a-zA-Z0-9_]{1,16})'s? SLAYER BOSS");

    static String plain(String text) { return ChatFormatting.stripFormatting(text).strip(); }

    static boolean activeSidebar(String title, List<String> lines) {
        String name = plain(title);
        if (!name.equals("SKYBLOCK") && !name.equals("SKYBLOCK CO-OP")) return false;
        boolean tier = false, fighting = false;
        for (String line : lines) {
            switch (plain(line)) {
                case "Packmaster Soul V", "Sven Packmaster V" -> tier = true;
                case "Slay the boss!" -> fighting = true;
            }
        }
        return tier && fighting;
    }

    static String owner(String name) {
        var match = OWNER.matcher(plain(name));
        return match.matches() ? match.group(1) : null;
    }

}
