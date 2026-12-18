package dev.eviemod.features.slayer;

import java.util.List;
import java.util.ArrayList;
import java.util.regex.Pattern;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.AABB;

record SlayerHitboxes(LivingEntity body, ArmorStand timer, boolean inferno) {
    private static final Pattern TIME = Pattern.compile("\\b[0-9]{2}:[0-5][0-9]\\b");
    private static final int CYAN = 0x00FFFF;

    static int color(String timer, boolean inferno) {
        String text = SvenEncounter.plain(timer);
        if (!TIME.matcher(text).find()) return -1;
        if (!inferno) return CYAN;
        int space = text.indexOf(' ');
        if (space < 0) return -1;
        return switch (text.substring(0, space)) {
            case "ASHEN" -> 0;
            case "SPIRIT" -> 0xFFFFFF;
            case "AURIC" -> 0xFFFF00;
            case "CRYSTAL" -> CYAN;
            default -> -1;
        };
    }

    static List<SlayerHitboxes> scan(ClientLevel world, AABB range, String player, SlayerQuest quest) {
        var results = new ArrayList<SlayerHitboxes>();
        boolean inferno = quest == SlayerQuest.INFERNO;
        for (var tag : world.getEntitiesOfClass(ArmorStand.class, range.inflate(48), ArmorStand::hasCustomName)) {
            String label = SvenEncounter.plain(SvenTracker.label(tag));
            if (!quest.matchesLabel(label) || !SvenTracker.owned(world, player, tag)) continue;
            var column = tag.getBoundingBox().inflate(0.1, 1.5, 0.1);
            var timers = world.getEntitiesOfClass(ArmorStand.class, column,
                stand -> stand != tag && color(SvenTracker.label(stand), inferno) >= 0);
            if (timers.size() != 1) continue;
            var bodies = world.getEntitiesOfClass(LivingEntity.class, tag.getBoundingBox().inflate(0.1, 3, 0.1),
                mob -> mob.isAlive() && matches(quest, mob, label));
            if (bodies.size() == 1) results.add(new SlayerHitboxes(bodies.getFirst(), timers.getFirst(), inferno));
        }
        return results;
    }

    private static boolean matches(SlayerQuest quest, LivingEntity mob, String label) {
        var type = mob.getType();
        return switch (quest) {
            case REVENANT -> type == EntityTypes.ZOMBIE;
            case TARANTULA -> type == EntityTypes.SPIDER;
            case WOLF -> mob instanceof Wolf && !mob.isBaby();
            case WOLF_V -> false; // SvenTracker resolves possession.
            case VOIDGLOOM -> type == EntityTypes.ENDERMAN;
            case VAMPIRE -> type == EntityTypes.PLAYER && mob.getUUID().version() == 2;
            case INFERNO -> label.contains("Inferno Demonlord") ? type == EntityTypes.BLAZE
                : type == EntityTypes.ZOMBIFIED_PIGLIN || type == EntityTypes.WITHER_SKELETON;
        };
    }

    void draw(float partial) {
        if (timer.isAlive()) draw(body, partial, color(SvenTracker.label(timer), inferno));
    }

    static void draw(Entity entity, float partial, int rgb) {
        if (rgb < 0 || entity == null || !entity.isAlive() || entity.isInvisible()) return;
        var offset = entity.getPosition(partial).subtract(entity.position());
        Gizmos.cuboid(entity.getBoundingBox().move(offset), GizmoStyle.strokeAndFill(0xFF000000 | rgb, 2f, 0x55000000 | rgb));
    }
}
