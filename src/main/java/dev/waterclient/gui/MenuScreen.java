package dev.waterclient.gui;

import dev.waterclient.WaterClient;
import dev.waterclient.config.Config;
import dev.waterclient.render.Painter;
import dev.waterclient.render.Cosmetics;
import dev.waterclient.render.Effects;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static dev.waterclient.render.Painter.alpha;
import static dev.waterclient.render.Painter.mix;
import static dev.waterclient.render.Painter.v;

public final class MenuScreen extends Screen {
    private static final int BG = 0xF2051422, PANEL = 0xF0082033, CARD = 0xD00D2B42, TEXT = 0xFFE6FAFF, MUTED = 0xFF6FA8BF;
    private static final int ROW = 24, SIDE = 92, HEAD = 30;
    private static int category;

    private final Map<String, Float> anim = new HashMap<>();
    private float open, scroll, scrollTarget, indicator = -1, yaw = 2.6f;
    private long last = System.currentTimeMillis();
    private Config.Option picking, sliding;
    private int pickDrag; // 1 = square, 2 = hue, 3 = alpha
    private final float[] hsv = new float[3];
    private boolean rotating;
    private long rippleAt;
    private int rippleX, rippleY;

    private int x, y, w, h, previewW;

    public MenuScreen() { super(Component.literal("WaterClient")); }

    @Override
    protected void init() {
        w = Math.min(width - 16, 520);
        h = Math.min(height - 16, 300);
        x = (width - w) / 2;
        y = (height - h) / 2;
        previewW = Config.on("ui.preview") && w >= 400 ? 140 : 0;
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        g.fill(0, 0, width, height, alpha(0xFF000000, Config.num("ui.dim")));
    }

    @Override
    public void onClose() {
        Config.save();
        super.onClose();
    }

    private float ease(String key, float target, float dt) {
        float v = anim.getOrDefault(key, target);
        v += (target - v) * Math.min(1, dt * 14);
        anim.put(key, v);
        return v;
    }

    private int listX() { return x + SIDE; }
    private int listW() { return w - SIDE - previewW; }

    private static void round(GuiGraphics g, int x, int y, int w, int h, int c) {
        g.fill(x + 2, y, x + w - 2, y + 1, c);
        g.fill(x + 1, y + 1, x + w - 1, y + 2, c);
        g.fill(x, y + 2, x + w, y + h - 2, c);
        g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, c);
        g.fill(x + 2, y + h - 1, x + w - 2, y + h, c);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        long now = System.currentTimeMillis();
        float dt = Math.min(.05f, (now - last) / 1000f) * Config.num("ui.anim");
        last = now;
        open = Math.min(1, open + dt * 5);
        float e = 1 - (1 - open) * (1 - open) * (1 - open);

        g.pose().pushMatrix();
        g.pose().translate(0, (1 - e) * 24);
        int accent = Config.color("ui.accent") | 0xFF000000;

        float sec = (now % 3_600_000L) / 1000f;
        round(g, x - 1, y - 1, w + 2, h + 2, alpha(accent, .55f));
        round(g, x, y, w, h, BG);
        g.fillGradient(x + 2, y + 2, x + w - 2, y + h - 2, 0x400E6FA0, 0x00000000);
        Water.bubbles(g, x, y, w, h, sec);
        round(g, x, y, SIDE, h, PANEL);
        Water.waves(g, x + 2, y + h - 2, w - 4, 16, sec, accent);
        Water.drop(g, x + 8, y + 9, accent);
        g.drawString(font, "WaterClient", x + 20, y + 11, TEXT, true);
        Water.waves(g, x + 8, y + 26, SIDE - 16, 3, sec * 2, accent);

