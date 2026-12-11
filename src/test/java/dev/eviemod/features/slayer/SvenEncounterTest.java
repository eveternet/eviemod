package dev.eviemod.features.slayer;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SvenEncounterTest {
    @Test void requiresTierFiveAndAnActiveBossOnTheSkyblockSidebar() {
        assertTrue(SvenEncounter.activeSidebar("§aSKYBLOCK CO-OP", List.of(" Sven Packmaster V", "Slay the boss!")));
        assertTrue(SvenEncounter.activeSidebar("SKYBLOCK", List.of("Slay the boss!", "Packmaster Soul V")));
        assertFalse(SvenEncounter.activeSidebar("SKYBLOCK", List.of("Packmaster Soul V")));
        assertFalse(SvenEncounter.activeSidebar("SKYBLOCK", List.of("Sven Packmaster IV", "Slay the boss!")));
        assertFalse(SvenEncounter.activeSidebar("BED WARS", List.of("Sven Packmaster V", "Slay the boss!")));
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
}
