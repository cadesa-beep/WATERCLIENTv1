package dev.waterclient.mixin;

import dev.waterclient.world.Optimizer;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class FrameMixin {
    @Inject(method = "renderLevel", at = @At("HEAD"), require = 0)
    private void waterclient$newFrame(CallbackInfo ci) {
        Optimizer.newFrame();
    }
}
