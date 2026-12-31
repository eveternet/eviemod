package dev.eviemod.paintbrush;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class MeterRewardTest {
    @Test void usesFullRequirementEvenWhenProgressExceedsIt() {
        var reward = MeterReward.parse("Sven Packmaster RNG Meter", List.of("Slayer XP: 2,460/12,857"));
        assertEquals(7.00, reward.ratio(new SkyblockerPrices.Quote("BUNDLE", 90_000)), .005);
        assertEquals(12_857, MeterReward.parse("Sven Packmaster RNG Meter", List.of("Slayer XP: 20k/12,857")).required());
        assertEquals(1_500_000, MeterReward.parse("Crystal Nucleus RNG Meter", List.of("Nucleus XP: 0/1.5M")).required());
    }

    @Test void usesHighestListedTierOnce() {
        var reward = MeterReward.parse("Revenant Horror RNG Meter",
            List.of("Tier V amount: 3", "Tier II amount: 1", "Slayer XP: 0/100"));
        assertEquals(6, reward.ratio(new SkyblockerPrices.Quote("FOUL_FLESH", 200)));
    }

    @Test void deductsChestOnceAndSkipsUnknowns() {
        var lore = List.of("Appears In: Bedrock Chest", "Dungeon Score: 489,850/75,000");
        var reward = MeterReward.parse("(1/2) Catacombs (F7) RNG Meter", lore);
        assertEquals(100, reward.ratio(new SkyblockerPrices.Quote("NECRON_HANDLE", 107_500_000)));
        assertEquals(-100, reward.ratio(new SkyblockerPrices.Quote("IMPLOSION_SCROLL", 42_500_000)));
        assertTrue(Double.isNaN(reward.ratio(new SkyblockerPrices.Quote("UNKNOWN", 123))));
        assertNull(MeterReward.parse("Catacombs RNG Meter", lore));
        assertNull(MeterReward.parse("Catacombs (M7) RNG Meter", List.of(lore.getLast())));
    }

    @Test void malformedLore() {
        for (String line : List.of("Slayer XP: 100/0", "Slayer XP: 100/1,23", "Stored Dungeon Score: 0/100"))
            assertNull(MeterReward.parse("Slayer RNG Meter", List.of(line)));
    }

    @Test void settingsAreIndependentAndOptIn(@TempDir Path dir) throws Exception {
        Path path = dir.resolve("settings.json");
        Files.writeString(path, "{}");
        var store = new ModSettings(path);
        store.load();
        assertFalse(store.values().rngTooltip);
        assertFalse(store.values().rngHighlight);
        var draft = store.values().copy();
        draft.rngHighlight = true;
        store.save(draft);
        store.load();
        assertTrue(store.values().rngHighlight);
        assertFalse(store.values().rngTooltip);
    }
}
