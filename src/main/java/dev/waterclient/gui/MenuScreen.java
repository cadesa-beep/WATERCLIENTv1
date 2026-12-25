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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static dev.waterclient.render.Painter.alpha;
import static dev.waterclient.render.Painter.mix;
import static dev.waterclient.render.Painter.v;

/** Water-themed dashboard. Only flat fills, so it stays cheap while animating. */
public final class MenuScreen extends Screen {
    private static final int BG = 0xF2041019, BAR = 0xFF072031, ROWBG = 0xFF0A2234, HOVER = 0xFF10344E,
            OFF = 0xFF17425C, TEXT = 0xFFE4F9FF, MUTED = 0xFF6C9DB6;
    private static final int TOP = 30, SIDE = 86, ROW = 23;
    private static int group, section;

    private final Map<String, Float> anim = new HashMap<>();
    private float open, scroll, scrollTarget, tabAt = -1, sectionAt = -1, dt, yaw = 2.6f;
    private long last = System.currentTimeMillis(), previewAt;
    private Config.Option picking, sliding, typing;
    private int pickDrag; // 1 = square, 2 = hue, 3 = alpha
    private final float[] hsv = new float[3];
    private boolean rotating;
    private int x, y, w, h, previewW;
    private final List<Face> faces = new ArrayList<>();

    public MenuScreen() { super(Component.literal("WaterClient")); }

    @Override
    protected void init() {
        w = Math.min(width - 12, 440);
        h = Math.min(height - 12, 260);
        x = (width - w) / 2;
        y = (height - h) / 2;
        layout();
    }

