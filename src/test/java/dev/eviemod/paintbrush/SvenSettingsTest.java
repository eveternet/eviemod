package dev.eviemod.paintbrush;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class SvenSettingsTest {
    @TempDir Path directory;

    @Test void solverRequiresExplicitOptInEvenAfterColorChange() throws IOException {
        Path path = directory.resolve("settings.json");
        var store = new ModSettings(path);
        store.load();
        assertFalse(store.values().features.skyblock.slayerHitboxes);
        assertFalse(store.values().features.skyblock.svenSolver);
        Files.writeString(path, "{\"features\":{\"skyblock\":{\"noBarrierEffects\":true}}}");
        store.load();
        var draft = store.values().copy();
        draft.features.skyblock.svenColor = 0x123456;
        store.save(draft);
        store.load();
        assertFalse(store.values().features.skyblock.slayerHitboxes);
        assertFalse(store.values().features.skyblock.svenSolver);
        assertTrue(store.values().features.skyblock.noBarrierEffects);
        draft = store.values().copy();
        draft.features.skyblock.svenSolver = true;
        store.save(draft);
        store.load();
        assertTrue(store.values().features.skyblock.svenSolver);
        assertFalse(store.values().features.skyblock.slayerHitboxes);
        draft = store.values().copy();
        draft.features.skyblock.slayerHitboxes = true;
        store.save(draft);
        store.load();
        assertTrue(store.values().features.skyblock.slayerHitboxes);
        assertEquals(0x123456, store.values().features.skyblock.svenColor);
        store.save(new ModSettings.Values());
        store.load();
        assertFalse(store.values().features.skyblock.slayerHitboxes);
        assertFalse(store.values().features.skyblock.svenSolver);
    }

    @Test void malformedSettingsStayUntouched() throws IOException {
        Path path = directory.resolve("settings.json");
        for (String field : new String[]{"\"slayerHitboxes\":1", "\"svenSolver\":\"true\"", "\"svenColor\":-1", "\"svenColor\":2.5"}) {
            String json = "{\"features\":{\"skyblock\":{" + field + "}}}";
            Files.writeString(path, json);
            var store = new ModSettings(path);
            assertThrows(IOException.class, store::load);
            assertThrows(IOException.class, () -> store.save(new ModSettings.Values()));
            assertEquals(json, Files.readString(path));
        }
    }
}
