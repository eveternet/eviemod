package dev.eviemod.features.skyblock.mixin;

import dev.eviemod.features.slayer.SvenClient;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderer.class)
abstract class EntityRendererMixin {
    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void eviemod$outlineSvenTarget(Entity entity, EntityRenderState state, float partialTick, CallbackInfo ci) {
        int color = SvenClient.outline(entity);
        if (color != 0) state.outlineColor = color;
    }
}
