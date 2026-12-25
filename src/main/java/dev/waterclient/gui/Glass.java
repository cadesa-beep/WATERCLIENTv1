package dev.waterclient.gui;

import net.minecraft.client.gui.GuiGraphics;

/** Liquid-glass look made from a few flat fills: no blur and no shaders, so it costs almost nothing. */
public final class Glass {
    public static void round(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(x + 3, y, x + w - 3, y + 1, color);
        g.fill(x + 1, y + 1, x + w - 1, y + 3, color);
        g.fill(x, y + 3, x + w, y + h - 3, color);
        g.fill(x + 1, y + h - 3, x + w - 1, y + h - 1, color);
        g.fill(x + 3, y + h - 1, x + w - 3, y + h, color);
    }

    /** Tinted body, a soft sheen on the upper half and bright top and bottom rims. */
    public static void panel(GuiGraphics g, int x, int y, int w, int h, int tint) {
        round(g, x, y, w, h, tint);
        g.fillGradient(x + 1, y + 2, x + w - 1, y + Math.max(3, h / 2), 0x22FFFFFF, 0x04FFFFFF);
        g.fill(x + 3, y, x + w - 3, y + 1, 0x70FFFFFF);
        g.fill(x + 3, y + h - 1, x + w - 3, y + h, 0x28FFFFFF);
    }
}
