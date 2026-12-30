package dev.eviemod.paintbrush;

import dev.eviemod.compat.ItemFixtures;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SkyblockerRarityRulesTest {
    @BeforeAll static void bootstrap() { ItemFixtures.bootstrap(); }
    private static ItemStack stack(String... lines) {
        var stack = new ItemStack(Items.DIAMOND);
        stack.set(DataComponents.LORE, new ItemLore(java.util.Arrays.stream(lines).map(Component::literal).map(c -> (Component)c).toList()));
        return stack;
    }
    private static ItemStack pet(String info) {
        var stack = stack("MYTHIC PET");
        stack.set(DataComponents.TOOLTIP_STYLE, Identifier.parse("hypixel_skyblock:divine"));
        var data = new CompoundTag(); data.putString("id", "PET"); data.putString("petInfo", info);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data)); return stack;
    }
    @Test void lorePrecedesStyleAndSearchesAboveTrailingMenuInstructions() {
        var stack = stack("EPIC SWORD", "LEGENDARY SWORD", "Click to inspect!", "");
        stack.set(DataComponents.TOOLTIP_STYLE, Identifier.parse("hypixel_skyblock:mythic"));
        assertEquals(ItemRarity.LEGENDARY, ItemRarity.read(stack));
        assertEquals(ItemRarity.UNCOMMON, ItemRarity.read(stack("UNCOMMON ACCESSORY")));
        assertEquals(ItemRarity.VERY_SPECIAL, ItemRarity.read(stack("VERY SPECIAL MEMENTO")));
        assertNull(ItemRarity.read(stack("RARE", "UNKNOWN")));
    }
    @Test void arbitraryNamesAndVanillaRarityDoNotCreateBackgrounds() {
        var stack = stack("Click to go back!");
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("LEGENDARY MENU"));
        stack.set(DataComponents.RARITY, net.minecraft.world.item.Rarity.EPIC);
        assertNull(ItemRarity.read(stack));
        stack.set(DataComponents.TOOLTIP_STYLE, Identifier.parse("minecraft:legendary"));
        assertNull(ItemRarity.read(stack));
    }
    @Test void hoppityPityMenuHasNoRarityDespiteColoredRarityMentions() {
        var stack = stack("Contains the following pity counters:",
            "§7- §d§lMYTHIC §aChocolate Rabbits", "§7- §b§lDIVINE §aChocolate Rabbits",
            "", "§eClick to view!");
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("Hoppity's Hunt Pity"));
        stack.set(DataComponents.TOOLTIP_STYLE, Identifier.parse("hypixel_skyblock:base"));
        assertNull(ItemRarity.read(stack));
    }
    @Test void paragonShardKeepsItsRarityAboveAppendedBazaarPrices() {
        var stack = stack("Slayer Discount I", "Grants a +0.5% discount on starting", "Slayer Quests.",
            "", "You can Syphon this shard from", "your Hunting Box.", "",
            "Right-click to send to Hunting Box!", "Shift Right-click to move all!", "",
            "§6§lLEGENDARY COMBAT SHARD §8(ID L54)",
            "Bazaar Buy Price: 1,633,025.9 Coins", "Bazaar Sell Price: 1,505,228.8 Coins");
        assertEquals(ItemRarity.LEGENDARY, ItemRarity.read(stack));
    }
    @Test void descriptiveMentionsDoNotActAsFootersOrOverrideRealRarity() {
        for (String mention : List.of("- MYTHIC Chocolate Rabbits", "DIVINE Chocolate Rabbits",
                "Find a LEGENDARY item", "Upgrade to MYTHIC", "RARE DROP!", "UNCOMMONLY",
                "- DIVINE CHOCOLATE RABBITS", "LEGENDARY SWORD: 5 coins")) {
            assertNull(ItemRarity.read(stack(mention)), mention);
            assertEquals(ItemRarity.RARE, ItemRarity.read(stack("RARE SWORD", mention)), mention);
        }
    }
    @Test void fullFootersSupportFormattingDecorationsAndMultiwordTypes() {
        for (var rarity : ItemRarity.values()) {
            String name = rarity.name().replace('_', ' ');
            assertEquals(rarity, ItemRarity.read(stack(name)));
            assertEquals(rarity, ItemRarity.read(stack("§6§la SHINY " + name + " DUNGEON BOOTS §ka")));
        }
        assertEquals(ItemRarity.RARE, ItemRarity.read(stack("RARE FISHING ROD")));
        assertEquals(ItemRarity.EPIC, ItemRarity.read(stack("EPIC REFORGE STONE")));
        var stack = stack();
        stack.set(DataComponents.LORE, new ItemLore(List.of(
            Component.literal("LEGENDARY ").withStyle(net.minecraft.ChatFormatting.GOLD)
                .append(Component.literal("COMBAT SHARD").withStyle(net.minecraft.ChatFormatting.BOLD))
                .append(Component.literal(" (ID L54)").withStyle(net.minecraft.ChatFormatting.DARK_GRAY)))));
        assertEquals(ItemRarity.LEGENDARY, ItemRarity.read(stack));
    }
    @Test void tooltipStyleUsesExactRarityIdentifiersOnly() {
        var stack = stack("Find a MYTHIC item");
        for (var rarity : ItemRarity.values()) {
            stack.set(DataComponents.TOOLTIP_STYLE,
                Identifier.parse("hypixel_skyblock:" + rarity.name().toLowerCase(java.util.Locale.ROOT)));
            assertEquals(rarity, ItemRarity.read(stack));
        }
        for (String path : List.of("base", "unknown", "not_rare", "legendary_menu", "menu/mythic")) {
            stack.set(DataComponents.TOOLTIP_STYLE, Identifier.parse("hypixel_skyblock:" + path));
            assertNull(ItemRarity.read(stack), path);
        }
        stack.set(DataComponents.TOOLTIP_STYLE, Identifier.parse("hypixel_skyblock:legendary"));
        stack.set(DataComponents.LORE, stack("UNKNOWN SWORD").get(DataComponents.LORE));
        assertNull(ItemRarity.read(stack));
    }
    @Test void validPetsOverrideLoreAndApplyTierBoost() {
        assertEquals(ItemRarity.RARE, ItemRarity.read(pet("{\"type\":\"SHEEP\",\"tier\":\"RARE\"}")));
        assertEquals(ItemRarity.EPIC, ItemRarity.read(pet("{\"type\":\"SHEEP\",\"tier\":\"RARE\",\"heldItem\":\"PET_ITEM_TIER_BOOST\"}")));
    }
    @Test void invalidPetsDoNotFallBackToLoreStyleOrMemory() {
        for (String value : List.of("", "{}", "null", "{", "{\"tier\":\"RARE\"}", "{\"type\":\"SHEEP\",\"tier\":\"BAD\"}")) {
            var stack = pet(value);
            assertNull(ItemRarity.read(stack));
            assertFalse(ItemRarity.missingMetadata(stack));
        }
    }
    @Test void releaseScopeExcludesLobbiesOtherGamesSingleplayerAndNoWorld() {
        assertTrue(SkyBlockSession.allowed(true, true, false, false));
        assertFalse(SkyBlockSession.allowed(true, false, false, false)); // forged HM API location
        assertFalse(SkyBlockSession.allowed(true, false, true, false)); // remote development server
        assertFalse(SkyBlockSession.allowed(false, true, false, false)); // Hypixel lobby
        assertFalse(SkyBlockSession.allowed(false, false, false, true));
        assertFalse(SkyBlockSession.allowed(true, true, false, true)); // no world / singleplayer
        assertTrue(SkyBlockSession.allowed(false, false, true, true)); // existing local fixtures
    }

    @Test void petMetadataLimitAllowsLargeValidRecordsButRejectsOversizedOnes() {
        String prefix = "{\"type\":\"SHEEP\",\"tier\":\"RARE\",\"skin\":\"";
        String atLimit = prefix + "a".repeat(ItemRarity.MAX_PET_INFO_LENGTH - prefix.length() - 2) + "\"}";
        assertEquals(ItemRarity.RARE, ItemRarity.read(pet(atLimit)));
        var oversized = pet(atLimit + " ");
        assertNull(ItemRarity.read(oversized));
        assertFalse(ItemRarity.missingMetadata(oversized)); // must not revive remembered rarity
        assertNull(ItemRarity.read(pet("x".repeat(ItemRarity.MAX_PET_INFO_LENGTH + 1))));
    }

    @Test void malformedAndNestedPetMetadataFailSafely() {
        for (String input : List.of("[]", "{\"type\":{},\"tier\":\"RARE\"}",
                "{\"type\":\"SHEEP\",\"tier\":[]}", "[".repeat(2000) + "0" + "]".repeat(2000)))
            assertNull(ItemRarity.read(pet(input)));
    }
}
