package dev.waterclient.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.waterclient.config.Config;
import dev.waterclient.world.ItemRules;
import dev.waterclient.world.ScaledState;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ItemEntityRenderer.class)
public abstract class ItemRendererMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/item/ItemEntity;Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;F)V",
            at = @At("TAIL"), require = 0)
    private void waterclient$read(ItemEntity entity, ItemEntityRenderState state, float partialTick, CallbackInfo ci) {
        ((ScaledState) state).waterclient$scale(Config.on("items") ? ItemRules.of(entity.getItem()).scale() : 1f);
    }

    @Inject(method = "submit(Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V",
            at = @At("HEAD"), require = 0)
    private void waterclient$grow(ItemEntityRenderState state, PoseStack pose, SubmitNodeCollector collector,
                                  CameraRenderState camera, CallbackInfo ci) {
        float scale = ((ScaledState) state).waterclient$scale();
        pose.pushPose();
        pose.scale(scale, scale, scale);
    }

    @Inject(method = "submit(Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V",
            at = @At("RETURN"), require = 0)
    private void waterclient$restore(ItemEntityRenderState state, PoseStack pose, SubmitNodeCollector collector,
                                     CameraRenderState camera, CallbackInfo ci) {
        pose.popPose();
    }
}
