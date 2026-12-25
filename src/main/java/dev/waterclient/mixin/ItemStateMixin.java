package dev.waterclient.mixin;

import dev.waterclient.world.ScaledState;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ItemEntityRenderState.class)
public abstract class ItemStateMixin implements ScaledState {
    @Unique
    private float waterclient$size = 1f;

    @Override
    public float waterclient$scale() { return waterclient$size; }

    @Override
    public void waterclient$scale(float scale) { waterclient$size = scale; }
}