        indicator = indicator < 0 ? category : indicator + (category - indicator) * Math.min(1, dt * 14);
        int iy = y + HEAD + 4 + Math.round(indicator * 18);
        round(g, x + 6, iy, SIDE - 12, 16, alpha(accent, .22f));
        g.fill(x + 6, iy + 2, x + 8, iy + 14, accent);
        for (int i = 0; i < Config.CATEGORIES.length; i++) {
            boolean hover = inside(mx, my, x + 6, y + HEAD + 4 + i * 18, SIDE - 12, 16);
            g.drawString(font, Config.CATEGORIES[i], x + 16, y + HEAD + 8 + i * 18, i == category || hover ? TEXT : MUTED, false);
        }

        g.drawString(font, Config.CATEGORIES[category], listX() + 12, y + 11, TEXT, true);
        boolean hoverReset = inside(mx, my, listX() + listW() - 48, y + 6, 40, 17);
        round(g, listX() + listW() - 48, y + 6, 40, 17, hoverReset ? alpha(accent, .45f) : CARD);
        g.drawString(font, "Reset", listX() + listW() - 41, y + 11, TEXT, false);

        scroll += (scrollTarget - scroll) * Math.min(1, dt * 16);
        List<Config.Option> options = Config.in(Config.CATEGORIES[category]);
        g.enableScissor(listX(), y + HEAD, listX() + listW(), y + h - 6);
        for (int i = 0; i < options.size(); i++) {
            Config.Option o = options.get(i);
            int ry = y + HEAD + i * ROW - Math.round(scroll);
            if (ry < y + HEAD - ROW || ry > y + h) continue;
            int rx = listX() + 8, rw = listW() - 16;
            float hov = ease(o.key + "h", picking == null && inside(mx, my, rx, ry, rw, ROW - 3) ? 1 : 0, dt);
            round(g, rx, ry, rw, ROW - 3, mix(CARD, 0xF0154563, hov));
            g.drawString(font, o.label, rx + 8, ry + 7, TEXT, false);
            int right = rx + rw - 8;
            switch (o.type) {
                case TOGGLE -> {
                    float t = ease(o.key, o.value, dt);
                    round(g, right - 24, ry + 5, 24, 11, mix(0xFF17405A, accent, t));
                    round(g, right - 22 + Math.round(t * 13), ry + 6, 9, 9, 0xFFFFFFFF);
                }
                case SLIDER -> {
                    float t = ease(o.key, (o.value - o.min) / (o.max - o.min), dt);
                    int sx = right - 80;
                    g.fill(sx, ry + 9, sx + 80, ry + 12, 0xFF17405A);
                    g.fill(sx, ry + 9, sx + Math.round(t * 80), ry + 12, accent);
                    round(g, sx + Math.round(t * 80) - 3, ry + 6, 7, 9, 0xFFFFFFFF);
                    String s = o.max > 20 ? String.valueOf(Math.round(o.value)) : String.format("%.2f", o.value);
                    g.drawString(font, s, sx - 8 - font.width(s), ry + 7, MUTED, false);
                }
                case CHOICE -> {
                    String s = o.choices[Math.round(o.value)];
                    round(g, right - 96, ry + 3, 96, 15, alpha(accent, .25f));
                    g.drawString(font, "<", right - 91, ry + 7, MUTED, false);
                    g.drawString(font, ">", right - 9, ry + 7, MUTED, false);
                    g.drawString(font, s, right - 48 - font.width(s) / 2, ry + 7, TEXT, false);
                }
                case COLOR -> {
                    round(g, right - 30, ry + 4, 30, 13, 0xFFFFFFFF);
                    g.fill(right - 29, ry + 5, right - 1, ry + 16, o.color | 0xFF000000);
                    String s = String.format("#%08X", o.color);
                    g.drawString(font, s, right - 36 - font.width(s), ry + 7, MUTED, false);
                }
            }
        }
        g.disableScissor();

