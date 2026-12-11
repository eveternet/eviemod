package dev.eviemod.features.slayer;

import dev.eviemod.compat.ClientUi;
import java.nio.file.Files;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import org.slf4j.LoggerFactory;

/** Runs the production body discovery, possession scoring and renderer target selection in an offline client world. */
public final class SvenPossessionSmokeTest {
    private static int nextEntityId = 1_000_000;
    private boolean started;
    private boolean exercised;

    public void start() {
        ClientLifecycleEvents.CLIENT_STARTED.register(client -> {
            client.options.onboardAccessibility = false;
            client.options.pauseOnLostFocus = false;
            ClientUi.setScreen(client, new TitleScreen());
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
            } else if (started && !exercised && client.player != null && client.level != null && client.player.tickCount > 20) {
                exercised = true;
                exercise(client.level, client.player.position().add(0, 8, 0));
                LoggerFactory.getLogger("eviemod-fixture").info("EVIEMOD_SVEN_POSSESSION_OK");
                client.stop();
            }
        });
    }

    private static void exercise(ClientLevel world, Vec3 at) {
        var tracker = new SvenTracker(world, "Eve");
        Wolf boss = wolf(world, at);
        var range = boss.getBoundingBox();
        var bossTag = stand(world, at, "☠ Packmaster Soul 60M/60M❤");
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
        var replacement = stand(world, host, "☠ Packmaster Soul 60M/60M❤");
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
        stand.setCustomName(Component.literal(text));
        stand.setId(nextEntityId++);
        world.addEntity(stand);
        return stand;
    }

    private static void check(boolean pass, String phase) {
        if (!pass) throw new AssertionError("Sven possession fixture failed during " + phase);
    }
}
