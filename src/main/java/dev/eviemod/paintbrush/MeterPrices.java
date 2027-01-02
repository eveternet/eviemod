package dev.eviemod.paintbrush;

import com.google.gson.JsonParser;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** One comparison pass. All auction rewards on the page use the same snapshot. */
final class MeterPrices {
    private final Map<String, Product> bazaar;
    private final Map<String, Double> npc;
    private final Supplier<Map<String, Double>> loadBins;
    private Map<String, Double> bins;
    private boolean needsNpc;

    MeterPrices(Map<String, Product> bazaar, Map<String, Double> npc, Supplier<Map<String, Double>> loadBins) {
        this.bazaar = bazaar;
        this.npc = npc;
        this.loadBins = loadBins;
    }

    boolean readyToRank() {
        return !bazaar.isEmpty() && (!needsNpc || !npc.isEmpty()) && (bins == null || !bins.isEmpty());
    }

    record Product(double instantSell, double sellOffer) {}
    record Quote(String id, double coins) {}

    private static final Set<String> NUCLEUS = Set.of("RUBY", "JASPER");
    private static final Set<String> CORPSES = Set.of("OPAL", "ONYX", "PERIDOT", "AQUAMARINE", "CITRINE");
    private static final List<String> TIERS = List.of("COMMON", "UNCOMMON", "RARE", "EPIC", "LEGENDARY", "MYTHIC");
    private static final List<String> LEVELS = List.of("", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X");

    // NEU attribute_shards.json maps the ability in NBT to a distinct Bazaar product.
    private record Shard(String ability, String name, String product) {}
    private static final List<Shard> SLAYER_SHARDS = List.of(
        new Shard("fragment_extract", "Packmaster Shard", "SHARD_PACKMASTER"),
        new Shard("slayer_discount", "Paragon Shard", "SHARD_PARAGON"),
        new Shard("undead_essence", "Revenant Shard", "SHARD_REVENANT"),
        new Shard("cocoon_chance", "Primordial Shard", "SHARD_PRIMORDIAL"),
        new Shard("attack_speed", "Inferno Demonlord Shard", "SHARD_BURNINGSOUL"));

    private static final Set<String> SHARD_MENUS = Set.of("Sven Packmaster RNG Meter", "Revenant Horror RNG Meter",
        "Tarantula Broodfather RNG Meter", "Voidgloom Seraph RNG Meter", "Inferno Demonlord RNG Meter");

    private static String shardProduct(ItemStack stack) {
        var tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (tag.contains("attributes")) {
            var attributes = tag.getCompoundOrEmpty("attributes");
            if (attributes.size() != 1) return "";
            for (var shard : SLAYER_SHARDS)
                if (attributes.getIntOr(shard.ability, 0) == 1) return shard.product;
            return "";
        }
        // Some menu icons carry only the generic shard ID and custom name.
        var name = stack.get(DataComponents.CUSTOM_NAME);
        if (name == null) return "";
        String label = ChatFormatting.stripFormatting(name.getString()).strip();
        for (var shard : SLAYER_SHARDS)
            if (shard.name.equals(label)) return shard.product;
        return "";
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

    // Shared with the auction decoder. Keep the chest table's NEU keys for variants.
    static String itemId(CompoundTag tag) {
        String id = tag.getStringOr("id", "");
        if (id.equals("RUNE") || id.equals("UNIQUE_RUNE")) {
            var runes = tag.getCompoundOrEmpty("runes");
            if (runes.size() != 1) return "";
            String kind = runes.keySet().iterator().next();
            if (kind.isBlank() || !(runes.get(kind) instanceof NumericTag level)
                || level.intValue() <= 0 || level.doubleValue() != level.intValue()) return "";
            return kind.toUpperCase(Locale.ROOT) + "_RUNE;" + level.intValue();
        }
        if (id.equals("ENCHANTED_BOOK")) {
            var enchants = tag.getCompoundOrEmpty("enchantments");
            if (enchants.size() != 1) return "";
            String name = enchants.keySet().iterator().next();
            int level = enchants.getIntOr(name, 0);
            return level > 0 ? name.toUpperCase(Locale.ROOT) + ";" + level : "";
        }
        if (id.equals("PET")) {
            try {
                var pet = JsonParser.parseString(tag.getStringOr("petInfo", "")).getAsJsonObject();
                int tier = TIERS.indexOf(pet.get("tier").getAsString());
                String type = pet.get("type").getAsString();
                return tier < 0 || type.isBlank() ? "" : type + ";" + tier;
            } catch (RuntimeException invalid) {
                return "";
            }
        }
        return id;
    }

    private static String slayerFallback(ItemStack stack, String title, String raw) {
        var component = stack.get(DataComponents.CUSTOM_NAME);
        if (component == null) return "";
        String label = ChatFormatting.stripFormatting(component.getString()).strip();
        String key = MeterReward.slayerId(title, label);
        if (raw.isBlank()) return key;
        // Generic menu icons can omit the variant tag. Never override conflicting metadata.
        var tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return switch (raw) {
            case "ENCHANTED_BOOK" -> !tag.contains("enchantments") && key.startsWith("ENCHANTMENT_") ? key : "";
            case "RUNE", "UNIQUE_RUNE" -> !tag.contains("runes") && key.contains("_RUNE;") ? key : "";
            default -> "";
        };
    }

    private String experiment(ItemStack stack) {
        var component = stack.get(DataComponents.CUSTOM_NAME);
        if (component == null) return "";
        String name = ChatFormatting.stripFormatting(component.getString()).strip();
        if (name.equals("Titanic Experience Bottle")) return "TITANIC_EXP_BOTTLE";
        if (name.equals("Grand Experience Bottle")) return "GRAND_EXP_BOTTLE";
        int space = name.lastIndexOf(' ');
        if (space <= 0) return "";
        int level = LEVELS.indexOf(name.substring(space + 1));
        if (level < 1) return "";
        String enchant = name.substring(0, space).toUpperCase(Locale.ROOT).replace(' ', '_').replace('-', '_');
        String key = "ENCHANTMENT_" + enchant + "_" + level;
        return bazaar.containsKey(key) ? key : "";
    }

    Quote quote(ItemStack stack, String title) {
        String raw = SkyBlockUuid.identity(stack).id();
        if (raw.equals("ATTRIBUTE_SHARD") || (raw.isBlank() && SHARD_MENUS.contains(title))) {
            String key = shardProduct(stack);
            if (!key.isEmpty()) {
                var product = bazaar.get(key);
                return product != null && product.instantSell > 0 ? new Quote(key, product.instantSell) : null;
            }
            if (!raw.isBlank()) return null;
        }
        String gem = crystal(stack, title, raw);
        if (gem != null) {
            var perfect = bazaar.get("PERFECT_" + gem + "_GEM");
            var flawless = bazaar.get("FLAWLESS_" + gem + "_GEM");
            if (perfect == null || flawless == null || !(perfect.sellOffer > 0 && flawless.sellOffer > 0)) return null;
            double value = perfect.sellOffer - 5 * flawless.sellOffer;
            return Double.isFinite(value) ? new Quote(gem + "_CRYSTAL", value) : null;
        }
        String id = raw;
        if (raw.equals("ENCHANTED_BOOK") || raw.equals("PET") || raw.equals("RUNE") || raw.equals("UNIQUE_RUNE"))
            id = itemId(stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag());
        if ((raw.isBlank() || raw.equals("ENCHANTED_BOOK")) && id.isBlank() && title.endsWith("Experimentation Table RNG")) id = experiment(stack);
        if (id.isBlank() && title.endsWith(" RNG Meter")) id = slayerFallback(stack, title, raw);
        if (id.isBlank()) return null;
        String key = raw.equals("ENCHANTED_BOOK") && id.contains(";")
            ? "ENCHANTMENT_" + id.replace(';', '_') : id;
        var product = bazaar.get(key);
        needsNpc = true;
        if (product == null && bins == null) bins = loadBins.get();
        double price = product == null ? bins.getOrDefault(id, 0.0) : product.instantSell;
        price = Math.max(price, npc.getOrDefault(id, 0.0));
        return Double.isFinite(price) && price > 0 ? new Quote(id, price) : null;
    }
}
