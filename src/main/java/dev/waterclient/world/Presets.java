package dev.waterclient.world;

import dev.waterclient.config.Config;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Path;

public final class Presets {
    private static Path slot(int n) { return FabricLoader.getInstance().getConfigDir().resolve("waterclient-preset" + n + ".json"); }

    public static void save(int n) { Config.write(slot(n)); }

    /** An empty slot changes nothing. */
    public static void load(int n) {
        Config.read(slot(n));
        Config.save();
    }

    public static void maxFps() { Optimizer.maxFps(); }

    public static void showcase() {
        set(1, "wings", "halo", "aura", "orbs", "sky", "trail", "wings.glow", "halo.glow");
        set(0, "opt.particles");
        Config.option("perf.quality").value = 2;
        Config.save();
    }

    public static void defaults() {
        Config.resetAll();
        Config.save();
    }

    private static void set(float value, String... keys) {
        for (String key : keys) Config.option(key).value = value;
    }
}
