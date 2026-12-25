
package dev.waterclient.gui;

import net.minecraft.client.gui.GuiGraphics;

public final class Water {

    public static void drop(GuiGraphics g, int x, int y, int color) {
        int[] half = {0, 0, 1, 1, 2, 3, 3, 3, 2};

        for (int row = 0; row < half.length; row++) {
            g.fill(
                x + 3 - half[row],
                y + row,
                x + 4 + half[row],
                y + row + 1,
                color
            );
        }

        g.fill(x + 1, y + 5, x + 2, y + 7, 0xFFFFFFFF);
    }

    public static void waves(
            GuiGraphics g,
            int x,
            int y,
            int width,
            int height,
            float time,
            int accent
    ) {
        for (int i = 0; i < 3; i++) {
            int waveY = y + i * 2;

            for (int px = 0; px < width; px++) {
                double offset = Math.sin(
                    (px * 0.12) + time + i * 1.2
                );

                int py = waveY + (int) (offset * 1.5);

                if (py >= y && py < y + height) {
                    g.fill(
                        x + px,
                        py,
                        x + px + 1,
                        py + 1,
                        accent
                    );
                }
            }
        }
    }
}
