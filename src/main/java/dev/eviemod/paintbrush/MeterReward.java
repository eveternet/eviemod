package dev.eviemod.paintbrush;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.regex.Pattern;

record MeterReward(double required, String chest, int amount) {
    private static final String NUMBER = "(?:[0-9]+|[0-9]{1,3}(?:,[0-9]{3})+)(?:[.][0-9]+)?[kKM]?";
    private static final Pattern PROGRESS = Pattern.compile(
        "((?:Slayer|Experimental|Nucleus|Frozen Corpse) XP|Dungeon Score): " + NUMBER + "/(" + NUMBER + ")");
    private static final Pattern AMOUNT = Pattern.compile("Tier (I|II|III|IV|V|VI) amount: ([1-9][0-9]{0,5})");
    private static final List<String> TIERS = List.of("I", "II", "III", "IV", "V", "VI");
    private static final Pattern FLOOR = Pattern.compile("(?:[(][0-9]+/[0-9]+[)] )?Catacombs [(]([FM][1-7])[)] RNG Meter");
    private static final Pattern CHEST = Pattern.compile("Appears In: (Wood|Gold|Diamond|Emerald|Obsidian|Bedrock) Chest");

    private static int slayerAmount(List<String> lore) {
        int highest = -1;
        int amount = 1;
        for (String line : lore) {
            var match = AMOUNT.matcher(line);
            if (!match.matches()) continue;
            int tier = TIERS.indexOf(match.group(1));
            if (tier > highest) {
                highest = tier;
                amount = Integer.parseInt(match.group(2));
            }
        }
        return amount;
    }

    static MeterReward parse(String title, List<String> lore) {
        for (String line : lore) {
            var match = PROGRESS.matcher(line);
            if (!match.matches()) continue;
            String number = match.group(2).replace(",", "");
            double required = Double.parseDouble(number.replaceAll("[kKM]$", ""))
                * (number.endsWith("M") ? 1_000_000 : number.matches(".*[kK]") ? 1000 : 1);
            if (!Double.isFinite(required) || required <= 0) return null;
            if (!match.group(1).equals("Dungeon Score"))
                return title.contains("Catacombs") ? null : new MeterReward(required, null,
                    match.group(1).equals("Slayer XP") ? slayerAmount(lore) : 1);
            var floor = FLOOR.matcher(title);
            if (!floor.matches()) return null;
            for (String detail : lore) {
                var tier = CHEST.matcher(detail);
                if (tier.matches()) return new MeterReward(required, floor.group(1) + " " + tier.group(1), 1);
            }
        }
        return null;
    }

    double ratio(MeterPrices.Quote quote) {
        if (chest == null) return quote.coins() * amount / required;
        var costs = Tables.CHESTS.getAsJsonObject(chest);
        if (costs == null || quote.id() == null || !costs.has(quote.id())) return Double.NaN;
        return (quote.coins() - costs.get(quote.id()).getAsInt()) / required;
    }

    static String slayerId(String title, String label) {
        var rewards = Tables.SLAYER.getAsJsonObject(title);
        return rewards != null && rewards.has(label) ? rewards.get(label).getAsString() : "";
    }

    private static class Tables {
        static final JsonObject CHESTS = load("rng_chests");
        static final JsonObject SLAYER = load("slayer_rewards");

        private static JsonObject load(String name) {
            try (var stream = MeterReward.class.getResourceAsStream("/data/eviemod/" + name + ".json")) {
                if (stream != null) return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            } catch (IOException | RuntimeException ignored) {
                // Missing data must never imply a free chest or a guessed reward.
            }
            return new JsonObject();
        }
    }
}
