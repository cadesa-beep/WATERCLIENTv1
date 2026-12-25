package dev.waterclient.gui;

import dev.waterclient.config.Config;
import dev.waterclient.render.Painter;
import dev.waterclient.world.Afk;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.world.item.ItemStack;

import java.util.concurrent.ThreadLocalRandom;

/** All 2D overlay elements. Positions are percentages of the free screen space. */
public final class Hud {
    private static long nextFake;
    private static int fakeFps;

    public static void draw(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (Afk.active()) {
            g.fill(0, 0, g.guiWidth(), g.guiHeight(), 0xFF000000);
            String text = "AFK mode. Move or look around to return.";
            g.drawString(mc.font, text, (g.guiWidth() - mc.font.width(text)) / 2, g.guiHeight() / 2, 0xFF5E7C90, false);
            return;
        }
        if (mc.options.hideGui || mc.player == null) return;
        if (Config.on("watermark") && !(mc.screen instanceof ChatScreen)) watermark(g, mc);
        if (Config.on("fps")) fps(g, mc);
        if (Config.on("name")) name(g, mc);
        if (Config.on("inv")) inventory(g, mc);
        StatusHud.draw(g, mc);
        if (Config.on("crosshair") && mc.options.getCameraType().isFirstPerson()) crosshair(g);
    }

    /** Moves and scales the pose so the element can be drawn from 0,0. */
    static void begin(GuiGraphics g, String key, int width, int height) {
        float scale = Config.num(key + ".scale");
        float x = 4 + Math.max(0, g.guiWidth() - 8 - width * scale) * Config.num(key + ".x") / 100f;
        float y = 4 + Math.max(0, g.guiHeight() - 8 - height * scale) * Config.num(key + ".y") / 100f;
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
    }

    private static void watermark(GuiGraphics g, Minecraft mc) {
        String text = Config.text("watermark.text");
        int width = mc.font.width(text);
        begin(g, "watermark", width, 9);
        int tx = 0;
        for (int i = 0; i < text.length(); i++) {
            String letter = text.substring(i, i + 1);
            int colour = Painter.mix(Config.color("watermark.c1"), Config.color("watermark.c2"), i / (float) Math.max(1, text.length() - 1));
            g.drawString(mc.font, letter, tx, 0, colour, true);
            tx += mc.font.width(letter);
        }
        g.pose().popMatrix();
    }

    private static void fps(GuiGraphics g, Minecraft mc) {
        int value = mc.getFps();
        if (Config.on("fps.fake")) {
            long now = System.currentTimeMillis();
            if (now >= nextFake) {
                int jitter = Config.pick("fps.jitter");
                fakeFps = Math.max(1, Config.pick("fps.value") + ThreadLocalRandom.current().nextInt(-jitter, jitter + 1));
                nextFake = now + 500;
            }
            value = fakeFps;
        }
        String text = value + " " + Config.text("fps.label");
        int width = mc.font.width(text) + 6;
        begin(g, "fps", width, 13);
        if (Config.on("fps.bg")) g.fill(0, 0, width, 13, 0x90041826);
        g.drawString(mc.font, text, 3, 3, Config.color("fps.color"), true);
        g.pose().popMatrix();
    }

    private static void name(GuiGraphics g, Minecraft mc) {
        String text = Config.on("name.spoof") ? Config.text("name.text") : mc.getUser().getName();
        int width = mc.font.width(text) + 6;
        begin(g, "name", width, 13);
        g.drawString(mc.font, text, 3, 3, Config.color("name.color"), true);
        g.pose().popMatrix();
    }

    private static void inventory(GuiGraphics g, Minecraft mc) {
        int width = 9 * 18 + 6, height = 3 * 18 + 6;
        begin(g, "inv", width, height);
        g.fill(-1, -1, width + 1, height + 1, Config.color("inv.border"));
        g.fill(0, 0, width, height, Config.color("inv.bg"));
        for (int i = 0; i < 27; i++) {
            int x = 4 + (i % 9) * 18, y = 4 + (i / 9) * 18;
            if (Config.on("inv.slots")) g.fill(x - 1, y - 1, x + 16, y + 16, 0x30FFFFFF);
            ItemStack stack = mc.player.getInventory().getItem(i + 9);
            if (stack.isEmpty()) continue;
            g.renderItem(stack, x, y);
            g.renderItemDecorations(mc.font, stack, x, y);
        }
        g.pose().popMatrix();
    }

    private static void crosshair(GuiGraphics g) {
        int cx = g.guiWidth() / 2, cy = g.guiHeight() / 2, c = Config.color("crosshair.color");
        for (int i = 0; i < 24; i++) {
            int x = cx + (int) Math.round(Math.cos(i * Math.PI / 12) * 7);
            int y = cy + (int) Math.round(Math.sin(i * Math.PI / 12) * 7);
            g.fill(x, y, x + 1, y + 1, c);
        }
    }
}
