package dev.eviemod.paintbrush;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.Locale;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;

/** Optional Skyblocker 6.12 bridge. Only read already-loaded price tables. */
record SkyblockerPrices(Method neuName, Method market, Object npc, Method data, Bazaar bazaar) {
    record Quote(String id, double coins) {}

    private static final Set<String> NUCLEUS = Set.of("RUBY", "JASPER");
    private static final Set<String> CORPSES = Set.of("OPAL", "ONYX", "PERIDOT", "AQUAMARINE", "CITRINE");

    record Bazaar(Object table, Method buyPrice) {
        static Bazaar connect(String root, String info) {
            try {
                return new Bazaar(Class.forName(info + "TooltipInfoType").getField("BAZAAR").get(null),
                    Class.forName(root + "utils.BazaarProduct").getMethod("buyPrice"));
            } catch (ReflectiveOperationException | LinkageError e) {
                return null;
            }
        }

        // The instant-buy price is the sell-offer side of the order book.
        double sellOffer(Map<?, ?> products, String id) throws ReflectiveOperationException {
            Object product = products.get(id);
            if (product == null) return Double.NaN;
            double price = ((OptionalDouble) buyPrice.invoke(product)).orElse(Double.NaN);
            return price > 0 && Double.isFinite(price) ? price : Double.NaN;
        }
    }

    static SkyblockerPrices connect() {
        try {
            String root = "de.hysky.skyblocker.";
            String info = root + "skyblock.item.tooltip.info.";
            var stack = Class.forName(root + "injected.SkyblockerStack");
            return new SkyblockerPrices(stack.getMethod("getNeuName"),
                Class.forName(root + "utils.ItemUtils").getMethod("getItemPrice", stack),
                Class.forName(info + "TooltipInfoType").getField("NPC").get(null),
                Class.forName(info + "DataTooltipInfoType").getMethod("getData"), Bazaar.connect(root, info));
        } catch (ReflectiveOperationException | LinkageError e) {
            return null;
        }
    }

    private static String crystal(ItemStack stack, String title, String raw) {
        var gems = switch (title) {
            case "Crystal Nucleus RNG Meter" -> NUCLEUS;
            case "Frozen Corpses RNG Meter" -> CORPSES;
            default -> null;
        };
        if (gems == null) return null;
        String id = raw;
        if (raw.isBlank()) {
            var name = stack.get(DataComponents.CUSTOM_NAME);
            if (name == null) return null;
            id = ChatFormatting.stripFormatting(name.getString()).strip().toUpperCase(Locale.ROOT).replace(' ', '_');
        }
        if (!id.endsWith("_CRYSTAL")) return null;
        String gem = id.substring(0, id.length() - "_CRYSTAL".length());
        return gems.contains(gem) ? gem : null;
    }

    Quote quote(ItemStack stack, String title) {
        try {
            String raw = SkyBlockUuid.identity(stack).id();
            String gem = crystal(stack, title, raw);
            if (gem != null) {
                if (bazaar == null || !(data.invoke(bazaar.table()) instanceof Map<?, ?> products)) return null;
                double perfect = bazaar.sellOffer(products, "PERFECT_" + gem + "_GEM");
                double flawless = bazaar.sellOffer(products, "FLAWLESS_" + gem + "_GEM");
                double value = perfect - 5 * flawless;
                return Double.isFinite(value) ? new Quote(gem + "_CRYSTAL", value) : null;
            }
            // Skyblocker can resolve Experimentation Table rewards without a raw ID.
            double price = ((OptionalDouble) market.invoke(null, stack)).orElse(0);
            if (!raw.isBlank() && data.invoke(npc) instanceof Map<?, ?> prices
                && prices.get(raw) instanceof Number value)
                price = Math.max(price, value.doubleValue());
            if (!Double.isFinite(price) || price <= 0) return null;
            return new Quote((String) neuName.invoke(stack), price);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return null;
        }
    }
}
