package dev.eviemod.paintbrush;

import dev.eviemod.compat.ItemFixtures;
import java.util.Map;
import java.util.HashMap;
import org.junit.jupiter.api.BeforeAll;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MeterPricesTest {
    @BeforeAll static void bootstrap() { ItemFixtures.bootstrap(); }

    @Test void blankRawIdUsesOnlyKnownExperimentRewards() {
        var prices = new MeterPrices(Map.of("TITANIC_EXP_BOTTLE", new MeterPrices.Product(5000, 6000),
            "ENCHANTMENT_POWER_6", new MeterPrices.Product(100, 200),
            "ENCHANTMENT_TRIPLE_STRIKE_5", new MeterPrices.Product(70, 80)), Map.of("", 9000.0), Map::of);
        var stack = new ItemStack(Items.EXPERIENCE_BOTTLE);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("Titanic Experience Bottle"));
        assertEquals(5000, prices.quote(stack, "(1/3) Experimentation Table RNG").coins());
        assertNull(prices.quote(stack, "Slayer RNG Meter"));
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("Power VI"));
        assertEquals(100, prices.quote(stack, "Experimentation Table RNG").coins());
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("Triple-Strike V"));
        assertEquals(70, prices.quote(stack, "Experimentation Table RNG").coins());
    }

    @Test void packmasterShardUsesItsOwnSellOrdersAndFullMeter() {
        var prices = new MeterPrices(Map.of(
            "SHARD_PACKMASTER", new MeterPrices.Product(1_844_101.2, 2_050_917.1),
            "SHARD_BURNINGSOUL", new MeterPrices.Product(400, 500)), Map.of(),
            () -> fail("Shards must never use generic auction prices"));
        var stack = new ItemStack(Items.PLAYER_HEAD);
        var tag = new CompoundTag();
        tag.putString("id", "ATTRIBUTE_SHARD");
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("Packmaster Shard"));
        String title = "Sven Packmaster RNG Meter";
        var reward = MeterReward.parse(title, java.util.List.of("Tier V amount: 1", "Slayer XP: 145,200/50,000"));
        assertEquals(36.882024, reward.ratio(prices.quote(stack, title)), .000001);

        stack.remove(DataComponents.CUSTOM_DATA);
        assertEquals("SHARD_PACKMASTER", prices.quote(stack, title).id());
        assertNull(prices.quote(stack, "Crystal Nucleus RNG Meter"));
        var attributes = new CompoundTag();
        attributes.putInt("attack_speed", 1);
        tag.put("attributes", attributes);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        assertEquals("SHARD_BURNINGSOUL", prices.quote(stack, "Inferno Demonlord RNG Meter").id());
        attributes.putInt("fragment_extract", 1);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        assertNull(prices.quote(stack, title));
        attributes.remove("attack_speed");
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        assertEquals("SHARD_PACKMASTER", prices.quote(stack, title).id());
        assertNull(new MeterPrices(Map.of(), Map.of(), Map::of).quote(stack, title));
    }

    @Test void mixedPageWaitsForAuctionSnapshotWithoutHidingTooltips() {
        var products = Map.of("IMPLOSION_SCROLL", new MeterPrices.Product(70_000_000, 71_000_000));
        var npc = Map.of("OTHER", 1.0);
        var pending = new MeterPrices(products, npc, Map::of);
        var stack = new ItemStack(Items.PAPER);
        var tag = new CompoundTag();
        String title = "Catacombs (F7) RNG Meter";
        tag.putString("id", "IMPLOSION_SCROLL");
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        assertEquals(70_000_000, pending.quote(stack, title).coins());
        assertTrue(pending.readyToRank());
        tag.putString("id", "NECRON_HANDLE");
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        assertNull(pending.quote(stack, title));
        assertFalse(pending.readyToRank());

        var loaded = new MeterPrices(products, npc, () -> Map.of("NECRON_HANDLE", 500_000_000.0));
        assertEquals(500_000_000, loaded.quote(stack, title).coins());
        assertTrue(loaded.readyToRank());
    }

    @Test void npcIsAFloorAndBazaarRewardsSkipAuctions() {
        var stack = new ItemStack(Items.PAPER);
        var tag = new CompoundTag();
        tag.putString("id", "TEST_REWARD");
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        var npc = Map.of("TEST_REWARD", 90_000.0);
        var prices = new MeterPrices(Map.of("TEST_REWARD", new MeterPrices.Product(80_000, 95_000)),
            npc, () -> fail("Bazaar item should not request auctions"));
        assertEquals(90_000, prices.quote(stack, "Slayer RNG Meter").coins());
        var bins = new MeterPrices(Map.of(), npc, () -> Map.of("TEST_REWARD", 120_000.0));
        assertEquals(120_000, bins.quote(stack, "Slayer RNG Meter").coins());
    }

    @Test void runeQuotesSeparateKindAndLevelAndSkipAmbiguousMetadata() {
        var prices = new MeterPrices(Map.of(), Map.of(), () -> Map.of(
            "RUNE", 1.0, "UNIQUE_RUNE", 2.0, "PESTILENCE_RUNE;1", 300.0,
            "PESTILENCE_RUNE;2", 800.0, "BLOOD_RUNE;1", 10.0));
        var stack = new ItemStack(Items.PAPER);
        var tag = new CompoundTag();
        var runes = new CompoundTag();
        tag.put("runes", runes);
        String title = "Revenant Horror RNG Meter";
        for (String raw : java.util.List.of("RUNE", "UNIQUE_RUNE")) {
            tag.putString("id", raw);
            runes.remove("BLOOD");
            runes.putInt("PESTILENCE", 1);
            stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
            assertEquals(300, prices.quote(stack, title).coins());
            runes.putInt("PESTILENCE", 2);
            stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
            assertEquals(800, prices.quote(stack, title).coins());
            runes.putInt("BLOOD", 1);
            stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
            assertNull(prices.quote(stack, title));
            runes.remove("PESTILENCE");
            stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
            assertEquals(10, prices.quote(stack, title).coins());
            runes.putInt("BLOOD", 0);
            assertEquals("", MeterPrices.itemId(tag));
        }
    }

    @Test void bookUsesBazaarLevelAndChestTableIdentity() {
        var stack = new ItemStack(Items.ENCHANTED_BOOK);
        var tag = new CompoundTag();
        tag.putString("id", "ENCHANTED_BOOK");
        var enchantments = new CompoundTag();
        enchantments.putInt("ultimate_bank", 1);
        tag.put("enchantments", enchantments);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        var prices = new MeterPrices(Map.of("ENCHANTMENT_ULTIMATE_BANK_1", new MeterPrices.Product(20, 30)),
            Map.of(), Map::of);
        assertEquals(new MeterPrices.Quote("ULTIMATE_BANK;1", 20), prices.quote(stack, "Catacombs (F1) RNG Meter"));
    }

    @Test void crystalSellOffersAreScopedAndRequireBothPrices() {
        var products = new HashMap<String, MeterPrices.Product>();
        var prices = new MeterPrices(products, Map.of(), Map::of);
        var stack = new ItemStack(Items.PAPER);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("Jasper Crystal"));
        String nucleus = "Crystal Nucleus RNG Meter";
        String corpses = "Frozen Corpses RNG Meter";
        products.put("PERFECT_JASPER_GEM", new MeterPrices.Product(1, 12_000_000));
        assertNull(prices.quote(stack, nucleus));
        products.put("FLAWLESS_JASPER_GEM", new MeterPrices.Product(1, 2_000_000));
        var reward = MeterReward.parse(nucleus, java.util.List.of("Nucleus XP: 0/10,000"));
        assertEquals(200, reward.ratio(prices.quote(stack, nucleus)));
        assertNull(prices.quote(stack, corpses));

        var tag = new CompoundTag();
        tag.putString("id", "ONYX_CRYSTAL");
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        products.put("PERFECT_ONYX_GEM", new MeterPrices.Product(1, 9_000_000));
        products.put("FLAWLESS_ONYX_GEM", new MeterPrices.Product(1, 2_000_000));
        assertEquals(-1_000_000, prices.quote(stack, corpses).coins());
        assertNull(prices.quote(stack, nucleus));
        products.put("PERFECT_ONYX_GEM", new MeterPrices.Product(1, 0));
        assertNull(prices.quote(stack, corpses));
    }
}