        if (previewW > 0) preview(g, dt);
        if (picking != null) picker(g);
        float age = (now - rippleAt) / 500f;
        if (age < 1) Water.ripple(g, rippleX, rippleY, age * 18, alpha(accent, 1 - age));
        g.pose().popMatrix();
    }

    // ---------------- live preview: a tiny software renderer over the same geometry ----------------

    private record Face(float[] xs, float[] ys, float depth, int color) {}

    private void preview(GuiGraphics g, float dt) {
        int px = x + w - previewW + 4, py = y + 8, pw = previewW - 12, ph = h - 16;
        float time = (System.currentTimeMillis() % 3_600_000L) / 1000f;
        String cat = Config.CATEGORIES[category];
        if (cat.equals("Sky")) {
            int[] c = Effects.skyColors();
            g.fillGradient(px, py, px + pw, py + ph * 2 / 3, c[0], c[1]);
            g.fillGradient(px, py + ph * 2 / 3, px + pw, py + ph, c[1], c[2]);
            java.util.Random r = new java.util.Random(3);
            int n = Config.pick("sky.stars") / 12;
            for (int i = 0; i < n; i++) {
                int sx = px + r.nextInt(pw), sy = py + r.nextInt(ph * 2 / 3);
                g.fill(sx, sy, sx + 1, sy + 1, alpha(0xFFFFFFFF, .6f + .4f * (float) Math.sin(time * 2 + i)));
            }
        } else {
            g.fillGradient(px, py, px + pw, py + ph, 0xFF0C3A58, 0xFF020C18);
        }
        g.drawString(font, "Preview (drag)", px + 6, py + 6, MUTED, false);

        if (!rotating) yaw += dt * .5f;
        List<Face> faces = new ArrayList<>();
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
            faces.add(new Face(xs, ys, depth, glow ? alpha(color, .85f) : color));
        };
        // mannequin
        int skin = 0xFF55556E;
        p.box(-.24f, 0, -.12f, -.01f, .72f, .12f, skin, false);
        p.box(.01f, 0, -.12f, .24f, .72f, .12f, skin, false);
        p.box(-.25f, .72f, -.13f, .25f, 1.44f, .13f, 0xFF6A6A88, false);
        p.box(-.47f, .72f, -.12f, -.26f, 1.44f, .12f, skin, false);
        p.box(.26f, .72f, -.12f, .47f, 1.44f, .12f, skin, false);
        p.box(-.23f, 1.45f, -.23f, .23f, 1.91f, .23f, 0xFF7C7C9A, false);

        Cosmetics.draw(p, time, 0, 0);
        if (cat.equals("Hitboxes")) {
            int c = Config.color("hitbox.players.c");
            p.box(-.3f, 0, -.3f, .3f, 1.8f, .3f, alpha(c, Config.num("hitbox.fill")), false);
            if (Config.on("hitbox.outline")) p.boxEdges(-.3f, 0, -.3f, .3f, 1.8f, .3f, Config.num("hitbox.width"), c);
        }
        if (cat.equals("Particles")) {
            for (int i = 0; i < 30; i++) {
                float k = (time * .6f + i / 30f) % 1;
                float a = i * 2.4f;
                Vector3f at = v((float) Math.cos(a) * k, 1 + (float) Math.sin(a * 1.7f) * k * .8f, (float) Math.sin(a) * k);
                Cosmetics.diamond(p, at, .03f * (1 - k) * Config.num("particle.size"), Config.color("burst.color"), true);
            }
        }

        faces.sort(Comparator.comparingDouble(Face::depth));
        g.enableScissor(px, py + 16, px + pw, py + ph);
        for (Face f : faces) fillPolygon(g, f);
        g.disableScissor();
    }

    private static void fillPolygon(GuiGraphics g, Face f) {
        float minY = Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
        for (float v : f.ys) { minY = Math.min(minY, v); maxY = Math.max(maxY, v); }
        for (int row = (int) Math.floor(minY); row < Math.ceil(maxY); row++) {
            float mid = row + .5f, left = Float.MAX_VALUE, right = -Float.MAX_VALUE;
            for (int i = 0; i < 4; i++) {
                float y1 = f.ys[i], y2 = f.ys[(i + 1) % 4];
                if ((y1 <= mid) == (y2 <= mid)) continue;
                float at = f.xs[i] + (mid - y1) / (y2 - y1) * (f.xs[(i + 1) % 4] - f.xs[i]);
                left = Math.min(left, at);
                right = Math.max(right, at);
            }
            int a = Math.round(left), b = Math.round(right);
            if (left <= right) g.fill(a, row, Math.max(b, a + 1), row + 1, f.color);
        }
    }

    // ---------------- colour picker ----------------

    private int pickX() { return x + w / 2 - 75; }
    private int pickY() { return y + h / 2 - 75; }

    private void picker(GuiGraphics g) {
        int px = pickX(), py = pickY();
        g.fill(x, y, x + w, y + h, 0x99000000);
        round(g, px, py, 150, 150, PANEL);
        g.drawString(font, picking.label, px + 10, py + 8, TEXT, false);
        for (int i = 0; i < 130; i++) {
            g.fillGradient(px + 10 + i, py + 22, px + 11 + i, py + 102, Painter.hsv(hsv[0], i / 129f, 1, 255), 0xFF000000);
            g.fill(px + 10 + i, py + 108, px + 11 + i, py + 118, Painter.hsv(i / 129f, 1, 1, 255));
            g.fill(px + 10 + i, py + 126, px + 11 + i, py + 136, mix(0xFF000000, picking.color | 0xFF000000, i / 129f));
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
        int right = listX() + listW() - 16;
        float t = clamp((float) (mx - (right - 80)) / 80f);
        float value = sliding.min + t * (sliding.max - sliding.min);
        sliding.value = sliding.max > 20 ? Math.round(value) : value;
    }

    // ---------------- input ----------------

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        double mx = event.x(), my = event.y();
        rippleX = (int) mx;
        rippleY = (int) my;
        rippleAt = System.currentTimeMillis();
        if (picking != null) {
            int px = pickX(), py = pickY();
            if (inside(mx, my, px + 10, py + 22, 130, 80)) pickDrag = 1;
            else if (inside(mx, my, px + 10, py + 106, 130, 14)) pickDrag = 2;
            else if (inside(mx, my, px + 10, py + 124, 130, 14)) pickDrag = 3;
            else if (!inside(mx, my, px, py, 150, 150)) picking = null;
            if (picking != null && pickDrag > 0) pickAt(mx, my);
            return true;
        }
        for (int i = 0; i < Config.CATEGORIES.length; i++) {
            if (inside(mx, my, x + 6, y + HEAD + 4 + i * 18, SIDE - 12, 16)) {
                category = i;
                scroll = scrollTarget = 0;
                WaterClient.play("click");
                return true;
            }
        }
        if (inside(mx, my, listX() + listW() - 48, y + 6, 40, 17)) {
            Config.in(Config.CATEGORIES[category]).forEach(Config.Option::reset);
            WaterClient.play("toggle");
            return true;
        }
        if (previewW > 0 && inside(mx, my, x + w - previewW, y, previewW, h)) {
            rotating = true;
            return true;
        }
        if (!inside(mx, my, listX(), y + HEAD, listW(), h - HEAD - 6)) return false;
        List<Config.Option> options = Config.in(Config.CATEGORIES[category]);
        int i = (int) ((my - y - HEAD + scroll) / ROW);
        if (i < 0 || i >= options.size()) return false;
        Config.Option o = options.get(i);
        int right = listX() + listW() - 16;
        switch (o.type) {
            case TOGGLE -> {
                o.value = o.value > .5f ? 0 : 1;
                WaterClient.play("toggle");
            }
            case CHOICE -> {
                boolean back = event.button() == 1 || (mx >= right - 96 && mx < right - 48);
                int n = o.choices.length;
                o.value = (Math.round(o.value) + (back ? n - 1 : 1)) % n;
                WaterClient.play("click");
            }
            case SLIDER -> {
                if (mx >= right - 86) {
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
        int max = Math.max(0, Config.in(Config.CATEGORIES[category]).size() * ROW - (h - HEAD - 6));
        scrollTarget = Math.max(0, Math.min(max, scrollTarget - (float) sy * ROW));
        return true;
    }
}
