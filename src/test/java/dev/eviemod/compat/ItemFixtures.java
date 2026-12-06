package dev.eviemod.compat;

import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponentInitializers;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;

/** Each target runs in its own test JVM and uses one set of vanilla item defaults. */
public final class ItemFixtures {
    private static boolean ready;

    private ItemFixtures() {}

    public static synchronized void bootstrap() {
        if (ready) return;
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(VersionFixtures.registries())
            .forEach(DataComponentInitializers.PendingComponents::apply);
        ready = true;
    }
}
