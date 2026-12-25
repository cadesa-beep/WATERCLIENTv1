package dev.waterclient.render;

import dev.waterclient.config.Config;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.util.Util;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/** Your own pictures as capes. The image is reduced to a small colour grid, loaded once. */
public final class Capes {
    private static String loaded = null;
    private static int[][] pixels;

    public static Path folder() {
        Path dir = FabricLoader.getInstance().getConfigDir().resolve("waterclient-capes");
        try {
            Files.createDirectories(dir);
        } catch (IOException e) {
            System.err.println("[WaterClient] cannot create cape folder: " + e);
        }
        return dir;
    }

    public static void openFolder() { Util.getPlatform().openPath(folder()); }

    private static boolean picture(Path p) {
        String n = p.getFileName().toString().toLowerCase(Locale.ROOT);
        return n.endsWith(".png") || n.endsWith(".jpg") || n.endsWith(".jpeg");
    }

    public static void next() {
        try (Stream<Path> files = Files.list(folder())) {
            List<String> names = files.filter(Capes::picture).map(p -> p.getFileName().toString()).sorted().toList();
            if (names.isEmpty()) return;
            Config.option("cape.file").text = names.get((names.indexOf(Config.text("cape.file")) + 1) % names.size());
            loaded = null;
        } catch (IOException e) {
            System.err.println("[WaterClient] cannot list capes: " + e);
        }
    }

    /** Called when a picture is dragged onto the menu. */
    public static void upload(Path source) {
        if (!picture(source)) return;
        try {
            String name = source.getFileName().toString();
            Files.copy(source, folder().resolve(name), StandardCopyOption.REPLACE_EXISTING);
            Config.option("cape.file").text = name;
            Config.option("cape").value = 1;
            loaded = null;
        } catch (IOException e) {
            System.err.println("[WaterClient] could not add cape: " + e);
        }
    }

    /** Rows of ARGB colours, or null when there is no readable picture. */
    static int[][] grid() {
        int res = Config.pick("cape.res");
        String key = Config.text("cape.file") + "|" + res;
        if (key.equals(loaded)) return pixels;
        loaded = key;
        pixels = null;
        if (Config.text("cape.file").isBlank()) return null;
        try {
            BufferedImage image = ImageIO.read(folder().resolve(Config.text("cape.file")).toFile());
            if (image == null) return null;
            int w = 10 * (res + 1), h = 16 * (res + 1);
            int[][] out = new int[h][w];
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    // average a few samples per cell so detail does not turn into noise
                    int a = 0, r = 0, g = 0, b = 0;
                    for (int s = 0; s < 4; s++) {
                        int px = (int) ((x + .25f + .5f * (s % 2)) * image.getWidth() / w);
                        int py = (int) ((y + .25f + .5f * (s / 2)) * image.getHeight() / h);
                        int c = image.getRGB(Math.min(px, image.getWidth() - 1), Math.min(py, image.getHeight() - 1));
                        a += c >>> 24;
                        r += (c >> 16) & 255;
                        g += (c >> 8) & 255;
                        b += c & 255;
                    }
                    out[y][x] = (a / 4) << 24 | (r / 4) << 16 | (g / 4) << 8 | b / 4;
                }
            }
            pixels = out;
        } catch (Exception e) {
            System.err.println("[WaterClient] could not read cape: " + e);
        }
        return pixels;
    }
}
