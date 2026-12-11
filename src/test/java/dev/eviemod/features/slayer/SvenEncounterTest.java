package dev.eviemod.features.slayer;

import java.util.List;
import java.util.Map;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static dev.eviemod.features.slayer.SvenEncounter.Role.*;
import static org.junit.jupiter.api.Assertions.*;

class SvenEncounterTest {
    private final SvenEncounter encounter = new SvenEncounter();
    private final Vec3 warrior = new Vec3(0, 10, 0);
    private final Vec3 ranger = new Vec3(7, 10, 0);
    private final Map<SvenEncounter.Role, Vec3> chiefs = Map.of(WARRIOR, warrior, RANGER, ranger);

    @Test void requiresTierFiveAndAnActiveBossOnTheSkyblockSidebar() {
        assertTrue(SvenEncounter.activeSidebar("§aSKYBLOCK CO-OP", List.of(" Sven Packmaster V", "Slay the boss!")));
        assertTrue(SvenEncounter.activeSidebar("SKYBLOCK", List.of("Slay the boss!", "Packmaster Soul V")));
        assertFalse(SvenEncounter.activeSidebar("SKYBLOCK", List.of("Packmaster Soul V")));
        assertFalse(SvenEncounter.activeSidebar("SKYBLOCK", List.of("Sven Packmaster IV", "Slay the boss!")));
        assertFalse(SvenEncounter.activeSidebar("BED WARS", List.of("Sven Packmaster V", "Slay the boss!")));
    }

    @Test void parsesOnlyEncounterLabelsAndExactOwners() {
        assertEquals(BOSS, SvenEncounter.role("§8[Lv487]  ☠ Packmaster Soul 28.4M/40M❤"));
        assertEquals(WARRIOR, SvenEncounter.role("[Lv356]  ☠ Warrior Wolf 2.3M/4M❤"));
        assertEquals(RANGER, SvenEncounter.role("[Lv356]  ☠ Ranger Wolf 8M/8M\uE010"));
        assertEquals(EXPLOSIVE, SvenEncounter.role("☠ Explosive Wolf 0/8M❤"));
        assertEquals(HOWLING, SvenEncounter.role("Howling Wolf"));
        assertNull(SvenEncounter.role("My Warrior Wolf Pet"));
        assertNull(SvenEncounter.role("Sven Alpha"));
        assertEquals("Eve", SvenEncounter.owner("§cEve's SLAYER BOSS"));
        assertEquals("James", SvenEncounter.owner("James' SLAYER BOSS"));
        assertNotEquals("Eve", SvenEncounter.owner("LittleEve's SLAYER BOSS"));
        assertNull(SvenEncounter.owner("Eve summoned a boss"));
    }

    @Test void waitsForEvidenceSwitchesHostsAndExpiresWithoutObservations() {
        assertNull(encounter.possessed(chiefs, warrior));
        assertNull(encounter.possessed(chiefs, warrior));
        assertEquals(WARRIOR, encounter.possessed(chiefs, warrior));
        encounter.particle(chiefs, ranger);
        assertEquals(WARRIOR, encounter.possessed(chiefs, ranger));
        assertEquals(RANGER, encounter.possessed(chiefs, ranger));
        for (int i = 0; i < 20; i++) encounter.possessed(chiefs, new Vec3(100, 10, 0));
        assertNull(encounter.possessed(chiefs, new Vec3(100, 10, 0)));
    }

    @Test void particlesUseThreeDimensionsAndAnUnambiguousChief() {
        var tied = Map.of(WARRIOR, warrior, RANGER, warrior);
        encounter.particle(tied, warrior);
        assertNull(encounter.possessed(tied, warrior));
        encounter.particle(chiefs, warrior.add(0, 3, 0));
        assertNull(encounter.possessed(chiefs, ranger.add(10, 0, 0)));
        encounter.particle(chiefs, warrior);
        assertEquals(WARRIOR, encounter.possessed(chiefs, ranger.add(10, 0, 0)));
    }

    @Test void stunnedRemovedOrReplacedChiefsAndNewPhasesLoseEvidence() {
        encounter.particle(chiefs, warrior);
        assertEquals(WARRIOR, encounter.possessed(chiefs, warrior));
        assertNull(encounter.possessed(Map.of(RANGER, ranger), warrior));
        assertNull(encounter.possessed(chiefs, warrior));
        encounter.particle(chiefs, warrior);
        encounter.forget(WARRIOR);
        assertNull(encounter.possessed(chiefs, warrior));
        encounter.particle(chiefs, warrior);
        encounter.clear();
        assertNull(encounter.possessed(chiefs, warrior));
    }
}
