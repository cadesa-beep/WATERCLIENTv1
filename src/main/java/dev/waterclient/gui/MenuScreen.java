package dev.waterclient.gui;

import dev.waterclient.WaterClient;
import dev.waterclient.config.Config;
import dev.waterclient.render.Capes;
import dev.waterclient.render.Cosmetics;
import dev.waterclient.render.Painter;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static dev.waterclient.render.Painter.alpha;
import static dev.waterclient.render.Painter.mix;
import static dev.waterclient.render.Painter.v;

/** Flat, low-cost menu: groups across the top, sections down the side. */
public final class MenuScreen extends Screen {
    private static final int BG = 0xB80C1822, BAR = 0xE6162634, ROWBG = 0x26BFE4FF, HOVER = 0x45CFEBFF,
            OFF = 0x50FFFFFF, TEXT = 0xFFE8F1F7, MUTED = 0xFF7D93A5;
    private static final int TOP = 26, SIDE = 78, ROW = 22;
    private static int group, section;

    private float scroll, yaw = 2.6f;
    private Config.Option picking, sliding, typing;
    private int pickDrag; // 1 = square, 2 = hue, 3 = alpha
    private final float[] hsv = new float[3];
    private boolean rotating;
    private int x, y, w, h, previewW;
    private final List<Face> faces = new ArrayList<>();
    private long previewAt;

    public MenuScreen() { super(Component.literal("WaterClient")); }

    @Override
    protected void init() {
        w = Math.min(width - 12, 420);
        h = Math.min(height - 12, 250);
        x = (width - w) / 2;
        y = (height - h) / 2;
        layout();
    }

    private void layout() {
        previewW = group == 0 && section < 4 && Config.on("ui.preview") && w >= 360 ? 110 : 0;
        previewAt = 0;
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    public void onFilesDrop(List<Path> files) {
        files.forEach(Capes::upload);
        previewAt = 0;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        g.fill(0, 0, width, height, alpha(0xFF000000, Config.num("ui.dim")));
    }

    @Override
    public void onClose() {
        Config.save();
        super.onClose();
    }

    private String sectionName() { return Config.SECTIONS[group][section]; }
    private List<Config.Option> options() { return Config.in(sectionName()); }
    private int tabX(int i) { return x + 84 + i * ((w - 90) / Config.GROUPS.length); }
    private int tabW() { return (w - 90) / Config.GROUPS.length - 2; }
    private int rowX() { return x + SIDE + 6; }
    private int rowW() { return w - SIDE - previewW - 12; }
    private int rowY(int i) { return y + TOP + 4 + i * ROW - (int) scroll; }
    private int track() { return Math.min(70, rowW() / 4); }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        int accent = Config.color("ui.accent") | 0xFF000000;
        Glass.panel(g, x, y, w, h, BG);
        Glass.panel(g, x + 3, y + 3, w - 6, TOP - 5, 0x22FFFFFF);
        Glass.panel(g, x + 3, y + TOP, SIDE - 1, h - TOP - 3, 0x18FFFFFF);
        g.drawString(font, "WaterClient", x + 8, y + 9, accent, false);
        for (int i = 0; i < Config.GROUPS.length; i++) {
            String name = Config.GROUPS[i];
            boolean on = i == group || inside(mx, my, tabX(i), y, tabW(), TOP);
            g.drawString(font, name, tabX(i) + (tabW() - font.width(name)) / 2, y + 9, on ? TEXT : MUTED, false);
            if (i == group) Glass.round(g, tabX(i) + 6, y + TOP - 6, tabW() - 12, 6, accent);
        }
        for (int i = 0; i < Config.SECTIONS[group].length; i++) {
            int sy = y + TOP + 4 + i * 20;
            if (i == section) Glass.panel(g, x + 5, sy, SIDE - 5, 18, alpha(accent, .3f));
            g.drawString(font, Config.SECTIONS[group][i], x + 10, sy + 5, i == section ? TEXT : MUTED, false);
        }
        g.drawString(font, "Reset", x + 10, y + h - 14, inside(mx, my, x + 4, y + h - 18, SIDE - 4, 16) ? TEXT : MUTED, false);

        List<Config.Option> list = options();
        g.enableScissor(rowX(), y + TOP + 1, rowX() + rowW(), y + h - 4);
        for (int i = 0; i < list.size(); i++) {
            if (rowY(i) + ROW < y + TOP || rowY(i) > y + h) continue;
            row(g, list.get(i), rowY(i), mx, my, accent);
        }
        g.disableScissor();

        if (previewW > 0) preview(g);
        if (picking != null) picker(g);
    }

