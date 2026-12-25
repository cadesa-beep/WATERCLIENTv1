package dev.waterclient.world;

import dev.waterclient.config.Config;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;

/** Cuts work the game would otherwise do. */
public final class Optimizer {
    /** One-off change to the normal video settings; they can be changed back there. */
    public static void fastVideo() {
        Minecraft mc = Minecraft.getInstance();
        mc.options.cloudStatus().set(CloudStatus.OFF);
        mc.options.entityShadows().set(false);
        mc.options.biomeBlendRadius().set(0);
        mc.options.enableVsync().set(false);
        mc.options.particles().set(ParticleStatus.MINIMAL);
        mc.options.entityDistanceScaling().set(0.75);
        mc.options.save();
    }

    /** Video settings plus switching off everything decorative. */
    public static void maxFps() {
        Minecraft mc = Minecraft.getInstance();
        mc.options.renderDistance().set(8);
        mc.options.simulationDistance().set(5);
        fastVideo();
        for (String key : new String[]{"cape", "wings", "halo", "hat", "aura", "orbs", "sky", "trail", "steps", "ambient",
                "burst", "shockwave", "ui.preview", "outline.pulse", "outline.rainbow"}) {
            Config.option(key).value = 0;
        }
        for (String key : new String[]{"opt.particles", "opt.cull", "opt.weather", "opt.xp", "opt.arrows"}) {
            Config.option(key).value = 1;
        }
        Config.option("perf.quality").value = 0;
        Config.save();
    }

    /** Stops the camera tilting and the view stretching in fights. */
    public static void pvpVideo() {
        Minecraft mc = Minecraft.getInstance();
        mc.options.damageTiltStrength().set(0.0);
        mc.options.fovEffectScale().set(0.0);
        mc.options.screenEffectScale().set(0.0);
        mc.options.bobView().set(false);
        mc.options.enableVsync().set(false);
        mc.options.save();
    }

    private static int savedLimit = -1;

    /** One place decides the frame cap, so AFK and tabbed-out limits never overwrite each other's backup. */
    public static void frameCap(Minecraft mc) {
        int cap = -1;
        if (Afk.active()) cap = Config.pick("afk.fps");
        else if (Config.on("opt.unfocused") && !mc.isWindowActive()) cap = Config.pick("opt.unfocused.fps");
        if (cap >= 0) {
            cap = Math.round(cap / 10f) * 10;
            if (savedLimit < 0) savedLimit = mc.options.framerateLimit().get();
            if (mc.options.framerateLimit().get() != cap) mc.options.framerateLimit().set(cap);
        } else restoreCap(mc);
    }

    public static void restoreCap(Minecraft mc) {
        if (savedLimit < 0) return;
        mc.options.framerateLimit().set(savedLimit);
        savedLimit = -1;
    }

    public static boolean hide(Entity e, double camX, double camY, double camZ) {
        if (e instanceof ItemEntity item && Config.on("items") && ItemRules.of(item.getItem()).hide()) return true;
        if (e instanceof Player) return false;
        if (e instanceof ExperienceOrb && Config.on("opt.xp")) return true;
        if (e instanceof ArmorStand && Config.on("opt.stands")) return true;
        if (Config.on("opt.arrows") && e.getType() == EntityType.ARROW && e.distanceToSqr(camX, camY, camZ) > 24 * 24) return true;
        if (!Config.on("opt.cull")) return false;
        double max = Config.num(e instanceof ItemEntity ? "opt.cull.items"
                : e instanceof ArmorStand || e instanceof ItemFrame ? "opt.cull.decor" : "opt.cull.mobs");
        return e.distanceToSqr(camX, camY, camZ) > max * max;
    }

    public static void tick(Minecraft mc) {
        if (mc.level != null && Config.on("opt.weather")) {
            mc.level.setRainLevel(0);
            mc.level.setThunderLevel(0);
        }
    }

    public static boolean cosmeticsPaused(Minecraft mc) {
        return Config.on("opt.auto") && mc.getFps() < Config.num("opt.auto.fps");
    }
}
