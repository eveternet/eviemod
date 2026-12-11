package dev.eviemod.features.slayer;

import dev.eviemod.features.skyblock.SkyblockContext;
import dev.eviemod.features.slayer.SvenEncounter.Role;
import dev.eviemod.paintbrush.EviemodSettings;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.SimpleGizmoCollector;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.DisplaySlot;

public final class SvenClient {
    private record Member(Wolf wolf, ArmorStand tag, ArmorStand ownerTag) {
        boolean present(String player, Role role) {
            return wolf.isAlive() && !wolf.isRemoved() && !tag.isRemoved() && !ownerTag.isRemoved()
                && role == SvenEncounter.role(label(tag)) && player.equals(SvenEncounter.owner(label(ownerTag)));
        }
    }

    private static final Map<Role, Member> members = new EnumMap<>(Role.class);
    private static final Map<Role, Vec3> eligible = new EnumMap<>(Role.class);
    private static final SvenEncounter encounter = new SvenEncounter();
    private static final SimpleGizmoCollector lines = new SimpleGizmoCollector();
    private static ClientLevel level;
    private static Wolf target;
    private static boolean fighting;
    private static int ticksToScan;

    private SvenClient() {}

    public static void initialize() {
        ClientTickEvents.END_CLIENT_TICK.register(SvenClient::tick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> reset());
        LevelExtractionEvents.END_EXTRACTION.register(SvenClient::drawLine);
    }

    private static void reset() {
        clearFight();
        level = null;
        ticksToScan = 0;
        fighting = false;
    }

    private static void clearFight() {
        members.clear();
        eligible.clear();
        encounter.clear();
        target = null;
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
        String player = client.player.getGameProfile().name();
        boolean scan = ticksToScan-- <= 0;
        if (scan) {
            ticksToScan = 4;
            fighting = inFight(level);
            if (!fighting) clearFight();
        }
        if (!fighting) return;

        var boss = members.get(Role.BOSS);
        if (boss != null && !boss.present(player, Role.BOSS)) clearFight();
        members.entrySet().removeIf(entry -> {
            if (entry.getValue().present(player, entry.getKey())) return false;
            encounter.forget(entry.getKey());
            return true;
        });
        if (scan && members.size() < Role.values().length)
            discover(client.player.getBoundingBox().inflate(48), player);
        boss = members.get(Role.BOSS);
        eligible.clear();
        if (boss == null || !boss.wolf.isInvisible()) {
            encounter.clear();
            target = boss == null ? null : boss.wolf;
            return;
        }

        for (var entry : members.entrySet()) {
            Wolf wolf = entry.getValue().wolf;
            if (entry.getKey() != Role.BOSS && wolf.getHealth() > 1) eligible.put(entry.getKey(), wolf.position());
        }
        var host = encounter.possessed(eligible, boss.tag.position());
        target = host == null ? null : members.get(host).wolf;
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

    private static String label(ArmorStand stand) {
        var name = stand.getCustomName();
        return name == null ? "" : name.getString();
    }

    private static void discover(AABB range, String player) {
        var found = new EnumMap<Role, Member>(Role.class);
        var ambiguous = EnumSet.noneOf(Role.class);
        for (ArmorStand owner : level.getEntitiesOfClass(ArmorStand.class, range,
                stand -> player.equals(SvenEncounter.owner(label(stand))))) {
            var tags = level.getEntitiesOfClass(ArmorStand.class, owner.getBoundingBox().inflate(0.1, 1.5, 0.1),
                stand -> SvenEncounter.role(label(stand)) != null);
            if (tags.size() != 1) continue;
            ArmorStand tag = tags.getFirst();
            Role role = SvenEncounter.role(label(tag));
            if (members.containsKey(role)) continue;
            var nearbyOwners = level.getEntitiesOfClass(ArmorStand.class, tag.getBoundingBox().inflate(0.1, 1.5, 0.1),
                stand -> SvenEncounter.owner(label(stand)) != null);
            if (nearbyOwners.size() != 1 || nearbyOwners.getFirst() != owner) continue;
            List<Wolf> wolves = level.getEntitiesOfClass(Wolf.class, tag.getBoundingBox().inflate(0, 1.5, 0),
                wolf -> wolf.isAlive() && !wolf.isBaby());
            if (wolves.size() != 1) continue;
            Wolf wolf = wolves.getFirst();
            if (members.values().stream().anyMatch(member -> member.wolf == wolf)) continue;
            if (found.put(role, new Member(wolf, tag, owner)) != null) ambiguous.add(role);
        }
        for (var entry : found.entrySet()) {
            var member = entry.getValue();
            if (ambiguous.contains(entry.getKey())) continue;
            if (found.values().stream().anyMatch(other -> other != member && other.wolf == member.wolf)) continue;
            members.put(entry.getKey(), member);
        }
    }

    public static void soulParticle(double x, double y, double z) {
        if (eligible.isEmpty() || !EviemodSettings.features().skyblock.svenSolver) return;
        if (level != Minecraft.getInstance().level || !members.get(Role.BOSS).wolf.isInvisible()) return;
        encounter.particle(eligible, new Vec3(x, y, z));
    }

    public static int outline(Wolf wolf) {
        if (wolf != target || !wolf.isAlive() || !EviemodSettings.features().skyblock.svenSolver) return 0;
        return 0xFF000000 | EviemodSettings.features().skyblock.svenColor;
    }

    private static void drawLine(LevelExtractionContext context) {
        if (target == null || level != context.level()) return;
        int color = outline(target);
        if (color == 0) return;
        var camera = context.camera();
        var from = camera.position().add(new Vec3(camera.forwardVector()).scale(0.1));
        float partial = camera.getCameraEntityPartialTicks(context.deltaTracker());
        var to = target.getPosition(partial).add(0, target.getBbHeight() * 0.5, 0);
        try (var collector = Gizmos.withCollector(lines)) {
            Gizmos.line(from, to, color, 2f).setAlwaysOnTop();
        }
        context.levelRenderer().addMainThreadGizmos(lines.drainGizmos());
    }
}
