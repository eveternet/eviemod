package dev.eviemod.features.slayer;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.world.phys.Vec3;

final class SvenEncounter {
    enum Role {
        BOSS("Packmaster Soul"), WARRIOR("Warrior Wolf"), RANGER("Ranger Wolf"),
        HOWLING("Howling Wolf"), EXPLOSIVE("Explosive Wolf");

        final String label;
        Role(String label) { this.label = label; }
    }

    private static final Pattern MOB = Pattern.compile(
        "(?:\\[Lv\\d+\\]\\s*)?(?:☠\\s*)?(Packmaster Soul|Warrior Wolf|Ranger Wolf|Howling Wolf|Explosive Wolf)"
            + "(?: ᛤ)?(?:\\s+[\\d.,]+[kKmMbB]?(?:/[\\d.,]+[kKmMbB]?)?[❤\uE010])?");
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

    static Role role(String name) {
        var match = MOB.matcher(plain(name));
        if (match.matches()) {
            for (Role role : Role.values()) if (role.label.equals(match.group(1))) return role;
        }
        return null;
    }

    private final Map<Role, Double> scores = new EnumMap<>(Role.class);
    private Role selected;

    void clear() { scores.clear(); selected = null; }

    void forget(Role role) {
        scores.remove(role);
        if (selected == role) selected = null;
    }

    void particle(Map<Role, Vec3> eligible, Vec3 point) {
        Role chief = nearest(eligible, point, false, 4.0);
        if (chief != null) scores.merge(chief, 4.0, Double::sum);
    }

    Role possessed(Map<Role, Vec3> eligible, Vec3 nameTag) {
        scores.keySet().retainAll(eligible.keySet());
        scores.replaceAll((role, score) -> score * 0.9);
        Role near = nearest(eligible, nameTag, true, 1.5 * 1.5);
        if (near != null) scores.merge(near, 1.5, Double::sum);

        // A target expires when its supporting evidence fades or two new candidates tie.
        if (scores.getOrDefault(selected, 0.0) <= 3.0) selected = null;
        double highest = 3.0;
        Role leader = null;
        for (var entry : scores.entrySet()) {
            double score = entry.getValue();
            if (score > highest) {
                highest = score;
                leader = entry.getKey();
            } else if (score == highest) {
                leader = null;
            }
        }
        if (leader != null && (selected == null || highest >= scores.get(selected) + 2.0)) selected = leader;
        return selected;
    }

    private static Role nearest(Map<Role, Vec3> eligible, Vec3 point, boolean horizontal, double radiusSquared) {
        Role nearest = null;
        double best = Double.POSITIVE_INFINITY;
        for (var entry : eligible.entrySet()) {
            Vec3 position = entry.getValue();
            double dx = position.x - point.x;
            double dz = position.z - point.z;
            double dy = horizontal ? 0 : position.y + 0.5 - point.y;
            double distance = dx * dx + dy * dy + dz * dz;
            if (distance > radiusSquared) continue;
            if (distance < best) {
                best = distance;
                nearest = entry.getKey();
            } else if (distance == best) {
                nearest = null;
            }
        }
        return nearest;
    }
}
