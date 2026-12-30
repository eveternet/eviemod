package dev.eviemod.features.slayer;

import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;

final class SvenEncounter {
    static boolean bossName(String name) {
        return plain(name).contains("Packmaster Soul");
    }

    private static final Pattern OWNER = Pattern.compile("([a-zA-Z0-9_]{1,16})'s? SLAYER BOSS");

    static String plain(String text) { return ChatFormatting.stripFormatting(text).strip(); }

    static String owner(String name) {
        var match = OWNER.matcher(plain(name));
        return match.matches() ? match.group(1) : null;
    }

}