    private void row(GuiGraphics g, Config.Option o, int ry, int mx, int my, int accent) {
        int rx = rowX(), rw = rowW(), right = rx + rw - 6;
        Glass.round(g, rx, ry, rw, ROW - 2, inside(mx, my, rx, ry, rw, ROW - 2) ? HOVER : ROWBG);
        g.fill(rx + 3, ry, rx + rw - 3, ry + 1, 0x30FFFFFF);
        int labelRoom = rw - 14;
        switch (o.type) {
            case TOGGLE -> {
                boolean on = o.value > .5f;
                Glass.round(g, right - 20, ry + 5, 20, 10, on ? accent : OFF);
                Glass.round(g, on ? right - 10 : right - 18, ry + 6, 8, 8, TEXT);
                labelRoom -= 24;
            }
            case SLIDER -> {
                int len = track(), sx = right - len;
                int fill = Math.round((o.value - o.min) / (o.max - o.min) * len);
                g.fill(sx, ry + 9, sx + len, ry + 11, OFF);
                g.fill(sx, ry + 9, sx + fill, ry + 11, accent);
                g.fill(sx + fill - 2, ry + 6, sx + fill + 2, ry + 14, TEXT);
                String s = o.whole() ? String.valueOf(Math.round(o.value)) : String.format("%.2f", o.value);
                g.drawString(font, s, sx - 6 - font.width(s), ry + 6, MUTED, false);
                labelRoom -= len + 40;
            }
            case CHOICE -> {
                String s = "< " + o.choices[Math.round(o.value)] + " >";
                g.drawString(font, s, right - font.width(s), ry + 6, accent, false);
                labelRoom -= font.width(s) + 8;
            }
            case ACTION -> {
                g.fill(right - 30, ry + 4, right, ry + 16, alpha(accent, .35f));
                g.drawString(font, "Run", right - 24, ry + 6, TEXT, false);
                labelRoom -= 38;
            }
            case COLOR -> {
                g.fill(right - 21, ry + 4, right + 1, ry + 16, MUTED);
                g.fill(right - 20, ry + 5, right, ry + 15, o.color | 0xFF000000);
                labelRoom -= 28;
            }
            case TEXT -> {
                String s = o.text + (typing == o ? "_" : "");
                s = font.plainSubstrByWidth(s, rw / 2);
                g.drawString(font, s, right - font.width(s), ry + 6, typing == o ? accent : MUTED, false);
                labelRoom -= rw / 2 + 8;
            }
        }
        g.drawString(font, font.plainSubstrByWidth(o.label, Math.max(20, labelRoom)), rx + 6, ry + 6, TEXT, false);
    }

    // ---------------- optional preview, rebuilt 20 times a second ----------------

    private record Face(float[] xs, float[] ys, float depth, int color) {}

    private void preview(GuiGraphics g) {
        int px = x + w - previewW, py = y + TOP + 4, pw = previewW - 6, ph = h - TOP - 8;
        g.fill(px, py, px + pw, py + ph, ROWBG);
        long now = System.currentTimeMillis();
        if (now - previewAt >= 50) {
            previewAt = now;
            if (!rotating) yaw += .025f;
            faces.clear();
            float scale = Math.min(pw / 3f, ph / 3.6f);
            float cx = px + pw / 2f, base = py + ph - scale * .5f;
            Painter p = (a, b, c, d, color, glow) -> {
                float[] xs = new float[4], ys = new float[4];
                float depth = 0;
                Vector3f[] pts = {a, b, c, d};
                for (int i = 0; i < 4; i++) {
                    Vector3f q = new Vector3f(pts[i]).rotateY(yaw).rotateX(.22f);
                    float persp = 6f / (6f - q.z);
                    xs[i] = cx + q.x * scale * persp;
                    ys[i] = base - q.y * scale * persp;
                    depth += q.z;
                }
                faces.add(new Face(xs, ys, depth, color));
            };
            p.box(-.24f, 0, -.12f, .24f, .72f, .12f, 0xFF3A4A5A, false);
            p.box(-.45f, .72f, -.13f, .45f, 1.44f, .13f, 0xFF4A5C6E, false);
            p.box(-.23f, 1.45f, -.23f, .23f, 1.91f, .23f, 0xFF5B7085, false);
            Cosmetics.draw(p, (now % 3_600_000L) / 1000f, 0, 0);
            faces.sort(Comparator.comparingDouble(Face::depth));
        }
        g.enableScissor(px, py, px + pw, py + ph);
        for (Face f : faces) fillPolygon(g, f);
        g.disableScissor();
    }

