package dev.eviemod.paintbrush;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Duration;
import java.util.Base64;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HypixelPricesTest {
    private static JsonObject json(String text) { return JsonParser.parseString(text).getAsJsonObject(); }

    @Test void concurrentLookupsShareOneBackgroundRefresh() throws Exception {
        var calls = new AtomicInteger();
        var release = new CountDownLatch(1);
        var feed = new MeterPriceCache.Feed<Double>(Duration.ofHours(1), () -> {
            calls.incrementAndGet();
            release.await();
            return Map.of("TEST", 42.0);
        });
        assertTrue(feed.cached().isEmpty());
        assertEquals(0, calls.get());
        try {
            for (int i = 0; i < 20; i++) assertTrue(feed.get().isEmpty());
        } finally {
            release.countDown();
        }
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (feed.get().isEmpty() && System.nanoTime() < deadline) Thread.sleep(5);
        assertEquals(42.0, feed.cached().get("TEST"));
        assertEquals(42.0, feed.get().get("TEST"));
        assertEquals(1, calls.get());
    }

    @Test void usesTopOrdersAndNpcSellField() {
        var products = HypixelPrices.bazaar(json("""
            {"products":{"TEST":{"sell_summary":[{"pricePerUnit":3}],"buy_summary":[{"pricePerUnit":5},{"pricePerUnit":6}]}}}
            """));
        assertEquals(new MeterPrices.Product(3, 5), products.get("TEST"));
        assertEquals(Map.of("TEST", 42.0), HypixelPrices.npc(json("""
            {"items":[{"id":"TEST","npc_sell_price":42},{"id":"OTHER"}]}
            """)));
    }

    private static String item() throws IOException {
        var extra = new CompoundTag();
        extra.putString("id", "TEST_REWARD");
        var tag = new CompoundTag();
        tag.put("ExtraAttributes", extra);
        var stack = new CompoundTag();
        stack.putByte("Count", (byte) 2);
        stack.put("tag", tag);
        var list = new ListTag();
        list.add(stack);
        var root = new CompoundTag();
        root.put("i", list);
        var out = new ByteArrayOutputStream();
        NbtIo.writeCompressed(root, out);
        return Base64.getEncoder().encodeToString(out.toByteArray());
    }

    @Test void scansAllPagesForLowestActiveUnitBin() throws Exception {
        String encoded = item();
        var bins = HypixelPrices.auctions(page -> json("""
            {"page":%d,"lastUpdated":123,"totalPages":6,"auctions":[
              {"bin":true,"end":9999999999999,"starting_bid":%d,"item_bytes":"%s"},
              {"bin":false,"end":9999999999999,"starting_bid":1,"item_bytes":"%s"},
              {"bin":true,"end":1,"starting_bid":2,"item_bytes":"%s"},
              {"bin":true,"end":9999999999999,"starting_bid":3,"item_bytes":"!"}]}
            """.formatted(page, 100 - page * 10, encoded, encoded, encoded)));
        assertEquals(Map.of("TEST_REWARD", 25.0), bins);
    }

    @Test void rejectsMixedSnapshots() {
        assertThrows(IOException.class, () -> HypixelPrices.auctions(page -> json("""
            {"page":%d,"lastUpdated":%d,"totalPages":2,"auctions":[]}
            """.formatted(page, page + 1))));
    }
}
