package dev.eviemod.features.slayer;

import java.util.List;

enum SlayerQuest {
    REVENANT("Revenant Horror", "Atoned Horror"),
    TARANTULA("Tarantula Broodfather", "Conjoined Brood"),
    WOLF("Sven Packmaster"),
    WOLF_V("Packmaster Soul"),
    VOIDGLOOM("Voidgloom Seraph"),
    VAMPIRE("Riftstalker Bloodfiend", "Bloodfiend"),
    INFERNO("Inferno Demonlord", "ⓉⓎⓅⒽⓄⒺⓊⓈ", "ⓆⓊⒶⓏⒾⒾ");

    private final String[] names;

    SlayerQuest(String... names) { this.names = names; }

    boolean matchesLabel(String text) {
        for (String name : names) if (text.contains(name)) return true;
        return false;
    }

    static SlayerQuest active(String title, List<String> rows) {
        String name = SvenEncounter.plain(title);
        if (!name.equals("SKYBLOCK") && !name.equals("SKYBLOCK CO-OP")) return null;
        boolean fighting = false;
        SlayerQuest found = null;
        for (String row : rows) {
            String line = SvenEncounter.plain(row);
            if (line.equals("Slay the boss!")) fighting = true;
            int space = line.lastIndexOf(' ');
            if (space < 0) continue;
            String tier = line.substring(space + 1);
            if (!List.of("I", "II", "III", "IV", "V").contains(tier)) continue;
            String boss = line.substring(0, space);
            for (var quest : values()) {
                if (!boss.equals(quest.names[0])) continue;
                if (found != null || (quest == WOLF_V && !tier.equals("V"))) return null;
                found = quest == WOLF && tier.equals("V") ? WOLF_V : quest;
            }
        }
        return fighting ? found : null;
    }
}
