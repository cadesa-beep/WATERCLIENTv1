package dev.waterclient.gui;

import dev.waterclient.config.Config;
import dev.waterclient.mixin.TabAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class BetterTab {
    public static void draw(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !mc.options.keyPlayerList.isDown()) return;
        List<PlayerInfo> players = new ArrayList<>(mc.player.connection.getListedOnlinePlayers());
        players.sort(Comparator.comparing((PlayerInfo p) -> p.getProfile().name(), String.CASE_INSENSITIVE_ORDER));
        float scale = Config.num("tab.scale");
        int screenW = (int) (g.guiWidth() / scale), screenH = (int) (g.guiHeight() / scale);
        int rows = Math.max(1, Math.min(Config.pick("tab.rows"), Math.max(1, (screenH - 70) / 11)));
        boolean heads = Config.on("tab.heads");

        int colW = 70;
        for (PlayerInfo p : players) colW = Math.max(colW, mc.font.width(name(p)) + (heads ? 11 : 0) + 38);
        int cols = Math.max(1, Math.min((players.size() + rows - 1) / rows, Math.max(1, (screenW - 16) / colW)));
        int shown = Math.min(players.size(), rows * cols);
        int usedRows = Math.min(rows, shown);

        TabAccessor tab = (TabAccessor) mc.gui.getTabList();
        List<FormattedCharSequence> top = lines(mc, Config.on("tab.header") ? tab.waterclient$header() : null, screenW - 20);
        List<FormattedCharSequence> bottom = lines(mc, Config.on("tab.header") ? tab.waterclient$footer() : null, screenW - 20);
        String count = players.size() + " online" + (shown < players.size() ? " (" + shown + " shown)" : "");

        int width = Math.max(cols * colW, mc.font.width(count));
        for (FormattedCharSequence line : top) width = Math.max(width, mc.font.width(line));
        for (FormattedCharSequence line : bottom) width = Math.max(width, mc.font.width(line));
        width += 8;
        int height = 18 + usedRows * 11 + (top.size() + bottom.size()) * 10;
        int left = (screenW - width) / 2, y = 8;

        g.pose().pushMatrix();
        g.pose().scale(scale, scale);
        g.fill(left, y, left + width, y + height, Config.color("tab.bg"));
        g.fill(left, y, left + width, y + 1, Config.color("ui.accent"));
        y += 4;
        for (FormattedCharSequence line : top) {
            g.drawString(mc.font, line, (screenW - mc.font.width(line)) / 2, y, 0xFFFFFFFF, true);
            y += 10;
        }
        g.drawString(mc.font, count, (screenW - mc.font.width(count)) / 2, y, Config.color("ui.accent") | 0xFF000000, false);
        y += 12;
        for (int i = 0; i < shown; i++) {
            PlayerInfo p = players.get(i);
            int x = left + 4 + (i / rows) * colW, ry = y + (i % rows) * 11;
            g.fill(x, ry, x + colW - 2, ry + 10, 0x18FFFFFF);
            int tx = x + 2;
            if (heads) {
                PlayerFaceRenderer.draw(g, p.getSkin(), tx, ry + 1, 8);
                tx += 11;
            }
            boolean self = p.getProfile().id().equals(mc.player.getUUID());
            g.drawString(mc.font, name(p), tx, ry + 1, Config.color(self ? "tab.self" : "tab.name"), false);
            int ms = p.getLatency();
            int colour = ms < 100 ? 0xFF55FF7A : ms < 200 ? 0xFFFFE055 : 0xFFFF5555;
            if (Config.on("tab.ping")) {
                String s = ms + "ms";
                g.drawString(mc.font, s, x + colW - 4 - mc.font.width(s), ry + 1, colour, false);
            } else {
                g.fill(x + colW - 7, ry + 3, x + colW - 4, ry + 7, colour);
            }
        }
        y += usedRows * 11 + 2;
        for (FormattedCharSequence line : bottom) {
            g.drawString(mc.font, line, (screenW - mc.font.width(line)) / 2, y, 0xFFFFFFFF, true);
            y += 10;
        }
        g.pose().popMatrix();
    }

    private static Component name(PlayerInfo p) {
        Component shown = p.getTabListDisplayName();
        return shown != null ? shown : Component.literal(p.getProfile().name());
    }

    private static List<FormattedCharSequence> lines(Minecraft mc, Component text, int width) {
        return text == null ? List.of() : mc.font.split(text, width);
    }
}
