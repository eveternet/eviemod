package dev.eviemod.paintbrush;

import dev.eviemod.compat.ItemFixtures;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SlayerMenuTest {
    @BeforeAll static void bootstrap() { ItemFixtures.bootstrap(); }

    @Test void fullSvenPageWithoutIds() {
        checkPage("Sven Packmaster RNG Meter", """
            Celeste Dye=DYE_CELESTE
            Hamster Wheel=HAMSTER_WHEEL
            ◆ Spirit Rune I=SPIRIT_RUNE;1
            Furball=FURBALL
            Enchanted Book (Critical VI)=ENCHANTMENT_CRITICAL_6
            Enchanted Book (Butcher VI)=ENCHANTMENT_BUTCHER_6
            Red Claw Egg=RED_CLAW_EGG
            Paragon Shard=SHARD_PARAGON
            Slayen't Ring=SLAYENT_RING
            ◆ Couture Rune I=COUTURE_RUNE;1
            Overflux Capacitor=OVERFLUX_CAPACITOR
            Bowl of Fresh Air=BOWL_OF_FRESH_AIR
            Grizzly Salmon=GRIZZLY_BAIT
            Golden Tooth=GOLDEN_TOOTH
            Packmaster Shard=SHARD_PACKMASTER
            Ever Regenerating Heart=EVER_REGENERATING_HEART
            Nature Spirit=NATURE_SPIRIT
            Pointy Eye=POINTY_EYE
            Soul of the Omega=SOUL_OF_THE_OMEGA
            Plasma Nucleus=PLASMA_NUCLEUS
            """);
    }

    @Test void fullVoidgloomPageWithoutIds() {
        checkPage("Voidgloom Seraph RNG Meter", """
            Byzantium Dye=DYE_BYZANTIUM
            Twilight Arrow Poison=TWILIGHT_ARROW_POISON
            Summoning Eye=SUMMONING_EYE
            ◆ Endersnake Rune I=ENDERSNAKE_RUNE;1
            Enchanted Book (Mana Steal I)=ENCHANTMENT_MANA_STEAL_1
            Transmission Tuner=TRANSMISSION_TUNER
            Hazmat Enderman=HAZMAT_ENDERMAN
            Null Atom=NULL_ATOM
            Pocket Espresso Machine=POCKET_ESPRESSO_MACHINE
            Enchanted Book (Big Brain III)=ENCHANTMENT_BIG_BRAIN_3
            Paragon Shard=SHARD_PARAGON
            Enchanted Book (Smarty Pants I)=ENCHANTMENT_SMARTY_PANTS_1
            ◆ End Rune I=DRAGON_RUNE;1
            Handy Blood Chalice=HANDY_BLOOD_CHALICE
            Sinful Dice=SINFUL_DICE
            Exceedingly Rare Ender Artifact Upgrade=EXCEEDINGLY_RARE_ENDER_ARTIFACT_UPGRADER
            Etherwarp Merger=ETHERWARP_MERGER
            Void Conqueror Enderman Skin=PET_SKIN_ENDERMAN_SLAYER
            ◆ Enchant Rune I=ENCHANT_RUNE;1
            End Stone Idol=ENDSTONE_IDOL
            Judgement Core=JUDGEMENT_CORE
            """);
    }

    private static void checkPage(String title, String fixtures) {
        var bazaar = new HashMap<String, MeterPrices.Product>();
        var bins = new HashMap<String, Double>();
        var prices = new MeterPrices(bazaar, Map.of("OTHER", 1.0), () -> bins);
        int i = 0;
        for (String pair : fixtures.lines().toList()) {
            var fields = pair.split("=");
            String key = fields[1];
            double coins = ++i * 1000.0;
            if (key.startsWith("SHARD_") || key.startsWith("ENCHANTMENT_"))
                bazaar.put(key, new MeterPrices.Product(coins, coins + 100));
            else bins.put(key, coins);
            var stack = new ItemStack(Items.PAPER);
            stack.set(DataComponents.CUSTOM_NAME, Component.literal(fields[0]));
            var quote = prices.quote(stack, title);
            assertEquals(new MeterPrices.Quote(key, coins), quote, fields[0]);
            assertEquals(i, MeterReward.parse(title, List.of("Slayer XP: 145,200/1,000")).ratio(quote));
        }
        assertTrue(prices.readyToRank());
    }

    @Test void noFallbackForWrongMenuConflictingIdOrAmbiguousLabel() {
        var prices = new MeterPrices(Map.of("ENCHANTMENT_CRITICAL_6", new MeterPrices.Product(10, 20)),
            Map.of(), () -> Map.of("JUDGEMENT_CORE", 100.0));
        var stack = new ItemStack(Items.PAPER);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("Judgement Core"));
        assertNull(prices.quote(stack, "Sven Packmaster RNG Meter"));
        var tag = new CompoundTag();
        tag.putString("id", "OTHER");
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        assertNull(prices.quote(stack, "Voidgloom Seraph RNG Meter"));
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("Enchanted Book (Critical VI)"));
        tag.putString("id", "ENCHANTED_BOOK");
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        assertEquals(10, prices.quote(stack, "Sven Packmaster RNG Meter").coins());
        tag.put("enchantments", new CompoundTag());
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        assertNull(prices.quote(stack, "Sven Packmaster RNG Meter"));
        assertEquals("", MeterReward.slayerId("Riftstalker Bloodfiend RNG Meter", "Enchanted Book Bundle"));
    }
}
