// Adapted from CaribouStonks by Siroz555. SPDX-License-Identifier: LGPL-3.0-only
package dev.eviemod.features.slayer;

import java.util.Comparator;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.AABB;

/** Supplies the owned boss, name stand and chief updates that the upstream slayer manager provides. */
final class SvenTracker {
    private final ClientLevel level;
    private final String player;
    private final SvenBossFeature solver = new SvenBossFeature();
    private Wolf boss;
    private ArmorStand bossTag;

    SvenTracker(ClientLevel level, String player) {
        this.level = level;
        this.player = player;
    }

    Entity target() { return solver.target(); }
    Entity lineTarget() {
        if (target() != null) return target();
        return boss != null && boss.isInvisible() ? bossTag : null;
    }

    void tick(AABB playerBounds, boolean scan) {
        if (boss != null && !boss.isAlive()) {
            boss = null;
            bossTag = null;
            solver.reset();
        }
        if (bossTag != null && bossTag.isRemoved()) bossTag = null;
        if (scan) {
            var tags = level.getEntitiesOfClass(ArmorStand.class, playerBounds.inflate(48), ArmorStand::hasCustomName);
            if (bossTag == null) {
                for (ArmorStand tag : tags) tryBindBoss(tag);
            }
            if (boss != null) {
                for (ArmorStand tag : tags) observeChief(tag);
            }
        }
        solver.tick(boss, bossTag);
    }

    void onNameUpdate(ArmorStand tag) {
        if (!tag.hasCustomName()) return;
        tryBindBoss(tag);
        if (boss != null) observeChief(tag);
    }

    private void tryBindBoss(ArmorStand tag) {
        if (bossTag != null || !SvenEncounter.bossName(label(tag)) || !owned(level, player, tag)) return;
        if (boss == null) {
            List<Wolf> wolves = level.getEntitiesOfClass(Wolf.class, tag.getBoundingBox().inflate(0, 1.5, 0),
                wolf -> wolf.isAlive() && !wolf.isBaby() && !solver.tracks(wolf));
            // SlayerManager.findClosestEntity prefers matching spawn age, then distance.
            boss = wolves.stream().min(Comparator.<Wolf>comparingInt(w -> Math.abs(w.tickCount - tag.tickCount))
                .thenComparingDouble(tag::distanceToSqr)).orElse(null);
        } else if (!boss.isInvisible() && !boss.getBoundingBox().intersects(tag.getBoundingBox().inflate(0, 1.5, 0))) {
            return;
        }
        if (boss != null) bossTag = tag;
    }

    private void observeChief(ArmorStand tag) {
        ChiefType type = ChiefType.fromName(SvenEncounter.plain(label(tag)));
        if (type != null && owned(level, player, tag)) solver.observeChief(level, tag, type, boss);
    }

    static boolean owned(ClientLevel level, String player, ArmorStand tag) {
        boolean local = false;
        for (var stand : level.getEntitiesOfClass(ArmorStand.class, tag.getBoundingBox().inflate(0.1, 1.5, 0.1),
                ArmorStand::hasCustomName)) {
            String owner = SvenEncounter.owner(label(stand));
            if (owner == null) continue;
            if (!player.equals(owner)) return false;
            local = true;
        }
        return local;
    }

    void soulParticle(double x, double y, double z) { solver.soulParticle(x, y, z); }

    static String label(ArmorStand stand) {
        var name = stand.getCustomName();
        return name == null ? "" : name.getString();
    }
}
