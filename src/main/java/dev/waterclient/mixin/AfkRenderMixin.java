package dev.waterclient.mixin;

import dev.waterclient.world.Afk;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Skips drawing the 3D world while AFK, which is where most of the power goes. */
@Mixin(GameRenderer.class)
public abstract class AfkRenderMixin {
    @Inject(method = "renderLevel", at = @At("HEAD"), cancellable = true, require = 0)
    private void waterclient$skipWorld(CallbackInfo ci) {
        if (Afk.active()) ci.cancel();
    }
}
