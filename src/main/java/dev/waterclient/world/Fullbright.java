package dev.waterclient.world;

import dev.waterclient.config.Config;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/** A hidden, client-side night vision. A real potion effect is never touched. */
public final class Fullbright {
    public static void tick(LocalPlayer player) {
        MobEffectInstance current = player.getEffect(MobEffects.NIGHT_VISION);
        boolean ours = current != null && current.isInfiniteDuration() && !current.isVisible() && !current.showIcon();
        if (Config.on("fullbright")) {
            if (current == null) {
                player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, MobEffectInstance.INFINITE_DURATION, 0, false, false, false));
            }
        } else if (ours) {
            player.removeEffect(MobEffects.NIGHT_VISION);
        }
    }
}
