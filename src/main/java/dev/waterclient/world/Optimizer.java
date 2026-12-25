package dev.waterclient.world;

import dev.waterclient.config.Config;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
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
        mc.options.save();
    }

    public static boolean hide(Entity e, double camX, double camY, double camZ) {
        if (e instanceof ItemEntity item && Config.on("items") && ItemRules.of(item.getItem()).hide()) return true;
        if (!Config.on("opt.cull") || e instanceof Player) return false;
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
