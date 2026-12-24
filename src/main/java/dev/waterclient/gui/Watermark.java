package dev.waterclient.gui;

import dev.waterclient.config.Config;
import dev.waterclient.render.Painter;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/** Bottom-left badge. Hidden while any screen is open so it never covers the chat box. */
public final class Watermark {
    public static void draw(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (!Config.on("watermark") || mc.options.hideGui || mc.screen != null) return;
        String name = "WaterClient";
        String info = Config.on("watermark.fps") ? mc.getFps() + " fps" : "";
        int accent = Config.color("ui.accent") | 0xFF000000;
        int width = 24 + mc.font.width(name) + (info.isEmpty() ? 0 : mc.font.width(info) + 8);
        int x = 4, y = g.guiHeight() - 26;
        float time = (System.currentTimeMillis() % 3_600_000L) / 1000f;
        g.fill(x - 1, y - 1, x + width + 1, y + 21, Painter.alpha(accent, .5f));
        g.fillGradient(x, y, x + width, y + 20, 0xE00A2A42, 0xE0041220);
        Water.waves(g, x, y + 20, width, 8, time * 1.5f, accent);
        Water.drop(g, x + 5, y + 5, accent);
        int tx = x + 17;
        for (int i = 0; i < name.length(); i++) {
            String letter = name.substring(i, i + 1);
            float t = .5f + .5f * (float) Math.sin(time * 3 - i * .5f);
            g.drawString(mc.font, letter, tx, y + 6, Painter.mix(accent, 0xFFFFFFFF, t), true);
            tx += mc.font.width(letter);
        }
        if (!info.isEmpty()) g.drawString(mc.font, info, tx + 8, y + 6, 0xFF8FC8DD, false);
    }
}
