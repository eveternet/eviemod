package dev.eviemod.paintbrush;

import dev.eviemod.compat.ItemFixtures;
import java.util.Map;
import java.util.OptionalDouble;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SkyblockerPricesTest {
    static OptionalDouble market(ItemStack stack) {
        return stack.is(Items.EXPERIENCE_BOTTLE) ? OptionalDouble.of(5000) : OptionalDouble.empty();
    }

    static String neuName() { return ""; }
    static Map<String, Double> npc() { return Map.of("", 9000.0); }

    @Test void blankRawIdAllowsMarketFallbackButNeverMatchesNpc() throws Exception {
        ItemFixtures.bootstrap();
        var prices = new SkyblockerPrices(getClass().getDeclaredMethod("neuName"),
            getClass().getDeclaredMethod("market", ItemStack.class), null, getClass().getDeclaredMethod("npc"), null);
        var bottle = new ItemStack(Items.EXPERIENCE_BOTTLE);
        assertTrue(SkyBlockUuid.identity(bottle).id().isBlank());
        assertEquals(5000, prices.quote(bottle, "Experimentation Table RNG").coins());
        assertNull(prices.quote(new ItemStack(Items.PAPER), "Experimentation Table RNG"));
    }

    record Product(OptionalDouble buyPrice) {}
    record Table(Map<String, Product> data) {}

    @Test void crystalSellOffersAreScopedAndRequireBothPrices() throws Exception {
        ItemFixtures.bootstrap();
        var products = new java.util.HashMap<String, Product>();
        var prices = new SkyblockerPrices(getClass().getDeclaredMethod("neuName"),
            getClass().getDeclaredMethod("market", ItemStack.class), new Table(Map.of()), Table.class.getMethod("data"),
            new SkyblockerPrices.Bazaar(new Table(products), Product.class.getMethod("buyPrice")));
        var stack = new ItemStack(Items.PAPER);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("Jasper Crystal"));
        String nucleus = "Crystal Nucleus RNG Meter";
        String corpses = "Frozen Corpses RNG Meter";
        products.put("PERFECT_JASPER_GEM", new Product(OptionalDouble.of(12_000_000)));
        assertNull(prices.quote(stack, nucleus));
        products.put("FLAWLESS_JASPER_GEM", new Product(OptionalDouble.of(2_000_000)));
        var reward = MeterReward.parse(nucleus, java.util.List.of("Nucleus XP: 0/10,000"));
        assertEquals(200, reward.ratio(prices.quote(stack, nucleus)));
        assertNull(prices.quote(stack, corpses));

        var tag = new CompoundTag();
        tag.putString("id", "ONYX_CRYSTAL");
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        products.put("PERFECT_ONYX_GEM", new Product(OptionalDouble.of(9_000_000)));
        products.put("FLAWLESS_ONYX_GEM", new Product(OptionalDouble.of(2_000_000)));
        assertEquals(-1_000_000, prices.quote(stack, corpses).coins());
        assertNull(prices.quote(stack, nucleus));
        products.put("PERFECT_ONYX_GEM", new Product(OptionalDouble.empty()));
        assertNull(prices.quote(stack, corpses));
    }
}
