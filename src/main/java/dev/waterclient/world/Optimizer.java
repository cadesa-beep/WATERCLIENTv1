package dev.waterclient.world;

import dev.waterclient.config.Config;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.Mob;

import java.util.HashMap;
import java.util.Map;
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
        mc.options.ambientOcclusion().set(false);
        mc.options.menuBackgroundBlurriness().set(0);
        mc.options.framerateLimit().set(260);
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
        for (String key : new String[]{"opt.particles", "opt.cull", "opt.weather", "opt.xp", "opt.arrows", "opt.adaptive"}) {
            Config.option(key).value = 1;
        }
        Config.option("perf.quality").value = 0;
        Config.save();
    }

    private static int savedLimit = -1;

    /** One place decides the frame cap, so AFK and tabbed-out limits never overwrite each other's backup. */
    public static void frameCap(Minecraft mc) {
        int cap = -1;
        if (Config.on("opt.unfocused") && !mc.isWindowActive()) cap = Config.pick("opt.unfocused.fps");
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

    private static final Map<EntityType<?>, Integer> DRAWN = new HashMap<>();
    private static int items;
    private static double reach = 1;

    /** Called once per frame before the world is drawn. */
    public static void newFrame() {
        DRAWN.clear();
        items = 0;
    }

    /** Eases culling distances down while below the target and back up once above it. */
    private static void adapt(Minecraft mc) {
        if (!Config.on("opt.adaptive")) reach = 1;
        else if (mc.getFps() < Config.num("opt.adaptive.fps")) reach = Math.max(.4, reach - .01);
        else reach = Math.min(1, reach + .005);
    }

    private static boolean overCap(Entity e) {
        if (e instanceof ItemEntity) {
            int max = Config.pick("opt.maxitems");
            return max > 0 && ++items > max;
        }
        int max = Config.pick("opt.maxmobs");
        return max > 0 && e instanceof Mob && DRAWN.merge(e.getType(), 1, Integer::sum) > max;
    }

    public static boolean hide(Entity e, double camX, double camY, double camZ) {
        if (e instanceof Player) return false;
        if (e instanceof ExperienceOrb && Config.on("opt.xp")) return true;
        if (e instanceof ArmorStand && Config.on("opt.stands")) return true;
        if (Config.on("opt.arrows") && e.getType() == EntityType.ARROW && e.distanceToSqr(camX, camY, camZ) > 24 * 24) return true;
        if (!Config.on("opt.cull")) return overCap(e);
        double max = Config.num(e instanceof ItemEntity ? "opt.cull.items"
                : e instanceof ArmorStand || e instanceof ItemFrame ? "opt.cull.decor" : "opt.cull.mobs");
        max *= reach;
        return e.distanceToSqr(camX, camY, camZ) > max * max || overCap(e);
    }

    public static void tick(Minecraft mc) {
        adapt(mc);
        if (mc.level != null && Config.on("opt.weather")) {
            mc.level.setRainLevel(0);
            mc.level.setThunderLevel(0);
        }
    }

    public static boolean cosmeticsPaused(Minecraft mc) {
        return Config.on("opt.auto") && mc.getFps() < Config.num("opt.auto.fps");
    }
}
