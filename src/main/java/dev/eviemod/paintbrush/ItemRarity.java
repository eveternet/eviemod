package dev.eviemod.paintbrush;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

/** Pet/lore/style precedence from Skyblocker, with stricter lore footer matching. */
public enum ItemRarity {
    COMMON(0xffffff), UNCOMMON(0x55ff55), RARE(0x5555ff), EPIC(0xaa00aa),
    LEGENDARY(0xffaa00), MYTHIC(0xff55ff), DIVINE(0x55ffff),
    SPECIAL(0xff5555), VERY_SPECIAL(0xff5555), ULTIMATE(0xaa0000), ADMIN(0xaa0000);
    public final int rgb;
    ItemRarity(int rgb) { this.rgb = rgb; }
    // Pet metadata is a small record of type/tier/experience/IDs. 64 Ki characters
    // leaves ample room for future fields while bounding work before JSON parsing.
    static final int MAX_PET_INFO_LENGTH = 64 * 1024;

    // Match the whole footer, not rarity mentions in descriptions or menu counters.
    // Keep uppercase item types open-ended; Hypixel adds new multi-word categories.
    // See docs/rarity-visibility.md for the supported decorations and assumptions.
    private static final Pattern LORE_FOOTER = Pattern.compile(
        "(?:a )?(?:SHINY )?(" + Stream.of(values()).map(rarity -> rarity.name().replace('_', ' '))
            .collect(Collectors.joining("|")) + "|UNKNOWN)(?: [A-Z]+)*(?: a)?(?: \\(ID [A-Z][0-9]+\\))?");

    private static Optional<String> footerName(String text) {
        var match = LORE_FOOTER.matcher(ChatFormatting.stripFormatting(text).strip());
        return match.matches() ? Optional.of(match.group(1).replace(' ', '_')) : Optional.empty();
    }
    private static ItemRarity known(String name) { return name.equals("UNKNOWN") ? null : valueOf(name); }

    static ItemRarity read(ItemStack stack) {
        if (stack.isEmpty()) return null;
        var data = stack.get(DataComponents.CUSTOM_DATA);
        return read(stack, data == null ? null : data.copyTag());
    }
    static ItemRarity read(ItemStack stack, CompoundTag tag) {
        if (stack.isEmpty()) return null;
        if (tag != null && tag.getStringOr("id", "").equals("PET")) {
            // A malformed pet is UNKNOWN; Skyblocker does not fall through to lore/style.
            try {
                String raw = tag.getStringOr("petInfo", "");
                if (raw.length() > MAX_PET_INFO_LENGTH) return null;
                Pet pet = Pet.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(raw)).result().orElse(null);
                if (pet == null) return null;
                ItemRarity tier = known(pet.tier());
                if (pet.heldItem().filter("PET_ITEM_TIER_BOOST"::equals).isPresent())
                    return tier == null ? COMMON : tier == ADMIN ? null : values()[tier.ordinal() + 1];
                return tier;
            } catch (RuntimeException ignored) { return null; }
        }
        // A footer can precede appended prices/menu instructions; custom data is not required.
        var lore = stack.get(DataComponents.LORE);
        if (lore != null) for (int i = lore.lines().size() - 1; i >= 0; i--) {
            var match = footerName(lore.lines().get(i).getString());
            if (match.isPresent()) return known(match.get());
        }
        var style = stack.get(DataComponents.TOOLTIP_STYLE);
        if (style != null && style.getNamespace().equals("hypixel_skyblock")) {
            try { return known(style.getPath().toUpperCase(Locale.ROOT)); }
            catch (IllegalArgumentException ignored) { return null; }
        }
        return null;
    }

    private record Pet(String type, double exp, String tier, Optional<String> uuid,
                       Optional<String> heldItem, Optional<String> skin) {
        private static final Codec<String> TIER = Codec.STRING.comapFlatMap(value -> {
            try { if (!value.equals("UNKNOWN")) valueOf(value); return DataResult.success(value); }
            catch (IllegalArgumentException e) { return DataResult.error(() -> "Unknown pet tier"); }
        }, value -> value);
        private static final Codec<Pet> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("type").forGetter(Pet::type),
            Codec.DOUBLE.optionalFieldOf("exp", 0d).forGetter(Pet::exp),
            TIER.fieldOf("tier").forGetter(Pet::tier),
            Codec.STRING.optionalFieldOf("uuid").forGetter(Pet::uuid),
            Codec.STRING.optionalFieldOf("heldItem").forGetter(Pet::heldItem),
            Codec.STRING.optionalFieldOf("skin").forGetter(Pet::skin)
        ).apply(instance, Pet::new));
    }

    static boolean missingMetadata(ItemStack stack) {
        var data = stack.get(DataComponents.CUSTOM_DATA);
        return missingMetadata(stack, data == null ? null : data.copyTag());
    }
    static boolean missingMetadata(ItemStack stack, CompoundTag tag) {
        if (tag != null && tag.getStringOr("id", "").equals("PET")) return false;
        var lore = stack.get(DataComponents.LORE);
        return stack.get(DataComponents.TOOLTIP_STYLE) == null && (lore == null || lore.lines().isEmpty());
    }
}
