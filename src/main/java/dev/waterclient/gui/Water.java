package dev.waterclient.gui;

import dev.waterclient.render.Painter;

import net.minecraft.client.gui.GuiGraphics;

/** Shared water-themed 2D drawing. */
public final class Water {
    public static void waves(GuiGraphics g, int x, int bottom, int width, int height, float time, int color) {
        for (int layer = 0; layer < 2; layer++) {
            int c = Painter.alpha(color, layer == 0 ? .18f : .3f);
            for (int i = 0; i < width; i += 2) {
                double wave = Math.sin(i * .045 + time * (layer == 0 ? 1.3 : -1.9) + layer * 2);
                int top = bottom - (int) Math.max(1, height * (.6 + .35 * wave - layer * .2));
                g.fill(x + i, top, x + Math.min(width, i + 2), bottom, c);
            }
        }
    }

    public static void bubbles(GuiGraphics g, int x, int y, int w, int h, float time) {
        for (int i = 0; i < 22; i++) {
            float k = (time * (.04f + (i % 5) * .012f) + i * .137f) % 1f;
            int bx = x + 6 + (i * 97) % Math.max(1, w - 14) + (int) (Math.sin(time * 2 + i) * 3);
            int by = y + h - 8 - (int) (k * (h - 14));
            ripple(g, bx, by, 1 + i % 3, Painter.alpha(0xFF9FEAFF, .4f * (1 - k)));
        }
    }

    public static void ripple(GuiGraphics g, int cx, int cy, float radius, int color) {
        int steps = Math.max(8, (int) (radius * 5));
        for (int i = 0; i < steps; i++) {
            double a = i * Math.PI * 2 / steps;
            int px = cx + (int) Math.round(Math.cos(a) * radius), py = cy + (int) Math.round(Math.sin(a) * radius);
            g.fill(px, py, px + 1, py + 1, color);
        }
    }

    public static void drop(GuiGraphics g, int x, int y, int color) {
        int[] half = {0, 0, 1, 1, 2, 3, 3, 3, 2};
        for (int row = 0; row < half.length; row++) g.fill(x + 3 - half[row], y + row, x + 4 + half[row], y + row + 1, color);
        g.fill(x + 1, y + 5, x + 2, y + 7, 0xFFFFFFFF);
    }
}