    /** Scanline fill in 2 px rows, which halves the draw calls. */
    private static void fillPolygon(GuiGraphics g, Face f) {
        float minY = Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
        for (float v : f.ys) { minY = Math.min(minY, v); maxY = Math.max(maxY, v); }
        for (int row = (int) Math.floor(minY); row < Math.ceil(maxY); row += 2) {
            float mid = row + 1, left = Float.MAX_VALUE, right = -Float.MAX_VALUE;
            for (int i = 0; i < 4; i++) {
                float y1 = f.ys[i], y2 = f.ys[(i + 1) % 4];
                if ((y1 <= mid) == (y2 <= mid)) continue;
                float at = f.xs[i] + (mid - y1) / (y2 - y1) * (f.xs[(i + 1) % 4] - f.xs[i]);
                left = Math.min(left, at);
                right = Math.max(right, at);
            }
            if (left <= right) {
                int a = Math.round(left);
                g.fill(a, row, Math.max(Math.round(right), a + 1), row + 2, f.color);
            }
        }
    }

    // ---------------- colour picker ----------------

    private int pickX() { return x + w / 2 - 75; }
    private int pickY() { return y + h / 2 - 75; }

    private void picker(GuiGraphics g) {
        int px = pickX(), py = pickY();
        g.fill(x, y, x + w, y + h, 0xA0000000);
        g.fill(px, py, px + 150, py + 150, BAR);
        g.drawString(font, picking.label, px + 10, py + 8, TEXT, false);
        for (int i = 0; i < 130; i += 2) {
            g.fillGradient(px + 10 + i, py + 22, px + 12 + i, py + 102, Painter.hsv(hsv[0], i / 129f, 1, 255), 0xFF000000);
            g.fill(px + 10 + i, py + 108, px + 12 + i, py + 118, Painter.hsv(i / 129f, 1, 1, 255));
            g.fill(px + 10 + i, py + 126, px + 12 + i, py + 136, mix(0xFF000000, picking.color | 0xFF000000, i / 129f));
        }
        marker(g, px + 10 + Math.round(hsv[1] * 129), py + 22 + Math.round((1 - hsv[2]) * 79));
        marker(g, px + 10 + Math.round(hsv[0] * 129), py + 113);
        marker(g, px + 10 + Math.round((picking.color >>> 24) / 255f * 129), py + 131);
        g.drawString(font, "Opacity " + Math.round((picking.color >>> 24) / 2.55f) + "%", px + 10, py + 139, MUTED, false);
    }

    private static void marker(GuiGraphics g, int mx, int my) {
        g.fill(mx - 3, my - 3, mx + 4, my + 4, 0xFF000000);
        g.fill(mx - 2, my - 2, mx + 3, my + 3, 0xFFFFFFFF);
    }

    private void pickAt(double mx, double my) {
        float fx = clamp((float) (mx - pickX() - 10) / 129f);
        int a = picking.color >>> 24;
        if (pickDrag == 1) {
            hsv[1] = fx;
            hsv[2] = 1 - clamp((float) (my - pickY() - 22) / 79f);
        } else if (pickDrag == 2) {
            hsv[0] = Math.min(fx, .999f);
        } else if (pickDrag == 3) {
            a = Math.round(fx * 255);
        }
        picking.color = Painter.hsv(hsv[0], hsv[1], hsv[2], a);
    }

