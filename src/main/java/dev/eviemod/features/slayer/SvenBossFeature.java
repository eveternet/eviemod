// Adapted from CaribouStonks by Siroz555. SPDX-License-Identifier: LGPL-3.0-only
package dev.eviemod.features.slayer;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.Comparator;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * Wolf Tier V Solver
 * <p>
 * Cible : Boss visible = le boss, Boss invisible (possession) = l'Alpha Chief possédé
 * <p>
 * Le nametag du boss reste visible et flotte au-dessus du chief possédé. À chaque tick de possession,
 * le chief le plus proche du nametag (dist horizontale, avec {@link #PROXIMITY_RADIUS_SQR}) reçoit
 * une preuve. Les particules {@code SOUL} qui apparait sur un chief sont un indice en plus.
 * <p>
 * Chaque chief a un score qui s'estompe vite ({@link AlphaChief#tick(boolean)})
 * Le chief ciblé est celui qui dépasse {@link #MIN_EVIDENCE}, et la cible ne change
 * que si autre le dépasse d'au moins {@link #SWITCH_MARGIN} (hystérésis, pour éviter les écarts).
 * Un chief étourdi (tué, PV à "1" côté client) ne peut pas être possédé, donc ignoré.
 * <p>
 * L'analyse des comportements de chiefs, comme la vitesse du Warrior, les sauts du Ranger,
 * les TP de l'Explosive et les Fangs du Howling ne sont pas fiable.
 * Le Warrior court aussi quand il n'est pas possédé, les chiefs se repositionnent
 * au début de chaque possession (false TP), les Fangs apparaissent que plus tard.
 */
final class SvenBossFeature {
    private static final double PROXIMITY_RADIUS_SQR = 1.5D * 1.5D;
    private static final double PROXIMITY_EVIDENCE = 1.5D; // Par tick
    private static final double SOUL_PARTICLE_RADIUS_SQR = 2.0D * 2.0D;
    private static final double SOUL_PARTICLE_EVIDENCE = 4D;
    private static final double MIN_EVIDENCE = 3D;
    private static final double SWITCH_MARGIN = 2D; // Hystérésis, ça évite de changer de cible sur un léger écart

    private final Int2ObjectMap<AlphaChief> chiefs = new Int2ObjectOpenHashMap<>();

    private @Nullable Entity target;
    private @Nullable AlphaChief possessed;
    private boolean possessing;

    Entity target() { return target; }

    void tick(Entity boss, ArmorStand nameTag) {
        if (boss == null) {
            target = null;
            return;
        }

        boolean hidden = boss.isInvisible();
        if (hidden != possessing) {
            possessing = hidden;
            possessed = null;
        }

        chiefs.values().removeIf(AlphaChief::isGone);
        for (AlphaChief chief : chiefs.values()) {
            chief.tick(possessing);
        }

        if (!possessing) {
            target = boss;
            return;
        }

        creditChiefNearBoss(boss, nameTag);
        possessed = selectPossessed();
        target = possessed != null ? possessed.entity() : null;
    }

    void observeChief(ClientLevel level, ArmorStand tag, ChiefType type, Entity boss) {
        if (hasChief(type)) return;
        Entity body = level.getEntities(tag, tag.getBoundingBox().inflate(0, 1.5, 0),
                e -> e instanceof Mob && e.isAlive() && e != boss && !chiefs.containsKey(e.getId()))
            .stream().min(Comparator.comparingDouble(tag::distanceToSqr)).orElse(null);
        if (body != null) chiefs.put(body.getId(), new AlphaChief(body, type));
    }

    boolean tracks(Entity entity) { return chiefs.containsKey(entity.getId()); }

    void soulParticle(double x, double y, double z) {
        if (!possessing) return;
        AlphaChief closest = null;
        double best = SOUL_PARTICLE_RADIUS_SQR;
        for (AlphaChief chief : chiefs.values()) {
            if (chief.isStunned()) continue;

            Vec3 position = chief.entity().position();
            double dx = position.x - x;
            double dy = position.y + 0.5D - y;
            double dz = position.z - z;
            double distance = dx * dx + dy * dy + dz * dz;
            if (distance <= best) {
                best = distance;
                closest = chief;
            }
        }

        if (closest != null) {
            closest.addEvidence(SOUL_PARTICLE_EVIDENCE);
        }
    }

    /**
     * Pendant une possession, le nametag du boss (visible) flotte au-dessus du chief possédé.
     * Le chief non étourdi le plus proche à l'horizontale reçoit une preuve à chaque tick.
     */
    private void creditChiefNearBoss(@NonNull Entity boss, @Nullable ArmorStand nameTag) {
        Vec3 anchor = (nameTag != null ? nameTag : boss).position();

        AlphaChief closest = null;
        double best = PROXIMITY_RADIUS_SQR;
        for (AlphaChief chief : chiefs.values()) {
            if (chief.isStunned()) continue;

            Vec3 position = chief.entity().position();
            // Simple horizontal distance check.
            // Au lieu Math.hypot car ce sont toujours des positifs, puis aussi "plus simple".
            double dx = position.x - anchor.x;
            double dz = position.z - anchor.z;
            double distanceSqr = dx * dx + dz * dz;
            if (distanceSqr <= best) {
                best = distanceSqr;
                closest = chief;
            }
        }

        if (closest != null) {
            closest.addEvidence(PROXIMITY_EVIDENCE);
        }
    }

    @Nullable
    private AlphaChief selectPossessed() {
        if (possessed != null && (possessed.isGone() || possessed.isStunned())) {
            possessed = null;
        }

        AlphaChief best = null;
        double bestScore = MIN_EVIDENCE;
        for (AlphaChief chief : chiefs.values()) {
            if (!chief.isStunned() && chief.evidence() > bestScore) {
                best = chief;
                bestScore = chief.evidence();
            }
        }

        if (best == null) return possessed;
        if (possessed != null && possessed != best && bestScore < possessed.evidence() + SWITCH_MARGIN) {
            return possessed;
        }
        return best;
    }

    private boolean hasChief(@NonNull ChiefType type) {
        for (AlphaChief chief : chiefs.values()) {
            if (chief.type() == type) return true;
        }
        return false;
    }

    void reset() {
        chiefs.clear();
        target = null;
        possessed = null;
        possessing = false;
    }
}
