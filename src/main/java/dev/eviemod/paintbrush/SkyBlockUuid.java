package dev.eviemod.paintbrush;

import com.google.common.collect.MapMaker;
import java.util.UUID;
import java.util.concurrent.ConcurrentMap;
import net.minecraft.world.item.component.CustomData;
import java.util.regex.Pattern;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;

public final class SkyBlockUuid {
    private static final Pattern UUID_SHAPE = Pattern.compile("(?i)[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");
    record Identity(String id, boolean missingUuid, UUID uuid) {}
    private static final Identity ABSENT = new Identity("", true, null);
    // Weak keys compare by reference. Copies sharing an immutable CustomData component share
    // the parse, and component replacement takes effect immediately. Values never retain keys.
    private static final ConcurrentMap<CustomData, Identity> IDENTITIES = new MapMaker().weakKeys().makeMap();

    private SkyBlockUuid() {}

    public static UUID read(ItemStack stack) {
        return identity(stack).uuid();
    }

    static Identity identity(ItemStack stack) {
        var data = stack.isEmpty() ? null : stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? ABSENT : IDENTITIES.computeIfAbsent(data, SkyBlockUuid::decode);
    }

    private static Identity decode(CustomData data) {
        var tag = data.copyTag();
        String id = tag.getStringOr("id", "");
        String rawUuid = tag.getStringOr("uuid", "");
        boolean missingUuid = !tag.contains("uuid") || tag.getString("uuid").filter(String::isEmpty).isPresent();
        return new Identity(id, missingUuid, id.isBlank() ? null : parse(rawUuid));
    }

    public static UUID parse(String value) {
        // UUID.fromString alone accepts abbreviated groups, so validate the full shape.
        if (value == null || !UUID_SHAPE.matcher(value).matches()) return null;
        return UUID.fromString(value);
    }
}
