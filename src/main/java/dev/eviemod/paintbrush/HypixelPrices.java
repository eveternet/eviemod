package dev.eviemod.paintbrush;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.zip.GZIPInputStream;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;

final class HypixelPrices {
    private static final int MAX_BYTES = 32 * 1024 * 1024;

    static JsonObject fetch(String path) throws IOException {
        var connection = (HttpURLConnection) URI.create("https://api.hypixel.net/v2/" + path).toURL().openConnection();
        connection.setInstanceFollowRedirects(false);
        connection.setConnectTimeout(5000);
        connection.setReadTimeout(10000);
        connection.setRequestProperty("Accept-Encoding", "gzip");
        connection.setRequestProperty("User-Agent", "eviemod/1.7.0.0");
        try {
            int status = connection.getResponseCode();
            if (status != 200) throw new IOException("Hypixel HTTP " + status);
            try (var stream = connection.getInputStream();
                 var body = "gzip".equalsIgnoreCase(connection.getContentEncoding()) ? new GZIPInputStream(stream) : stream) {
                byte[] bytes = body.readNBytes(MAX_BYTES + 1);
                if (bytes.length > MAX_BYTES) throw new IOException("Oversized price response");
                var json = JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8)).getAsJsonObject();
                if (!json.has("success") || !json.get("success").getAsBoolean()) throw new IOException("Unsuccessful price response");
                return json;
            }
        } finally {
            connection.disconnect();
        }
    }

    private static double price(JsonElement value) {
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) return 0;
        double number = value.getAsDouble();
        return Double.isFinite(number) && number > 0 ? number : 0;
    }

    static Map<String, Double> npc(JsonObject response) {
        var values = new HashMap<String, Double>();
        for (var entry : response.getAsJsonArray("items")) {
            var item = entry.getAsJsonObject();
            double coins = price(item.get("npc_sell_price"));
            if (coins > 0) values.put(item.get("id").getAsString(), coins);
        }
        return Map.copyOf(values);
    }

    static Map<String, MeterPrices.Product> bazaar(JsonObject response) {
        var values = new HashMap<String, MeterPrices.Product>();
        for (var entry : response.getAsJsonObject("products").entrySet()) {
            var product = entry.getValue().getAsJsonObject();
            // Hypixel labels summaries by the instant transaction, so buyers see sell offers.
            double sell = top(product, "sell_summary");
            double offer = top(product, "buy_summary");
            values.put(entry.getKey(), new MeterPrices.Product(sell, offer));
        }
        return Map.copyOf(values);
    }

    private static double top(JsonObject product, String side) {
        var orders = product.getAsJsonArray(side);
        return orders == null || orders.isEmpty() ? 0 : price(orders.get(0).getAsJsonObject().get("pricePerUnit"));
    }

    static void listing(JsonObject auction, Map<String, Double> bins) {
        try {
            if (!auction.has("bin") || !auction.get("bin").getAsBoolean()
                || auction.get("end").getAsLong() <= System.currentTimeMillis()) return;
            double bid = price(auction.get("starting_bid"));
            if (bid <= 0) return;
            var bytes = auction.get("item_bytes");
            String encoded = (bytes.isJsonObject() ? bytes.getAsJsonObject().get("data") : bytes).getAsString();
            if (encoded.length() > 131072) return;
            var input = new ByteArrayInputStream(Base64.getDecoder().decode(encoded));
            var items = NbtIo.readCompressed(input, new NbtAccounter(524288, 64)).getListOrEmpty("i");
            if (items.size() != 1) return;
            var item = items.getCompoundOrEmpty(0);
            int count = item.getIntOr("Count", 0);
            var extra = item.getCompoundOrEmpty("tag").getCompoundOrEmpty("ExtraAttributes");
            String id = MeterPrices.itemId(extra);
            if (!id.isBlank() && count > 0) bins.merge(id, bid / count, Math::min);
        } catch (IOException | RuntimeException ignored) {
            // A single malformed or unsupported listing must not invalidate unrelated prices.
        }
    }

    interface PageSource { JsonObject load(int page) throws IOException; }

    static Map<String, Double> auctions(PageSource source) throws Exception {
        var first = source.load(0);
        int total = first.get("totalPages").getAsInt();
        long updated = first.get("lastUpdated").getAsLong();
        if (total < 1 || total > 256 || updated <= 0) throw new IOException("Invalid auction snapshot");
        var bins = new HashMap<String, Double>();
        // Bound in-flight responses and discard the whole scan if the snapshot changes.
        try (var executor = Executors.newFixedThreadPool(4, Thread.ofVirtual().factory())) {
            var pending = new java.util.ArrayDeque<Future<JsonObject>>();
            for (int i = 0; i < total; i++) {
                var page = i == 0 ? first : pending.remove().get();
                if (page.get("page").getAsInt() != i || page.get("totalPages").getAsInt() != total
                    || page.get("lastUpdated").getAsLong() != updated) throw new IOException("Auction snapshot changed");
                while (pending.size() < 4 && i + 1 + pending.size() < total) {
                    int next = i + 1 + pending.size();
                    pending.add(executor.submit(() -> source.load(next)));
                }
                for (var auction : page.getAsJsonArray("auctions")) listing(auction.getAsJsonObject(), bins);
            }
        }
        return Map.copyOf(bins);
    }
}
