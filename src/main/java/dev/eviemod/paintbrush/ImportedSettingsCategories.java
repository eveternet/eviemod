package dev.eviemod.paintbrush;

import com.mojang.blaze3d.platform.InputConstants;
import dev.eviemod.features.skyblock.PartyCommandController;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.azureaaron.dandelion.api.*;
import net.azureaaron.dandelion.api.controllers.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

final class ImportedSettingsCategories {
    private static Identifier id(String value) { return Identifier.fromNamespaceAndPath("eviemod", value); }
    private static Component text(String value) { return Component.literal(value); }
    private static Option<Boolean> toggle(String path, String name, String description, boolean initial, Supplier<Boolean> get, Consumer<Boolean> set) {
        return Option.<Boolean>createBuilder().id(id(path)).name(text(name)).description(text(description))
            .binding(initial, get, set).controller(BooleanController.createBuilder().build()).build();
    }
    static List<ConfigCategory> create(ModSettings.Values draft) {
        return List.of(garden(draft), dungeons(draft), slayer(draft), commands(draft), hotkeys(draft));
    }
    private static Option<Boolean> compactToggle(String path, String name, String description, boolean initial, Supplier<Boolean> get, Consumer<Boolean> set) {
        var option = Option.<Boolean>createBuilder().id(id(path)).name(text(name))
            .binding(initial, get, set).controller(CompactToggleController.INSTANCE);
        if (!description.isEmpty()) option.description(text(description));
        return option.build();
    }
    static OptionGroup rngMeter(ModSettings.Values draft) {
        return OptionGroup.createBuilder().id(id("rng_meter")).name(text("RNG Meter"))
            .option(toggle("rng_meter/tooltip", "Coins per XP or score",
                "Use public Hypixel prices, the highest listed Slayer tier and dungeon chest costs.", false,
                () -> draft.rngTooltip, value -> draft.rngTooltip = value))
            .option(toggle("rng_meter/highlight", "Highlight best value",
                "Highlight the highest coins per XP or score on this page using public Hypixel prices.", false,
                () -> draft.rngHighlight, value -> draft.rngHighlight = value)).build();
    }
    static OptionGroup visuals(ModSettings.Values draft) {
        var values = draft.features;
        return OptionGroup.createBuilder().id(id("skyblock_visuals")).name(text("SkyBlock Visuals"))
            .option(compactToggle("visuals/barrier", "No Barrier Effects", "Removes client-side barrier border effects in SkyBlock.", false,
                () -> values.skyblock.noBarrierEffects, value -> { values.skyblock.noBarrierEffects = value; draft.choose("skyblock.noBarrierEffects"); }))
            .option(compactToggle("visuals/hearts", "Max 10 Hearts", "Scales SkyBlock health to 10 hearts outside The Rift.", false,
                () -> values.skyblock.maxTenHearts, value -> { values.skyblock.maxTenHearts = value; draft.choose("skyblock.maxTenHearts"); }))
            .option(compactToggle("soul_whip/enabled", "Disable Unintended Equip Animations", "Prevents Soul Whip and empty-air click equip dips while keeping item switches and arm swings.", false,
                    () -> values.soulWhip.enabled, value -> { values.soulWhip.enabled = value; draft.choose("soulWhip.enabled"); })).build();
    }
    private static ConfigCategory garden(ModSettings.Values draft) {
        var values = draft.features.garden;
        var category = ConfigCategory.createBuilder().id(id("garden")).name(text("Garden"))
            .option(toggle("garden/mouse_lock", "Mouse Lock", "Locks the camera while grounded in the Garden holding a farming tool.", false,
                () -> values.mouseLock, value -> { values.mouseLock = value; draft.choose("garden.mouseLock"); }))
            .option(Option.<Integer>createBuilder().id(id("garden/plot")).name(text("Teleport Plot"))
                .description(text("Plot used by the teleport key."))
                .binding(1, () -> values.teleportPlot, value -> { values.teleportPlot = value; draft.choose("garden.teleportPlot"); })
                .controller(IntegerController.createBuilder().range(1, 24).build()).build());
        ImportedKeyBindings.garden().forEach((name, mapping) -> {
            String saved = values.keys.getOrDefault(name, mapping.saveString());
            InputConstants.Key key;
            try { key = InputConstants.getKey(saved); } catch (IllegalArgumentException e) { key = InputConstants.UNKNOWN; }
            category.option(KeyMappingOption.createBuilder().id(id("garden/key/" + name))
                .name(Component.translatable(mapping.getName()))
                .keyMapping(DraftKeyMapping.bind("garden/" + name, key, value -> { values.keys.put(name, value.getName()); draft.choose("garden.keys." + name); })).build());
        });
        return category.build();
    }
    private static ConfigCategory dungeons(ModSettings.Values draft) {
        var values = draft.features.dungeons;
        var category = ConfigCategory.createBuilder().id(id("dungeons")).name(text("Dungeons"));
        if (dev.eviemod.features.scoresync.ScoreSyncClient.available()) {
            category.option(toggle("dungeons/noamm_score_sync", "Noamm Score Sync",
                "Relay incoming Noamm Mimic and Prince events to party chat when nobody announces them within one second.", false,
                () -> dev.eviemod.features.scoresync.ScoreSyncClient.available() && draft.features.skyblock.noammScoreSync,
                value -> { draft.features.skyblock.noammScoreSync = value && dev.eviemod.features.scoresync.ScoreSyncClient.available(); draft.choose("skyblock.noammScoreSync"); }));
        }
        category.option(toggle("dungeons/cells_alignment_timer", "Cells Alignment Timer",
            "Show the Cells Alignment countdown and Esoward reminder while playing Tank in a dungeon.", false,
            () -> values.cellsAlignmentTimer, value -> { values.cellsAlignmentTimer = value; draft.choose("dungeons.cellsAlignmentTimer"); }));
        category.group(OptionGroup.createBuilder().id(id("dungeons/party_finder")).name(text("Party Finder")).collapsed(false)
            .option(toggle("dungeons/party_finder/enabled", "Party Full Alert", "Show a subtitle when your dungeon group fills.", false,
                () -> values.partyFinderAlert, value -> { values.partyFinderAlert = value; draft.choose("dungeons.partyFinderAlert"); }))
            .option(Option.<String>createBuilder().id(id("dungeons/party_finder/subtitle")).name(text("Subtitle"))
                .binding(dev.eviemod.features.dungeons.PartyFinderAlert.DEFAULT_SUBTITLE, () -> values.partyFinderSubtitle,
                    value -> { values.partyFinderSubtitle = value; draft.choose("dungeons.partyFinderSubtitle"); })
                .controller(StringController.createBuilder().build()).build())
            .option(toggle("dungeons/party_finder/sound_enabled", "Party Full Sound",
                "Play a sound when your dungeon group fills.", false,
                () -> values.partyFinderSound, value -> { values.partyFinderSound = value; draft.choose("dungeons.partyFinderSound"); }))
            .option(Option.<String>createBuilder().id(id("dungeons/party_finder/sound_id")).name(text("Sound"))
                .description(text("Sound ID, for example minecraft:block.note_block.pling. Unknown IDs are silent."))
                .binding(dev.eviemod.features.dungeons.PartyFinderAlert.DEFAULT_SOUND, () -> values.partyFinderSoundId,
                    value -> { values.partyFinderSoundId = value; draft.choose("dungeons.partyFinderSoundId"); })
                .controller(StringController.createBuilder().build()).build())
            .option(Option.<Float>createBuilder().id(id("dungeons/party_finder/sound_pitch")).name(text("Pitch"))
                .binding(dev.eviemod.features.dungeons.PartyFinderAlert.DEFAULT_PITCH, () -> values.partyFinderSoundPitch,
                    value -> { values.partyFinderSoundPitch = value; draft.choose("dungeons.partyFinderSoundPitch"); })
                .controller(FloatController.createBuilder().range(0.5F, 2.0F).slider(0.05F).build()).build())
            .option(Option.<Float>createBuilder().id(id("dungeons/party_finder/sound_volume")).name(text("Volume"))
                .description(text("0 is silent; 1 is full volume. Respects Minecraft's master volume."))
                .binding(dev.eviemod.features.dungeons.PartyFinderAlert.DEFAULT_VOLUME, () -> values.partyFinderSoundVolume,
                    value -> { values.partyFinderSoundVolume = value; draft.choose("dungeons.partyFinderSoundVolume"); })
                .controller(FloatController.createBuilder().range(0.0F, 1.0F).slider(0.05F).build()).build())
            .build());
        category.group(OptionGroup.createBuilder().id(id("dungeons/announce_crit")).name(text("Announce Crit")).collapsed(false)
            .option(toggle("dungeons/announce_crit/enabled", "Announce Crit", "Announce average damage per enemy from Explosive Shot.", false,
                () -> values.announceCrit, value -> { values.announceCrit = value; draft.choose("dungeons.announceCrit"); }))
            .option(Option.<String>createBuilder().id(id("dungeons/announce_crit/template")).name(text("Announcement"))
                .description(text("Use {damage} for damage per enemy."))
                .binding(dev.eviemod.features.dungeons.AnnounceCrit.DEFAULT_TEMPLATE, () -> values.announceCritTemplate,
                    value -> { values.announceCritTemplate = value; draft.choose("dungeons.announceCritTemplate"); })
                .controller(StringController.createBuilder().build()).build())
            .option(toggle("dungeons/announce_crit/party_chat", "Party chat", "Send the announcement to party chat instead of showing it locally.", false,
                () -> values.announceCritPartyChat, value -> { values.announceCritPartyChat = value; draft.choose("dungeons.announceCritPartyChat"); }))
            .build());
        return category.build();
    }
    private static ConfigCategory slayer(ModSettings.Values draft) {
        var values = draft.features.skyblock;
        return ConfigCategory.createBuilder().id(id("slayer")).name(text("Slayer"))
            .option(toggle("slayer/boss_hitboxes", "Slayer Boss Hitboxes",
                "Box your boss. Blaze colors follow attunement. Wolf V uses the solver color and follows the possessed chief.", false,
                () -> values.slayerHitboxes, value -> { values.slayerHitboxes = value; draft.choose("skyblock.slayerHitboxes"); }))
            .option(toggle("slayer/sven_solver", "Wolf Slayer V Solver",
                "Show your Packmaster Soul’s hitbox and draw a line to it. During possession, follow the Alpha Chief hosting it.", false,
                () -> values.svenSolver, value -> { values.svenSolver = value; draft.choose("skyblock.svenSolver"); }))
            .option(Option.<java.awt.Color>createBuilder().id(id("slayer/sven_color")).name(text("Solver Color"))
                .binding(new java.awt.Color(ImportedFeatures.Skyblock.DEFAULT_SVEN_COLOR), () -> new java.awt.Color(values.svenColor),
                    value -> { values.svenColor = value.getRGB() & 0xFFFFFF; draft.choose("skyblock.svenColor"); })
                .controller(ColourController.createBuilder().hasAlpha(false).build()).build()).build();
    }
    private static ConfigCategory commands(ModSettings.Values draft) {
        var category = ConfigCategory.createBuilder().id(id("chat_commands")).name(text("Chat Commands"));
        for (var feature : PartyCommandController.FEATURES) {
            var channels = draft.features.skyblock.partyCommands.getOrDefault(feature.key(), new ImportedFeatures.Channels());
            var group = OptionGroup.createBuilder().id(id("commands/" + feature.key())).name(text(feature.name()))
                .description(text(feature.description())).collapsed(false)
                .option(LabelOption.createBuilder().label(text(feature.description())).build());
            for (var channel : PartyCommandController.CommandChannel.values()) {
                String path = "commands/" + feature.key() + "/" + channel.name().toLowerCase(Locale.ROOT);
                group.option(compactToggle(path, channel.displayName, "", false,
                    () -> switch (channel) { case PARTY -> channels.party; case GUILD -> channels.guild; case COOP -> channels.coop; },
                    value -> { draft.features.skyblock.partyCommands.put(feature.key(), channels); draft.choose("skyblock.partyCommands." + feature.key() + "." + channel.name().toLowerCase(Locale.ROOT)); switch (channel) { case PARTY -> channels.party = value; case GUILD -> channels.guild = value; case COOP -> channels.coop = value; } }));
            }
            category.group(group.build());
        }
        return category.build();
    }
    private static ConfigCategory hotkeys(ModSettings.Values draft) {
        var values = draft.features.skyblock;
        return ConfigCategory.createBuilder().id(id("command_hotkeys")).name(text("Command Hotkeys"))
            .description(text("Bind keys to run chat commands. Use commands with or without a leading slash."))
            .option(toggle("hotkeys/enabled", "Command Hotkeys", "Enable custom command hotkeys.", false,
                () -> values.commandHotkeysEnabled, value -> { values.commandHotkeysEnabled = value; draft.choose("skyblock.commandHotkeysEnabled"); }))
            .option(ButtonOption.createBuilder().id(id("hotkeys/editor")).name(text("Command Hotkeys editor"))
                .description(text("Add, edit and remove command bindings."))
                .tags(text("keybind"), text("keyboard"), text("mouse"), text("command"))
                .prompt(text("Open editor"))
                .action(parent -> dev.eviemod.compat.ClientUi.setScreen(net.minecraft.client.Minecraft.getInstance(),
                    new CommandHotkeysScreen(parent, draft))).build()).build();
    }
}
