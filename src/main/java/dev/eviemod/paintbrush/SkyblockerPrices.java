package dev.eviemod.paintbrush;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.OptionalDouble;
import net.minecraft.world.item.ItemStack;

/** Optional Skyblocker 6.12 bridge. Only read already-loaded price tables. */
record SkyblockerPrices(Method neuName, Method market, Object npc, Method data) {
    record Quote(String id, double coins) {}

    static SkyblockerPrices connect() {
        try {
            String root = "de.hysky.skyblocker.";
            String info = root + "skyblock.item.tooltip.info.";
            var stack = Class.forName(root + "injected.SkyblockerStack");
            return new SkyblockerPrices(stack.getMethod("getNeuName"),
                Class.forName(root + "utils.ItemUtils").getMethod("getItemPrice", stack),
                Class.forName(info + "TooltipInfoType").getField("NPC").get(null),
                Class.forName(info + "DataTooltipInfoType").getMethod("getData"));
        } catch (ReflectiveOperationException | LinkageError e) {
            return null;
        }
    }

    Quote quote(ItemStack stack) {
        try {
            // Skyblocker can resolve Experimentation Table rewards without a raw ID.
            double price = ((OptionalDouble) market.invoke(null, stack)).orElse(0);
            String raw = SkyBlockUuid.identity(stack).id();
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
