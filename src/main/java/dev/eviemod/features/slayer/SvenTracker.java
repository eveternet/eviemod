package dev.eviemod.features.slayer;

import dev.eviemod.features.slayer.SvenEncounter.Role;
import java.util.EnumMap;
import java.util.EnumSet;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Tracks bodies for one confirmed local fight. Holograms supply evidence and can be replaced independently. */
final class SvenTracker {
    private record Member(Wolf wolf, ArmorStand tag, ArmorStand owner) {
        boolean present(Role role, String player) {
            if (!wolf.isAlive() || wolf.isRemoved()) return false;
            Role named = tag.isRemoved() ? null : SvenEncounter.role(label(tag));
            String claimed = owner.isRemoved() ? null : SvenEncounter.owner(label(owner));
            return (named == null || named == role) && (claimed == null || player.equals(claimed));
        }

        boolean hasTag(Role role) {
            return !tag.isRemoved() && SvenEncounter.role(label(tag)) == role;
        }
    }

    private final ClientLevel level;
    private final String player;
    private final EnumMap<Role, Member> members = new EnumMap<>(Role.class);
    private final EnumMap<Role, Vec3> eligible = new EnumMap<>(Role.class);
    private final SvenEncounter encounter = new SvenEncounter();
    private Wolf target;
    private Entity lineTarget;

    SvenTracker(ClientLevel level, String player) {
        this.level = level;
        this.player = player;
    }

    Wolf target() { return target; }
    Entity lineTarget() { return lineTarget; }

    void tick(AABB playerBounds, boolean scan) {
        members.entrySet().removeIf(entry -> {
            if (entry.getValue().present(entry.getKey(), player)) return false;
            if (entry.getKey() == Role.BOSS) encounter.clear();
            else encounter.forget(entry.getKey());
            return true;
        });
        if (scan) discover(playerBounds.inflate(48));
        Member boss = members.get(Role.BOSS);
        eligible.clear();
        if (boss == null || !boss.wolf.isInvisible()) {
            encounter.clear();
            target = boss == null ? null : boss.wolf;
            lineTarget = target;
            return;
        }
        members.forEach((role, member) -> {
            if (role != Role.BOSS && member.wolf.getHealth() > 1) eligible.put(role, member.wolf.position());
        });
        // The verified stand can change its displayed text during possession without changing identity.
        ArmorStand anchor = boss.tag.isRemoved() ? null : boss.tag;
        Role host = encounter.possessed(eligible, anchor == null ? boss.wolf.position() : anchor.position());
        target = host == null ? null : members.get(host).wolf;
        // The boss hologram follows its host. It can guide the line before we can outline a chief.
        lineTarget = target != null ? target : anchor;
    }

    void soulParticle(double x, double y, double z) {
        if (!eligible.isEmpty() && members.get(Role.BOSS).wolf.isInvisible())
            encounter.particle(eligible, new Vec3(x, y, z));
    }

    private void discover(AABB range) {
        if (members.size() == Role.values().length && members.get(Role.BOSS).hasTag(Role.BOSS)) return;
        var found = new EnumMap<Role, Member>(Role.class);
        var ambiguous = EnumSet.noneOf(Role.class);
        for (ArmorStand tag : level.getEntitiesOfClass(ArmorStand.class, range, ArmorStand::hasCustomName)) {
            Role role = SvenEncounter.role(label(tag));
            if (role == null) continue;
            Member known = members.get(role);
            if (known != null && (role != Role.BOSS || known.hasTag(role))) continue;
            ArmorStand owner = localOwner(tag, known);
            if (owner == null) continue;
            Wolf wolf;
            if (known != null && known.wolf.isInvisible()) {
                // Only the already-owned hidden boss can have its tag floating away from its body.
                wolf = known.wolf;
            } else {
                var wolves = level.getEntitiesOfClass(Wolf.class, tag.getBoundingBox().inflate(0, 1.5, 0),
                    body -> body.isAlive() && (role != Role.BOSS || !body.isBaby())
                        && (known != null ? body == known.wolf : members.values().stream().noneMatch(m -> m.wolf == body)));
                if (wolves.size() != 1) continue;
                wolf = wolves.getFirst();
            }
            if (found.put(role, new Member(wolf, tag, owner)) != null) ambiguous.add(role);
        }
        for (var entry : found.entrySet()) {
            Member member = entry.getValue();
            if (!ambiguous.contains(entry.getKey())
                && found.values().stream().noneMatch(other -> other != member && (other.wolf == member.wolf || other.owner == member.owner)))
                members.put(entry.getKey(), member);
        }
    }

    private ArmorStand localOwner(ArmorStand tag, Member known) {
        ArmorStand local = null;
        for (ArmorStand stand : level.getEntitiesOfClass(ArmorStand.class, tag.getBoundingBox().inflate(0.1, 1.5, 0.1),
                ArmorStand::hasCustomName)) {
            String name = SvenEncounter.owner(label(stand));
            if (name == null) continue;
            if (!name.equals(player)) return null;
            if (members.values().stream().noneMatch(member -> member != known && member.owner == stand)) local = stand;
        }
        return local;
    }

    private static String label(ArmorStand stand) {
        var name = stand.getCustomName();
        return name == null ? "" : name.getString();
    }
}
