package dev.eviemod.features.slayer;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SvenEncounterTest {
    @Test void requiresTierFiveAndAnActiveBossOnTheSkyblockSidebar() {
        assertEquals(SlayerQuest.WOLF_V, SlayerQuest.active("§aSKYBLOCK CO-OP", List.of(" Sven Packmaster V", "Slay the boss!")));
        assertEquals(SlayerQuest.WOLF_V, SlayerQuest.active("SKYBLOCK", List.of("Slay the boss!", "Packmaster Soul V")));
        assertNull(SlayerQuest.active("SKYBLOCK", List.of("Packmaster Soul V")));
        assertEquals(SlayerQuest.WOLF, SlayerQuest.active("SKYBLOCK", List.of("Sven Packmaster IV", "Slay the boss!")));
        assertNull(SlayerQuest.active("BED WARS", List.of("Sven Packmaster V", "Slay the boss!")));
    }

    @Test void recognizesDecoratedBossAndChiefNames() {
        assertTrue(SvenEncounter.bossName("§8[Lv512] \uE071\uE078 ☠ Packmaster Soul 39.6M/60M❤"));
        assertTrue(SvenEncounter.bossName("☠ Packmaster Soul"));
        assertFalse(SvenEncounter.bossName("[Lv120] \uE071\uE078 Restless Spirit 125k/125k❤"));
        assertEquals(ChiefType.WARRIOR, ChiefType.fromName("[Lv356]  ☠ Warrior Wolf 2.3M/4M❤"));
        assertEquals(ChiefType.RANGER, ChiefType.fromName("[Lv356] \uE071\uE078 ☠ Ranger Wolf 8M/8M\uE010"));
        assertEquals(ChiefType.EXPLOSIVE, ChiefType.fromName("☠ Explosive Wolf 0/8M❤"));
        assertEquals(ChiefType.HOWLING, ChiefType.fromName("Howling Wolf"));
        assertNull(ChiefType.fromName("Sven Alpha"));
    }

    @Test void requiresTheLocalOwnerLabel() {
        assertEquals("Eve", SvenEncounter.owner("§cEve's SLAYER BOSS"));
        assertEquals("James", SvenEncounter.owner("James' SLAYER BOSS"));
        assertNotEquals("Eve", SvenEncounter.owner("LittleEve's SLAYER BOSS"));
        assertNull(SvenEncounter.owner("Eve summoned a boss"));
    }

    @Test void recognizesSlayerQuestsAndRejectsConflictingRows() {
        assertEquals(SlayerQuest.INFERNO, SlayerQuest.active("SKYBLOCK", List.of("§cInferno Demonlord IV", "Slay the boss!")));
        assertNull(SlayerQuest.active("SKYBLOCK", List.of("Inferno Demonlord IV", "Sven Packmaster I", "Slay the boss!")));
        assertTrue(SlayerQuest.INFERNO.matchesLabel("☠ ⓆⓊⒶⓏⒾⒾ 10M❤"));
        assertTrue(SlayerQuest.REVENANT.matchesLabel("☠ Atoned Horror"));
        assertTrue(SlayerQuest.TARANTULA.matchesLabel("Conjoined Brood"));
    }

    @Test void colorsFollowOnlyRecognizedTimerAttunements() {
        assertEquals(0, SlayerHitboxes.color("§8ASHEN 02:45", true));
        assertEquals(0xFFFFFF, SlayerHitboxes.color("SPIRIT 02:44", true));
        assertEquals(0xFFFF00, SlayerHitboxes.color("AURIC ♨ 01:40", true));
        assertEquals(0x00FFFF, SlayerHitboxes.color("CRYSTAL 00:30", true));
        assertEquals(0x00FFFF, SlayerHitboxes.color("00:30", false));
        assertEquals(-1, SlayerHitboxes.color("ASHEN", true));
        assertEquals(-1, SlayerHitboxes.color("UNKNOWN 00:30", true));
        assertEquals(-1, SlayerHitboxes.color("00:30", true));
    }
}
