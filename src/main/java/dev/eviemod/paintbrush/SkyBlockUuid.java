package dev.eviemod.paintbrush;

import it.unimi.dsi.fastutil.objects.Reference2ObjectLinkedOpenHashMap;
import java.util.UUID;
import java.util.regex.Pattern;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

public final class SkyBlockUuid {
    private static final Pattern UUID_SHAPE = Pattern.compile("(?i)[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");
    record Identity(String id, boolean missingUuid, UUID uuid) {}
    private static final Identity ABSENT = new Identity("", true, null);
    // A render copy can share CustomData with the live stack. Component replacement changes
    // the key immediately. Bound retained metadata even across inventory and world changes.
    private static final int MAX_ENTRIES = 256;
    private static final Reference2ObjectLinkedOpenHashMap<CustomData, Identity> IDENTITIES =
        new Reference2ObjectLinkedOpenHashMap<>();

    private SkyBlockUuid() {}

    public static UUID read(ItemStack stack) {
        return identity(stack).uuid();
    }

    static Identity identity(ItemStack stack) {
        var data = stack.isEmpty() ? null : stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? ABSENT : cached(data);
    }

    private static synchronized Identity cached(CustomData data) {
        var previous = IDENTITIES.getAndMoveToFirst(data);
        if (previous != null) return previous;
        var identity = decode(data);
        IDENTITIES.putAndMoveToFirst(data, identity);
        if (IDENTITIES.size() > MAX_ENTRIES) IDENTITIES.removeLast();
        return identity;
    }

    private static Identity decode(CustomData data) {
        var tag = data.copyTag();
        String id = tag.getStringOr("id", "");
        String rawUuid = tag.getString("uuid").orElse(null);
        boolean missingUuid = rawUuid == null ? !tag.contains("uuid") : rawUuid.isEmpty();
        return new Identity(id, missingUuid, id.isBlank() ? null : parse(rawUuid));
    }

    public static UUID parse(String value) {
        // UUID.fromString alone accepts abbreviated groups, so validate the full shape.
        if (value == null || !UUID_SHAPE.matcher(value).matches()) return null;
        return UUID.fromString(value);
    }
}
