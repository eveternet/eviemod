package dev.eviemod.paintbrush;

import dev.eviemod.compat.ClientUi;
import java.util.IdentityHashMap;
import java.util.Locale;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class RngMeter {
    private static final IdentityHashMap<ItemStack, Double> ratios = new IdentityHashMap<>();
    private static AbstractContainerScreen<?> page;
    private static double best;
    private static final MeterPriceCache CACHE = new MeterPriceCache();

    static void init() {
        ClientTickEvents.END_CLIENT_TICK.register(RngMeter::refresh);
        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
            if (page == null || !EviemodSettings.STORE.values().rngTooltip
                || page != ClientUi.screen(Minecraft.getInstance())) return;
            Double value = ratios.get(stack);
            // Tooltip mods can pass a copy instead of the menu's live stack.
            if (value == null && stack.has(DataComponents.LORE)) {
                for (var entry : ratios.entrySet()) {
                    if (ItemStack.matches(stack, entry.getKey())) {
                        value = entry.getValue();
                        break;
                    }
                }
            }
            if (value == null) return;
            String unit = page.getTitle().getString().contains("Catacombs") ? "Score" : "XP";
            lines.add(Component.literal("Coins per " + unit + ": ").withStyle(ChatFormatting.YELLOW)
                .append(Component.literal(String.format(Locale.US, "%,.2f", value)).withStyle(ChatFormatting.DARK_AQUA)));
        });
    }

    private static void refresh(Minecraft client) {
        page = null;
        ratios.clear();
        best = Double.NEGATIVE_INFINITY;
        var settings = EviemodSettings.STORE.values();
        if (!(settings.rngTooltip || settings.rngHighlight)
            || !(ClientUi.screen(client) instanceof AbstractContainerScreen<?> screen)
            || !(screen.getMenu() instanceof ChestMenu menu) || !SkyBlockSession.active()) return;
        String title = ChatFormatting.stripFormatting(screen.getTitle().getString());
        if (!title.endsWith(" RNG Meter") && !title.endsWith("Experimentation Table RNG")) return;
        MeterPrices prices = null;
        page = screen;
        var chest = menu.getContainer();
        for (int i = 0; i < chest.getContainerSize(); i++) {
            var stack = chest.getItem(i);
            var lore = stack.get(DataComponents.LORE);
            if (lore == null) continue;
            var reward = MeterReward.parse(title, lore.lines().stream()
                .map(line -> ChatFormatting.stripFormatting(line.getString()).strip()).toList());
            if (reward == null) continue;
            if (prices == null) prices = CACHE.current();
            var quote = prices.quote(stack, title);
            if (quote == null) continue;
            double ratio = reward.ratio(quote);
            if (!Double.isFinite(ratio)) continue;
            ratios.put(stack, ratio);
            best = Math.max(best, ratio);
        }
        // Keep available tooltips, but do not declare a winner from partial feeds.
        if (prices != null && !prices.readyToRank()) best = Double.NEGATIVE_INFINITY;
    }

    public static void draw(GuiGraphicsExtractor graphics, Slot slot) {
        if (page == null || !EviemodSettings.STORE.values().rngHighlight
            || page != ClientUi.screen(Minecraft.getInstance())) return;
        Double value = ratios.get(slot.getItem());
        if (value != null && value == best)
            graphics.fill(slot.x - 1, slot.y - 1, slot.x + 17, slot.y + 17, 0xA030E870);
    }
}