    private void layout() {
        boolean cosmetic = group == 0 && section < 4;
        boolean wanted = sectionName().equals("Capes") || Config.on("ui.preview");
        previewW = cosmetic && wanted && w >= 360 ? 112 : 0;
        previewAt = 0;
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    public void onFilesDrop(List<Path> files) {
        files.forEach(Capes::upload);
        layout();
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
    private int tabStep() { return (w - SIDE - 8) / Config.GROUPS.length; }
    private int tabX(int i) { return x + SIDE + 4 + i * tabStep(); }
    private int tabW() { return tabStep() - 3; }
    private int rowX() { return x + SIDE + 6; }
    private int rowW() { return w - SIDE - previewW - 12; }
    private int rowY(int i) { return y + TOP + 6 + i * ROW - Math.round(scroll); }
    private int track() { return Math.min(70, rowW() / 4); }

    /** Frame-rate independent easing towards a target. */
    private float ease(float from, float to) { return from + (to - from) * (1 - (float) Math.exp(-dt * 16)); }

    private float eased(String key, float target) {
        float value = ease(anim.getOrDefault(key, target), target);
        anim.put(key, value);
        return value;
    }

    private static void round(GuiGraphics g, int x, int y, int w, int h, int c) {
        g.fill(x + 2, y, x + w - 2, y + 1, c);
        g.fill(x + 1, y + 1, x + w - 1, y + 2, c);
        g.fill(x, y + 2, x + w, y + h - 2, c);
        g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, c);
        g.fill(x + 2, y + h - 1, x + w - 2, y + h, c);
    }

    /** One strip of 4 px columns: the only animated decoration. */
    private void water(GuiGraphics g, int accent) {
        float time = (last % 3_600_000L) / 1000f;
        for (int i = 0; i < w - 4; i += 4) {
            int tall = 5 + (int) (3 * Math.sin(i * .05 + time * 2));
            int bx = x + 2 + i, right = Math.min(bx + 4, x + w - 2);
            g.fill(bx, y + h - 2 - tall, right, y + h - 2, alpha(accent, .16f));
            g.fill(bx, y + h - 2 - tall, right, y + h - 1 - tall, alpha(accent, .5f));
        }
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        long now = System.currentTimeMillis();
        dt = Math.min(.05f, (now - last) / 1000f) * Config.num("ui.anim");
        last = now;
        open = ease(open, 1);
        int accent = Config.color("ui.accent") | 0xFF000000;

        g.pose().pushMatrix();
        g.pose().translate(0, (1 - open) * 18);
        round(g, x - 1, y - 1, w + 2, h + 2, alpha(accent, .45f));
        round(g, x, y, w, h, BG);
        round(g, x, y, w, TOP, BAR);
        round(g, x, y + TOP, SIDE, h - TOP, BAR);
        if (Config.on("ui.waves")) water(g, accent);
        Water.drop(g, x + 8, y + 10, accent);
        g.drawString(font, "WaterClient", x + 19, y + 11, TEXT, false);

        tabAt = tabAt < 0 ? tabX(group) - x : ease(tabAt, tabX(group) - x);
        round(g, x + Math.round(tabAt), y + 6, tabW(), 18, alpha(accent, .28f));
        for (int i = 0; i < Config.GROUPS.length; i++) {
            String name = Config.GROUPS[i];
            boolean lit = i == group || inside(mx, my, tabX(i), y + 6, tabW(), 18);
            g.drawString(font, name, tabX(i) + (tabW() - font.width(name)) / 2, y + 11, lit ? TEXT : MUTED, false);
        }

        sectionAt = sectionAt < 0 ? section : ease(sectionAt, section);
        int sy = y + TOP + 6 + Math.round(sectionAt * 20);
        round(g, x + 5, sy, SIDE - 10, 18, alpha(accent, .25f));
        g.fill(x + 5, sy + 4, x + 7, sy + 14, accent);
        for (int i = 0; i < Config.SECTIONS[group].length; i++) {
            g.drawString(font, Config.SECTIONS[group][i], x + 13, y + TOP + 11 + i * 20, i == section ? TEXT : MUTED, false);
        }

        // live performance readout
        int fps = minecraft.getFps();
        g.drawString(font, fps + " FPS", x + 9, y + h - 42, fps >= 60 ? 0xFF6CFFC0 : 0xFFFFC86C, false);
        g.drawString(font, String.format("%.1f ms", 1000f / Math.max(1, fps)), x + 9, y + h - 31, MUTED, false);
        g.drawString(font, "Reset tab", x + 9, y + h - 17, inside(mx, my, x + 5, y + h - 21, SIDE - 10, 16) ? TEXT : MUTED, false);

        scroll = ease(scroll, scrollTarget);
        List<Config.Option> list = options();
        g.enableScissor(rowX(), y + TOP + 2, rowX() + rowW(), y + h - 11);
        for (int i = 0; i < list.size(); i++) {
            if (rowY(i) + ROW < y + TOP || rowY(i) > y + h) continue;
            row(g, list.get(i), rowY(i), mx, my, accent);
        }
        g.disableScissor();

        if (sectionName().equals("Capes") && list.size() * ROW < h - TOP - 30) {
            g.drawString(font, "Drag a picture onto this window", rowX() + 4, rowY(list.size()) + 4, MUTED, false);
        }
        if (previewW > 0) preview(g);
        if (picking != null) picker(g);
        g.pose().popMatrix();
    }

    private void row(GuiGraphics g, Config.Option o, int ry, int mx, int my, int accent) {
        int rx = rowX(), rw = rowW(), right = rx + rw - 6;
        float hover = eased(o.key + ".h", picking == null && inside(mx, my, rx, ry, rw, ROW - 2) ? 1 : 0);
        round(g, rx, ry, rw, ROW - 2, mix(ROWBG, HOVER, hover));
        int labelRoom = rw - 14;
        switch (o.type) {
            case TOGGLE -> {
                float t = eased(o.key, o.value);
                round(g, right - 22, ry + 5, 22, 11, mix(OFF, accent, t));
                round(g, right - 20 + Math.round(t * 11), ry + 6, 9, 9, TEXT);
                labelRoom -= 28;
            }
            case SLIDER -> {
                int len = track(), sx = right - len;
                int fill = Math.round(eased(o.key, (o.value - o.min) / (o.max - o.min)) * len);
                g.fill(sx, ry + 9, sx + len, ry + 12, OFF);
                g.fill(sx, ry + 9, sx + fill, ry + 12, accent);
                round(g, sx + fill - 3, ry + 6, 7, 9, TEXT);
                String text = o.whole() ? String.valueOf(Math.round(o.value)) : String.format("%.2f", o.value);
                g.drawString(font, text, sx - 7 - font.width(text), ry + 7, MUTED, false);
                labelRoom -= len + 40;
            }
            case CHOICE -> {
                String text = "< " + o.choices[Math.round(o.value)] + " >";
                g.drawString(font, text, right - font.width(text), ry + 7, accent, false);
                labelRoom -= font.width(text) + 8;
            }
            case COLOR -> {
                round(g, right - 22, ry + 4, 22, 13, TEXT);
                g.fill(right - 20, ry + 6, right - 2, ry + 15, o.color | 0xFF000000);
                labelRoom -= 28;
            }
            case ACTION -> {
                round(g, right - 30, ry + 4, 30, 13, mix(OFF, accent, hover));
                g.drawString(font, "Run", right - 24, ry + 7, TEXT, false);
                labelRoom -= 38;
            }
            case TEXT -> {
                String text = font.plainSubstrByWidth(o.text + (typing == o ? "_" : ""), rw / 2);
                g.drawString(font, text, right - font.width(text), ry + 7, typing == o ? accent : MUTED, false);
                labelRoom -= rw / 2 + 8;
            }
        }
        g.drawString(font, font.plainSubstrByWidth(o.label, Math.max(20, labelRoom)), rx + 7, ry + 7, TEXT, false);
    }

    // ---------------- optional preview, rebuilt 20 times a second ----------------

    private record Face(float[] xs, float[] ys, float depth, int color) {}

    private void preview(GuiGraphics g) {
        int px = x + w - previewW, py = y + TOP + 6, pw = previewW - 8, ph = h - TOP - 12;
        round(g, px, py, pw, ph, ROWBG);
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
        if (newGroup != group) sectionAt = -1;
        group = newGroup;
        section = newSection;
        scroll = scrollTarget = 0;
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
            if (inside(mx, my, tabX(i), y + 6, tabW(), 18)) {
                select(i, 0);
                return true;
            }
        }
        for (int i = 0; i < Config.SECTIONS[group].length; i++) {
            if (inside(mx, my, x + 5, y + TOP + 6 + i * 20, SIDE - 10, 18)) {
                select(group, i);
                return true;
            }
        }
        if (inside(mx, my, x + 5, y + h - 21, SIDE - 10, 16)) {
            options().forEach(Config.Option::reset);
            WaterClient.play("toggle");
            return true;
        }
        if (previewW > 0 && inside(mx, my, x + w - previewW, y + TOP, previewW, h - TOP)) {
            rotating = true;
            return true;
        }
        if (my < y + TOP || my >= y + h - 11) return false;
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
        int max = Math.max(0, options().size() * ROW - (h - TOP - 18));
        scrollTarget = Math.max(0, Math.min(max, scrollTarget - (float) sy * ROW));
        return true;
    }
}