    private static float clamp(float f) { return Math.max(0, Math.min(1, f)); }

    private void slideTo(double mx) {
        int len = track();
        float t = clamp((float) (mx - (rowX() + rowW() - 6 - len)) / len);
        float value = sliding.min + t * (sliding.max - sliding.min);
        sliding.value = sliding.whole() ? Math.round(value) : value;
    }

    // ---------------- input ----------------

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private void select(int newGroup, int newSection) {
        group = newGroup;
        section = newSection;
        scroll = 0;
        layout();
        WaterClient.play("click");
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        double mx = event.x(), my = event.y();
        typing = null;
        if (picking != null) {
            int px = pickX(), py = pickY();
            if (inside(mx, my, px + 10, py + 22, 130, 80)) pickDrag = 1;
            else if (inside(mx, my, px + 10, py + 106, 130, 14)) pickDrag = 2;
            else if (inside(mx, my, px + 10, py + 124, 130, 14)) pickDrag = 3;
            else if (!inside(mx, my, px, py, 150, 150)) picking = null;
            if (picking != null && pickDrag > 0) pickAt(mx, my);
            return true;
        }
        for (int i = 0; i < Config.GROUPS.length; i++) {
            if (inside(mx, my, tabX(i), y, tabW(), TOP)) {
                select(i, 0);
                return true;
            }
        }
        for (int i = 0; i < Config.SECTIONS[group].length; i++) {
            if (inside(mx, my, x + 4, y + TOP + 4 + i * 20, SIDE - 4, 18)) {
                select(group, i);
                return true;
            }
        }
        if (inside(mx, my, x + 4, y + h - 18, SIDE - 4, 16)) {
            options().forEach(Config.Option::reset);
            WaterClient.play("toggle");
            return true;
        }
        if (previewW > 0 && inside(mx, my, x + w - previewW, y + TOP, previewW, h - TOP)) {
            rotating = true;
            return true;
        }
        if (my < y + TOP || my >= y + h - 4) return false;
        List<Config.Option> list = options();
        for (int i = 0; i < list.size(); i++) {
            if (!inside(mx, my, rowX(), rowY(i), rowW(), ROW - 2)) continue;
            Config.Option o = list.get(i);
            switch (o.type) {
                case TOGGLE -> {
                    o.value = o.value > .5f ? 0 : 1;
                    if (o.key.equals("ui.preview")) layout();
                    WaterClient.play("toggle");
                }
                case CHOICE -> {
                    int n = o.choices.length;
                    o.value = (Math.round(o.value) + (event.button() == 1 ? n - 1 : 1)) % n;
                    WaterClient.play("click");
                }
                case SLIDER -> {
                    if (mx >= rowX() + rowW() - 12 - track()) {
                        sliding = o;
                        slideTo(mx);
                    }
                }
                case COLOR -> {
                    picking = o;
                    pickDrag = 0;
                    java.awt.Color.RGBtoHSB((o.color >> 16) & 255, (o.color >> 8) & 255, o.color & 255, hsv);
                    WaterClient.play("click");
                }
                case TEXT -> typing = o;
                case ACTION -> {
                    o.action.run();
                    WaterClient.play("toggle");
                }
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (typing == null) return super.charTyped(event);
        int code = event.codepoint();
        if (code >= 32 && code != 167 && typing.text.length() < 64) typing.text += Character.toString(code);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (typing == null) return super.keyPressed(event);
        int key = event.key();
        if (key == GLFW.GLFW_KEY_BACKSPACE && !typing.text.isEmpty()) {
            typing.text = typing.text.substring(0, typing.text.length() - 1);
        } else if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_ESCAPE) {
            typing = null;
        }
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (picking != null && pickDrag > 0) pickAt(event.x(), event.y());
        else if (sliding != null) slideTo(event.x());
        else if (rotating) yaw += (float) dx * .03f;
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        sliding = null;
        pickDrag = 0;
        rotating = false;
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (picking != null) return true;
        int max = Math.max(0, options().size() * ROW - (h - TOP - 8));
        scroll = Math.max(0, Math.min(max, scroll - (float) sy * ROW));
        return true;
    }
}
