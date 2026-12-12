package dev.eviemod.compat;

import dev.eviemod.features.slayer.SvenClient;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;

public final class SvenParticles {
    private SvenParticles() {}

    public static void observe(ClientboundLevelParticlesPacket packet) {
        if (packet.getCount() == 2 && packet.getParticle().getType() == ParticleTypes.SOUL)
            SvenClient.soulParticle(packet.getX(), packet.getY(), packet.getZ());
    }
}
