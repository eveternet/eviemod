package dev.eviemod.features.slayer;

import dev.eviemod.compat.ClientUi;
import dev.eviemod.paintbrush.EviemodSettings;
import java.nio.file.Files;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.SimpleGizmoCollector;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import org.slf4j.LoggerFactory;

/** Runs the production body discovery, possession scoring and renderer target selection in an offline client world. */
public final class SvenPossessionSmokeTest {
    private static int nextEntityId = 1_000_000;
    private boolean started;
    private boolean exercised;
    private int outlinedFrames;
    private int sceneTicks;
    private boolean captureRequested;
    private static final int OUTLINE = 0xFF7933;
    private static final String BOSS_LABEL = "[Lv512] \uE071\uE078 ☠ Packmaster Soul 39.6M/60M❤";

    public void start() {
        ClientLifecycleEvents.CLIENT_STARTED.register(client -> {
            client.options.onboardAccessibility = false;
            client.options.pauseOnLostFocus = false;
            ClientUi.setScreen(client, new TitleScreen());
        });
        LevelExtractionEvents.END_EXTRACTION.register(context -> {
            if (!exercised || captureRequested) return;
            var state = context.levelState();
            if (state.shouldShowEntityOutlines && state.entityRenderStates.stream().anyMatch(entity ->
                entity.entityType == EntityTypes.WOLF && entity.outlineColor == (0xff000000 | OUTLINE))) {
                outlinedFrames++;
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (!started && ClientUi.screen(client) instanceof TitleScreen title && ClientUi.overlay(client) == null) {
                started = true;
                var worlds = client.createWorldOpenFlows();
                String save = "SvenFixture";
                if (Files.exists(client.gameDirectory.toPath().resolve("saves").resolve(save).resolve("level.dat")))
                    worlds.openWorld(save, () -> client.stop());
                else worlds.createFreshLevel(save, MinecraftServer.DEMO_SETTINGS, WorldOptions.DEMO_OPTIONS,
                    WorldPresets::createNormalWorldDimensions, title);
            } else if (started && !exercised && client.player != null && client.level != null && client.player.tickCount > 20
                && ClientUi.screen(client) == null && ClientUi.overlay(client) == null) {
                exercised = true;
                exercise(client.level, client.player.position().add(0, 8, 0));
                prepareOutlineScene(client);
            } else if (exercised && !captureRequested && (++sceneTicks >= 600 || outlinedFrames >= 3)) {
                captureRequested = true;
                Screenshot.takeScreenshot(ClientUi.mainRenderTarget(client), image -> {
                    try (image) {
                        int pixels = 0, minX = image.getWidth(), minY = image.getHeight(), maxX = 0, maxY = 0;
                        int cx = image.getWidth() / 2, cy = image.getHeight() / 2;
                        for (int y = cy / 2; y < cy + cy / 2; y++) {
                            for (int x = cx / 2; x < cx + cx / 2; x++) {
                                int pixel = image.getPixel(x, y);
                                if (Math.abs((pixel >> 16 & 255) - 255) > 12 || Math.abs((pixel >> 8 & 255) - 121) > 12
                                    || Math.abs((pixel & 255) - 51) > 12) continue;
                                pixels++;
                                minX = Math.min(minX, x);
                                maxX = Math.max(maxX, x);
                                minY = Math.min(minY, y);
                                maxY = Math.max(maxY, y);
                            }
                        }
                        image.writeToFile(client.gameDirectory.toPath().resolve("sven-outline.png"));
                        check(outlinedFrames >= 3 && pixels >= 30 && maxX - minX >= 12 && maxY - minY >= 12,
                            "rendered wolf silhouette (" + outlinedFrames + " outlined frames, " + pixels + " orange pixels)");
                        LoggerFactory.getLogger("eviemod-fixture").info("EVIEMOD_SVEN_POSSESSION_OK");
                        client.stop();
                    } catch (java.io.IOException e) {
                        throw new java.io.UncheckedIOException(e);
                    }
                });
            }
        });
    }

    private static void prepareOutlineScene(Minecraft client) {
        Vec3 at = client.player.position().add(0, 50, 0);
        Wolf camera = wolf(client.level, at);
        camera.setNoGravity(true);
        camera.setYRot(0);
        camera.setXRot(0);
        camera.setOldPosAndRot();
        client.setCameraEntity(camera);
        Vec3 point = at.add(0, 0, 4);
        Wolf wolf = wolf(client.level, point);
        wolf.setNoGravity(true);
        wolf.setYRot(90);
        wolf.setYBodyRot(90);
        wolf.setYHeadRot(90);
        wolf.setOldPosAndRot();
        stand(client.level, point, BOSS_LABEL);
        stand(client.level, point, "Eve's SLAYER BOSS");
        var tracker = new SvenTracker(client.level, "Eve");
        tracker.tick(wolf.getBoundingBox(), true);
        check(tracker.target() == wolf, "decorated boss selected for rendering");

        // Install the offline encounter only in this fixture process. The production server gate stays intact.
        try {
            var field = SvenClient.class.getDeclaredField("fight");
            field.setAccessible(true);
            field.set(null, tracker);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
        var settings = EviemodSettings.features().skyblock;
        settings.svenSolver = true;
        settings.svenColor = OUTLINE;
        var dispatcher = client.getEntityRenderDispatcher();
        var state = dispatcher.extractEntity(wolf, 1);
        check(state.appearsGlowing() && state.outlineColor == (0xff000000 | OUTLINE), "wolf renderer outline");
        check(dispatcher.extractEntity(camera, 1).outlineColor != state.outlineColor, "unrelated wolf renderer");
    }

    private static void exerciseInferno(ClientLevel world, Vec3 at) {
        var blaze = new Blaze(EntityTypes.BLAZE, world);
        blaze.setId(nextEntityId++);
        blaze.setPos(at);
        world.addEntity(blaze);
        stand(world, at, "☠ Inferno Demonlord 10M❤");
        var timer = stand(world, at, "ASHEN 02:10");
        var range = blaze.getBoundingBox();
        check(SlayerHitboxes.scan(world, range, "Eve", SlayerQuest.INFERNO).isEmpty(), "unowned Blaze");
        stand(world, at, "Eve's SLAYER BOSS");
        var boxes = SlayerHitboxes.scan(world, range, "Eve", SlayerQuest.INFERNO);
        check(boxes.size() == 1 && boxes.getFirst().body() == blaze, "owned Blaze");
        var collector = new SimpleGizmoCollector();
        try (var ignored = Gizmos.withCollector(collector)) {
            boxes.getFirst().draw(1);
            check(collector.drainGizmos().size() == 1, "Ashen hitbox");
            timer.setCustomName(Component.literal("02:09"));
            boxes.getFirst().draw(1);
            check(collector.drainGizmos().isEmpty(), "missing attunement");
            timer.setCustomName(Component.literal("AURIC 02:08"));
            boxes.getFirst().draw(1);
            check(collector.drainGizmos().size() == 1, "Auric hitbox");
        }
        stand(world, at, "Other's SLAYER BOSS");
        check(SlayerHitboxes.scan(world, range, "Eve", SlayerQuest.INFERNO).isEmpty(), "conflicting owners");
    }

    private static void exercise(ClientLevel world, Vec3 at) {
        exerciseInferno(world, at.add(0, 8, 0));
        var tracker = new SvenTracker(world, "Eve");
        Wolf boss = wolf(world, at);
        var range = boss.getBoundingBox();
        var bossTag = stand(world, at, BOSS_LABEL);
        var bossOwner = stand(world, at, "Eve's SLAYER BOSS");
        var nearby = world.getEntitiesOfClass(ArmorStand.class, range.inflate(48), ArmorStand::hasCustomName);
        check(nearby.contains(bossTag) && nearby.contains(bossOwner), "fixture hologram insertion: " + nearby);
        check(world.getEntitiesOfClass(Wolf.class, bossTag.getBoundingBox().inflate(0, 1.5, 0),
            wolf -> wolf.isAlive() && !wolf.isBaby()).contains(boss), "fixture boss insertion: " + boss.getBoundingBox()
                + " tag=" + bossTag.getBoundingBox() + " health=" + boss.getHealth());
        tracker.tick(range, true);
        check(tracker.target() == boss && tracker.lineTarget() == boss, "visible boss");

        // Chief arrives beneath the tracked boss and both local ownership plates.
        Wolf chief = wolf(world, at);
        chief.setBaby(true);
        var chiefTag = stand(world, at, "[Lv356]  ☠ Warrior Wolf 8M/8M\uE010");
        var chiefOwner = stand(world, at, "Eve's SLAYER BOSS");
        boss.setInvisible(true);
        bossTag.setCustomName(null);
        tracker.tick(range, true);
        check(tracker.target() == null && tracker.lineTarget() == bossTag, "first possession frame");

        Vec3 host = at.add(6, 0, 0);
        chief.setPos(host);
        chiefTag.setPos(host.add(0, 1, 0));
        chiefOwner.setPos(host.add(0, 1, 0));
        bossTag.setPos(host.add(0, 1, 0));
        world.removeEntity(bossOwner.getId(), Entity.RemovalReason.DISCARDED);
        tracker.tick(range, false);
        tracker.tick(range, false);
        check(tracker.target() == chief && tracker.lineTarget() == chief, "tracked host after ownership plate removal");

        world.removeEntity(bossTag.getId(), Entity.RemovalReason.DISCARDED);
        var replacement = stand(world, host, BOSS_LABEL);
        stand(world, host, "Eve's SLAYER BOSS");
        chief.setHealth(1);
        tracker.tick(range, true);
        check(tracker.target() == null && tracker.lineTarget() == replacement, "replaced boss tag and stunned host");

        world.removeEntity(replacement.getId(), Entity.RemovalReason.DISCARDED);
        Vec3 other = at.add(-7, 0, 0);
        wolf(world, other);
        stand(world, other, "Ranger Wolf");
        stand(world, other, "Other's SLAYER BOSS");
        tracker.tick(range, true);
        tracker.soulParticle(other.x, other.y + 0.5, other.z);
        tracker.tick(range, false);
        check(tracker.lineTarget() == null, "foreign chief");

        chief.setHealth(8);
        tracker.tick(range, false);
        tracker.soulParticle(host.x, host.y + 0.5, host.z);
        tracker.tick(range, false);
        check(tracker.target() == chief && tracker.lineTarget() == chief, "particle tracking without boss hologram");
        boss.setInvisible(false);
        tracker.tick(range, false);
        check(tracker.target() == boss && tracker.lineTarget() == boss, "return to the visible boss");
    }

    private static Wolf wolf(ClientLevel world, Vec3 at) {
        Wolf wolf = new Wolf(EntityTypes.WOLF, world);
        wolf.setPos(at);
        wolf.setId(nextEntityId++);
        world.addEntity(wolf);
        return wolf;
    }

    private static ArmorStand stand(ClientLevel world, Vec3 at, String text) {
        var stand = new ArmorStand(world, at.x, at.y + 1, at.z);
        stand.setInvisible(true);
        stand.setCustomName(Component.literal(text));
        stand.setId(nextEntityId++);
        world.addEntity(stand);
        return stand;
    }

    private static void check(boolean pass, String phase) {
        if (!pass) throw new AssertionError("Sven possession fixture failed during " + phase);
    }
}
