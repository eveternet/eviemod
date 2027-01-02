package dev.eviemod.paintbrush;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.Callable;
import org.slf4j.LoggerFactory;

/** Client-thread cache. Only a visible, opted-in reward menu requests a refresh. */
final class MeterPriceCache {
    private final Feed<MeterPrices.Product> bazaar = new Feed<>(Duration.ofMinutes(1),
        () -> HypixelPrices.bazaar(HypixelPrices.fetch("skyblock/bazaar")));
    private final Feed<Double> npc = new Feed<>(Duration.ofHours(12),
        () -> HypixelPrices.npc(HypixelPrices.fetch("resources/skyblock/items")));
    private final Feed<Double> bins = new Feed<>(Duration.ofMinutes(10),
        () -> HypixelPrices.auctions(page -> HypixelPrices.fetch("skyblock/auctions?page=" + page)));

    MeterPrices current() {
        // A cold Bazaar cache is not evidence that an item needs a full auction scan.
        synchronized (bazaar) {
            var products = bazaar.get();
            boolean waiting = products.isEmpty() && bazaar.loading;
            return new MeterPrices(products, npc.get(), waiting ? bins::cached : bins::get);
        }
    }

    static final class Feed<T> {
        private final long ttl;
        private final Callable<Map<String, T>> load;
        private Map<String, T> values = Map.of();
        private boolean loading;
        private long next = System.nanoTime();
        private long expires = next;

        Feed(Duration ttl, Callable<Map<String, T>> load) {
            this.ttl = ttl.toNanos();
            this.load = load;
        }

        synchronized Map<String, T> get() {
            long now = System.nanoTime();
            if (!loading && now - next >= 0) {
                loading = true;
                Thread.startVirtualThread(this::refresh);
            }
            return cached();
        }

        synchronized Map<String, T> cached() {
            return System.nanoTime() - expires < 0 ? values : Map.of();
        }

        private void refresh() {
            try {
                var result = load.call();
                if (result.isEmpty()) throw new IllegalStateException("Empty price table");
                synchronized (this) {
                    values = result;
                    next = System.nanoTime() + ttl;
                    expires = next + ttl;
                }
            } catch (Exception failure) {
                synchronized (this) {
                    next = System.nanoTime() + Duration.ofMinutes(2).toNanos();
                }
                LoggerFactory.getLogger("eviemod").warn("Could not refresh RNG Meter prices", failure);
            } finally {
                synchronized (this) { loading = false; }
            }
        }
    }
}
