package dev.eviemod.paintbrush;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Settings only. Features remain off until explicitly enabled. */
public final class ImportedFeatures {
    public LavaToWater lavaToWater = new LavaToWater();
    public static final class LavaToWater {
        public static final int DEFAULT_TINT = 0x3F76E4;
        public boolean enabled = false;
        public boolean colorTint = false;
        public int tintColor = DEFAULT_TINT;
        public boolean hideFog = false;
    }
    public Skyblock skyblock = new Skyblock();
    public Dungeons dungeons = new Dungeons();
    public static final class Dungeons {
        public boolean cellsAlignmentTimer = false;
        public boolean partyFinderAlert = false;
        public String partyFinderSubtitle = dev.eviemod.features.dungeons.PartyFinderAlert.DEFAULT_SUBTITLE;
        public boolean partyFinderSound = false;
        public String partyFinderSoundId = dev.eviemod.features.dungeons.PartyFinderAlert.DEFAULT_SOUND;
        public float partyFinderSoundVolume = dev.eviemod.features.dungeons.PartyFinderAlert.DEFAULT_VOLUME;
        public float partyFinderSoundPitch = dev.eviemod.features.dungeons.PartyFinderAlert.DEFAULT_PITCH;
        public boolean announceCrit = false;
        public boolean announceCritPartyChat = false;
        public String announceCritTemplate = dev.eviemod.features.dungeons.AnnounceCrit.DEFAULT_TEMPLATE;
    }
    public Garden garden = new Garden();
    // Sole backing value for Disable Unintended Equip Animations; retain the legacy key and migration.
    public SoulWhip soulWhip = new SoulWhip();
    public static final class SoulWhip { public boolean enabled = false; }
    public static final class Skyblock {
        public static final int DEFAULT_SVEN_COLOR = 0x00FF00;
        public boolean slayerHitboxes = false;
        public boolean svenSolver = false;
        public int svenColor = DEFAULT_SVEN_COLOR;
        public boolean noammScoreSync = false;
        public boolean noBarrierEffects = false;
        public boolean maxTenHearts = false;
        public boolean commandHotkeysEnabled = false;
        public List<Hotkey> commandHotkeys = new ArrayList<>();
        public Map<String, Channels> partyCommands = new LinkedHashMap<>();
        public Channels channels(String key) { return partyCommands.computeIfAbsent(key, ignored -> new Channels()); }
    }
    public static final class Channels {
        public boolean party = false;
        public boolean guild = false;
        public boolean coop = false;
    }
    public static final class Hotkey {
        public int key = -1;
        public String command = "";
        // Missing in older configs: retain the existing binding's behavior.
        public boolean disabled = false;
    }
    public static final class Garden {
        public boolean mouseLock = false;
        public int teleportPlot = 1;
        public Map<String, String> keys = new LinkedHashMap<>();
    }
    static final class Migrations {
        boolean skyblock, garden, soulWhip;
    }
}
