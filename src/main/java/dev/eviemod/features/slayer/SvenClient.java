package dev.eviemod.features.slayer;

import dev.eviemod.features.skyblock.SkyblockContext;
import dev.eviemod.paintbrush.EviemodSettings;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.SimpleGizmoCollector;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.DisplaySlot;

public final class SvenClient {
    private static final SimpleGizmoCollector lines = new SimpleGizmoCollector();
    private static ClientLevel level;
    private static SvenTracker fight;
    private static int ticksToScan;

    private SvenClient() {}

    public static void initialize() {
        ClientTickEvents.END_CLIENT_TICK.register(SvenClient::tick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> reset());
        LevelExtractionEvents.END_EXTRACTION.register(SvenClient::drawLine);
    }

    private static void reset() {
        fight = null;
        level = null;
        ticksToScan = 0;
    }

    private static void tick(Minecraft client) {
        if (!EviemodSettings.features().skyblock.svenSolver || client.player == null || client.level == null
            || !SkyblockContext.isHypixelServer(client)) {
            if (level != null) reset();
            return;
        }
        if (level != client.level) {
            reset();
            level = client.level;
        }
        boolean scan = ticksToScan-- <= 0;
        if (scan) {
            ticksToScan = 4;
            if (!inFight(level)) fight = null;
            else if (fight == null) fight = new SvenTracker(level, client.player.getGameProfile().name());
        }
        if (fight != null) fight.tick(client.player.getBoundingBox(), scan);
    }

    private static boolean inFight(ClientLevel world) {
        var board = world.getScoreboard();
        var sidebar = board.getDisplayObjective(DisplaySlot.SIDEBAR);
        if (sidebar == null) return false;
        var rows = board.listPlayerScores(sidebar).stream().filter(entry -> !entry.isHidden()).map(entry -> {
            if (entry.display() != null) return entry.display().getString();
            var team = board.getPlayersTeam(entry.owner());
            return team == null ? entry.owner() : team.getPlayerPrefix().getString() + team.getPlayerSuffix().getString();
        }).toList();
        return SvenEncounter.activeSidebar(sidebar.getDisplayName().getString(), rows);
    }

    public static void onEntityData(int id) {
        if (fight != null && level == Minecraft.getInstance().level && EviemodSettings.features().skyblock.svenSolver
            && level.getEntity(id) instanceof ArmorStand tag) fight.onNameUpdate(tag);
    }

    public static void soulParticle(double x, double y, double z) {
        if (fight != null && level == Minecraft.getInstance().level && EviemodSettings.features().skyblock.svenSolver)
            fight.soulParticle(x, y, z);
    }

    public static int outline(Entity entity) {
        if (fight == null || fight.target() != entity || !entity.isAlive() || !EviemodSettings.features().skyblock.svenSolver) return 0;
        return 0xFF000000 | EviemodSettings.features().skyblock.svenColor;
    }

    private static void drawLine(LevelExtractionContext context) {
        if (fight == null || level != context.level() || !EviemodSettings.features().skyblock.svenSolver) return;
        var endpoint = fight.lineTarget();
        if (endpoint == null || !endpoint.isAlive()) return;
        int color = 0xFF000000 | EviemodSettings.features().skyblock.svenColor;
        var camera = context.camera();
        var from = camera.position().add(new Vec3(camera.forwardVector()).scale(0.1));
        float partial = camera.getCameraEntityPartialTicks(context.deltaTracker());
        var to = endpoint.getPosition(partial).add(0, endpoint.getBbHeight() * 0.5, 0);
        try (var collector = Gizmos.withCollector(lines)) {
            Gizmos.line(from, to, color, 4f).setAlwaysOnTop();
        }
        context.levelRenderer().addMainThreadGizmos(lines.drainGizmos());
    }
}
