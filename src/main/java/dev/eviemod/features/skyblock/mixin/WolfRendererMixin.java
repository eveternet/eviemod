package dev.eviemod.features.skyblock.mixin;

import dev.eviemod.features.slayer.SvenClient;
import net.minecraft.client.renderer.entity.WolfRenderer;
import net.minecraft.client.renderer.entity.state.WolfRenderState;
import net.minecraft.world.entity.animal.wolf.Wolf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WolfRenderer.class)
abstract class WolfRendererMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/animal/wolf/Wolf;Lnet/minecraft/client/renderer/entity/state/WolfRenderState;F)V", at = @At("TAIL"))
    private void eviemod$outlineSvenTarget(Wolf wolf, WolfRenderState state, float partialTick, CallbackInfo ci) {
        int color = SvenClient.outline(wolf);
        if (color != 0) state.outlineColor = color;
    }
}
