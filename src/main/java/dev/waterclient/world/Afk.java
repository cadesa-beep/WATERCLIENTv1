package dev.waterclient.world;

import dev.waterclient.config.Config;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/** Stops drawing the world and caps the frame rate until you come back. */
public final class Afk {
    private static boolean active;
    private static int idle, grace;
    private static float lastYaw, lastPitch, lastHealth;

    public static boolean active() { return active; }

    public static void start(Minecraft mc) {
        if (mc.level == null || mc.player == null) return;
        Config.save();
        mc.setScreen(null);
        active = true;
        grace = 30;
        remember(mc);
    }

    public static void stop() {
        active = false;
        idle = 0;
    }

    private static void remember(Minecraft mc) {
        lastYaw = mc.player.getYRot();
        lastPitch = mc.player.getXRot();
        lastHealth = mc.player.getHealth();
    }

    private static boolean input(Minecraft mc) {
        for (KeyMapping key : new KeyMapping[]{mc.options.keyUp, mc.options.keyDown, mc.options.keyLeft, mc.options.keyRight,
                mc.options.keyJump, mc.options.keyShift, mc.options.keyAttack, mc.options.keyUse}) {
            if (key.isDown()) return true;
        }
        return mc.player.getYRot() != lastYaw || mc.player.getXRot() != lastPitch;
    }

    public static void tick(Minecraft mc) {
        if (mc.level == null || mc.player == null) {
            stop();
        } else if (active) {
            boolean hurt = Config.on("afk.damage") && mc.player.getHealth() < lastHealth;
            // the grace period stops the click that started AFK from ending it
            if (grace > 0) {
                grace--;
                remember(mc);
            } else if (hurt || input(mc) || (mc.screen != null && mc.isWindowActive())) {
                stop();
                remember(mc);
            }
        } else {
            boolean moved = input(mc) || (mc.screen != null && mc.isWindowActive());
            idle = moved ? 0 : idle + 1;
            remember(mc);
            int minutes = Config.pick("afk.auto");
            if (minutes > 0 && idle >= minutes * 1200) start(mc);
        }
        Optimizer.frameCap(mc);
    }
}
