package dev.eviemod.paintbrush;

import dev.eviemod.compat.ItemFixtures;
import java.util.Map;
import java.util.OptionalDouble;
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
            getClass().getDeclaredMethod("market", ItemStack.class), null, getClass().getDeclaredMethod("npc"));
        var bottle = new ItemStack(Items.EXPERIENCE_BOTTLE);
        assertTrue(SkyBlockUuid.identity(bottle).id().isBlank());
        assertEquals(5000, prices.quote(bottle).coins());
        assertNull(prices.quote(new ItemStack(Items.PAPER)));
    }
}
