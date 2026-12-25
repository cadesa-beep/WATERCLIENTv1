package dev.waterclient.mixin;

import dev.waterclient.config.Config;
import dev.waterclient.world.Afk;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ParticleEngine.class)
public abstract class ParticleMixin {
    @Inject(method = "createParticle", at = @At("HEAD"), cancellable = true, require = 0)
    private void waterclient$fewer(CallbackInfoReturnable<Particle> cir) {
        if (Afk.active()) {
            cir.setReturnValue(null);
        } else if (Config.on("opt.particles") && ThreadLocalRandom.current().nextInt(100) >= Config.num("opt.particles.keep")) {
            cir.setReturnValue(null);
        }
    }
}
