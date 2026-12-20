package dev.eviemod.paintbrush;

import java.nio.file.Path;
import java.util.*;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class NameDocumentTest {
    @TempDir Path directory;
    private List<Style> styles(NameDocument doc) {
        var list = new ArrayList<Style>();
        doc.styled().render(Style.EMPTY).visit((s, text) -> { text.codePoints().forEach(cp -> list.add(s)); return Optional.empty(); }, Style.EMPTY);
        return list;
    }
    @Test void togglesOnlyHighlightedCharactersInEitherDirection() {
        var doc = new NameDocument(StyledName.plain("Hello world"));
        doc.toggle(5, 0, 0);
        assertTrue(styles(doc).subList(0, 5).stream().allMatch(Style::isBold));
        assertTrue(styles(doc).subList(5, 11).stream().noneMatch(Style::isBold));
        doc.toggle(1, 4, 1);
        assertFalse(styles(doc).getFirst().isItalic()); assertTrue(styles(doc).get(2).isItalic());
        doc.toggle(0, 5, 0);
        assertTrue(styles(doc).stream().noneMatch(Style::isBold));
        doc.toggle(4, 4, 2);
        assertTrue(styles(doc).stream().noneMatch(Style::isObfuscated));
    }
    @Test void appliesGradientOnlyToSelectedUnicodeCodePoints() {
        var doc = new NameDocument(StyledName.plain("A😀BCZ"));
        doc.color(1, 5, 0xff0000, 0x0000ff);
        var s = styles(doc);
        assertNull(s.get(0).getColor()); assertNull(s.get(4).getColor());
        assertEquals(0xff0000, s.get(1).getColor().getValue());
        assertEquals(0x800080, s.get(2).getColor().getValue());
        assertEquals(0x0000ff, s.get(3).getColor().getValue());
        assertEquals("A😀BCZ", doc.styled().render(Style.EMPTY).getString());
    }
    @Test void editingPreservesFormattingOnUnchangedCharacters() {
        var doc = new NameDocument(StyledName.plain("red blue"));
        doc.toggle(4, 8, 0);
        doc.edit("red green blue");
        assertTrue(styles(doc).subList(10, 14).stream().allMatch(Style::isBold));
        assertTrue(styles(doc).subList(0, 10).stream().noneMatch(Style::isBold));
        doc.edit("blue");
        assertTrue(styles(doc).stream().allMatch(Style::isBold));
        doc.edit(""); assertNull(doc.styled());
        doc.edit("new"); assertTrue(styles(doc).stream().noneMatch(Style::isBold));
    }
    @Test void segmentedStylesAndSpacesSurviveSavingAndReload() throws Exception {
        var doc = new NameDocument(StyledName.plain("a b"));
        doc.toggle(1, 2, 2); doc.toggle(2, 3, 4);
        var store = new NameOverrides(directory.resolve("names.json")); UUID id = UUID.randomUUID();
        store.setStyle(id, doc.styled()); store.load();
        var loaded = new NameDocument(store.getStyle(id));
        assertEquals(styles(doc), styles(loaded));
        assertEquals("a b", loaded.text());
    }
    @Test void migratesWholeNameGradientIntoEditableCharacters() {
        var old = new StyledName("ABC", 0xff0000, 0x0000ff, true, true, false, false, false);
        var doc = new NameDocument(old); doc.toggle(1, 2, 0);
        assertTrue(styles(doc).get(0).isBold()); assertFalse(styles(doc).get(1).isBold());
        assertEquals(0x800080, styles(doc).get(1).getColor().getValue());
    }

    @Test void defaultFollowsNestedItemColourAndRestoresOnlyTheSelection() {
        var original = Component.empty().append(" ").append(Component.literal("Epic").withStyle(Style.EMPTY.withColor(TextColor.DARK_PURPLE)));
        var doc = new NameDocument(null);
        doc.edit("A😀B");
        doc.toggle(0, 4, 0);
        assertSame(TextColor.DARK_PURPLE, doc.styled().renderOver(original).getSiblings().getFirst().getStyle().getColor());
        doc.preset(0, 4, TextColor.RED);
        doc.preset(3, 1, null);
        var parts = doc.styled().renderOver(original).getSiblings();
        assertSame(TextColor.RED, parts.getFirst().getStyle().getColor());
        assertSame(TextColor.DARK_PURPLE, parts.get(1).getStyle().getColor());
        assertTrue(parts.get(1).getStyle().isBold());
        assertSame(TextColor.RED, parts.getLast().getStyle().getColor());
        assertNull(doc.styled().renderOver(Component.literal("Plain")).getSiblings().get(1).getStyle().getColor());
    }

    @Test void vanillaAndEqualHexStayDistinctAcrossEditsAndReloads() {
        for (var color : NamePalette.COLORS) {
            var doc = new NameDocument(StyledName.plain("AB"));
            doc.color(0, 2, color.getValue(), null);
            doc.preset(0, 2, color);
            doc.color(1, 2, color.getValue(), null);
            var saved = doc.styled().toJson();
            String token = saved.getAsJsonArray("segments").get(0).getAsJsonObject().get("start").getAsString();
            assertEquals(color.serialize(), token);
            assertNull(ColorOverrides.parseHex(token), "Older clients must reject the unsupported colour");
            var loaded = new NameDocument(StyledName.fromJson(saved));
            assertSame(color, loaded.styled().segments().getFirst().preset());
            assertEquals(color.getValue(), loaded.styled().segments().getLast().start());
            assertEquals(saved, loaded.styled().toJson());
        }
        var invalid = StyledName.plain("X").toJson();
        invalid.addProperty("start", "unknown");
        assertThrows(IllegalArgumentException.class, () -> StyledName.fromJson(invalid));
    }

    @Test void packOverridesOnlyValidVanillaCodes() {
        var pack = new Properties();
        pack.setProperty("text.code.5", "ef44cc");
        pack.setProperty("text.code.6", "bad");
        pack.setProperty("text.code.16", "000000");
        assertEquals(Map.of("dark_purple", TextColor.fromRgb(0xef44cc)), NamePalette.parse(pack));
    }
}
