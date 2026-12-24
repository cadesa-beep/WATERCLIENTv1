package dev.waterclient.gui;

import dev.waterclient.WaterClient;
import dev.waterclient.config.Config;
import dev.waterclient.render.Cosmetics;
import dev.waterclient.render.Effects;
import dev.waterclient.render.Painter;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static dev.waterclient.render.Painter.alpha;
import static dev.waterclient.render.Painter.mix;
import static dev.waterclient.render.Painter.v;

/** Glass window with tabs across the top and settings as cards. */
public final class MenuScreen extends Screen {
    private static final int PANEL = 0xF0082033, TEXT = 0xFFE6FAFF, MUTED = 0xFF6FA8BF;
    private static final int TOP = 62, ROW = 32, TABS_PER_ROW = 6;
    private static int category;

    private float open, scroll, scrollTarget, yaw = 2.6f;
    private long last = System.currentTimeMillis();
    private Config.Option picking, sliding, typing;
    private int pickDrag; // 1 = square, 2 = hue, 3 = alpha
    private final float[] hsv = new float[3];
    private boolean rotating;
    private int x, y, w, h, previewW, columns;

    public MenuScreen() { super(Component.literal("WaterClient")); }

    @Override
    protected void init() {
        w = Math.min(width - 12, 460);
        h = Math.min(height - 12, 290);
        x = (width - w) / 2;
        y = (height - h) / 2;
        layout();
    }

    private void layout() {
        boolean visual = category <= 6;
        previewW = visual && Config.on("ui.preview") && w >= 360 ? 130 : 0;
        columns = previewW == 0 && w >= 360 ? 2 : 1;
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

    private int tabW() { return (w - 16) / TABS_PER_ROW; }
    private int tabX(int i) { return x + 8 + (i % TABS_PER_ROW) * tabW(); }
    private int tabY(int i) { return y + 24 + (i / TABS_PER_ROW) * 17; }
    private int cardW() { return (w - previewW - 16) / columns; }
    private int cardX(int i) { return x + 8 + (i % columns) * cardW(); }
    private int cardY(int i) { return y + TOP + (i / columns) * ROW - Math.round(scroll); }
    private List<Config.Option> options() { return Config.in(Config.CATEGORIES[category]); }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        long now = System.currentTimeMillis();
        float dt = Math.min(.05f, (now - last) / 1000f) * Config.num("ui.anim");
        last = now;
        open = Math.min(1, open + dt * 5);
        float e = 1 - (1 - open) * (1 - open) * (1 - open);
        float sec = (now % 3_600_000L) / 1000f;
        int accent = Config.color("ui.accent") | 0xFF000000;

        g.pose().pushMatrix();
        g.pose().translate(0, (e - 1) * 20);
        g.fillGradient(x, y, x + w, y + h, 0xF4072238, 0xF402080F);
        g.fillGradient(x, y, x + 2, y + h, accent, 0xFF0A3A70);
        g.fill(x, y, x + w, y + 1, alpha(accent, .8f));
        Water.bubbles(g, x, y, w, h, sec);
        Water.waves(g, x + 2, y + h, w - 2, 12, sec, accent);
        Water.drop(g, x + 9, y + 7, accent);
        g.drawString(font, "WaterClient", x + 21, y + 8, TEXT, true);

        for (int i = 0; i < Config.CATEGORIES.length; i++) {
            boolean hover = inside(mx, my, tabX(i), tabY(i), tabW() - 3, 15);
            g.fill(tabX(i), tabY(i), tabX(i) + tabW() - 3, tabY(i) + 15, i == category ? alpha(accent, .35f) : hover ? 0x40FFFFFF : 0x18FFFFFF);
            if (i == category) g.fill(tabX(i), tabY(i) + 14, tabX(i) + tabW() - 3, tabY(i) + 15, accent);
            String name = Config.CATEGORIES[i];
            g.drawString(font, name, tabX(i) + (tabW() - 3 - font.width(name)) / 2, tabY(i) + 4, i == category ? TEXT : MUTED, false);
        }
        g.drawString(font, "Reset", x + w - 34, y + 8, inside(mx, my, x + w - 40, y + 4, 36, 16) ? TEXT : MUTED, false);

        scroll += (scrollTarget - scroll) * Math.min(1, dt * 16);
        List<Config.Option> list = options();
        g.enableScissor(x + 4, y + TOP, x + w - previewW - 4, y + h - 6);
        for (int i = 0; i < list.size(); i++) card(g, list.get(i), cardX(i), cardY(i), cardW() - 4, mx, my, accent);
        g.disableScissor();

        if (previewW > 0) preview(g, dt);
        if (picking != null) picker(g);
        g.pose().popMatrix();
    }

    private void card(GuiGraphics g, Config.Option o, int cx, int cy, int cw, int mx, int my, int accent) {
        if (cy > y + h || cy + ROW < y + TOP) return;
        boolean hover = picking == null && inside(mx, my, cx, cy, cw, ROW - 4);
        boolean active = o.type == Config.Type.TOGGLE && o.value > .5f;
        g.fill(cx, cy, cx + cw, cy + ROW - 4, hover ? 0xD0144462 : 0xB00C2A42);
        g.fill(cx, cy, cx + 2, cy + ROW - 4, active ? accent : 0xFF17405A);
        g.enableScissor(cx, cy, cx + cw, cy + ROW - 4);
        g.drawString(font, o.label, cx + 8, cy + 5, TEXT, false);
        int low = cy + 17;
        switch (o.type) {
            case TOGGLE -> g.drawString(font, active ? "ON" : "OFF", cx + 8, low, active ? accent : MUTED, false);
            case SLIDER -> {
                String s = o.whole() ? String.valueOf(Math.round(o.value)) : String.format("%.2f", o.value);
                int track = cw - 56;
                float t = (o.value - o.min) / (o.max - o.min);
                g.fill(cx + 8, low + 3, cx + 8 + track, low + 5, 0xFF17405A);
                g.fill(cx + 8, low + 3, cx + 8 + Math.round(track * t), low + 5, accent);
                g.fill(cx + 6 + Math.round(track * t), low, cx + 10 + Math.round(track * t), low + 8, 0xFFFFFFFF);
                g.drawString(font, s, cx + cw - 6 - font.width(s), low, MUTED, false);
            }
            case CHOICE -> g.drawString(font, "< " + o.choices[Math.round(o.value)] + " >", cx + 8, low, accent, false);
            case COLOR -> {
                g.fill(cx + 8, low, cx + 40, low + 8, 0xFFFFFFFF);
                g.fill(cx + 9, low + 1, cx + 39, low + 7, o.color | 0xFF000000);
                g.drawString(font, String.format("#%08X", o.color), cx + 46, low, MUTED, false);
            }
            case TEXT -> {
                boolean on = typing == o;
                String cursor = on && System.currentTimeMillis() / 400 % 2 == 0 ? "_" : "";
                g.drawString(font, o.text + cursor, cx + 8, low, on ? accent : MUTED, false);
            }
        }
        g.disableScissor();
    }

    // ---------------- live preview: a tiny software renderer over the same geometry ----------------

    private record Face(float[] xs, float[] ys, float depth, int color) {}

    private void preview(GuiGraphics g, float dt) {
        int px = x + w - previewW + 2, py = y + TOP, pw = previewW - 8, ph = h - TOP - 6;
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
        g.fill(px, py, px + 150, py + 150, PANEL);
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
        int i = options().indexOf(sliding);
        float t = clamp((float) (mx - cardX(i) - 8) / (cardW() - 60));
        float value = sliding.min + t * (sliding.max - sliding.min);
        sliding.value = sliding.whole() ? Math.round(value) : value;
    }

    // ---------------- input ----------------

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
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
        for (int i = 0; i < Config.CATEGORIES.length; i++) {
            if (inside(mx, my, tabX(i), tabY(i), tabW() - 3, 15)) {
                category = i;
                scroll = scrollTarget = 0;
                layout();
                WaterClient.play("click");
                return true;
            }
        }
        if (inside(mx, my, x + w - 40, y + 4, 36, 16)) {
            options().forEach(Config.Option::reset);
            WaterClient.play("toggle");
            return true;
        }
        if (previewW > 0 && inside(mx, my, x + w - previewW, y + TOP, previewW, h - TOP)) {
            rotating = true;
            return true;
        }
        if (my < y + TOP || my >= y + h - 6) return false;
        List<Config.Option> list = options();
        for (int i = 0; i < list.size(); i++) {
            if (!inside(mx, my, cardX(i), cardY(i), cardW() - 4, ROW - 4)) continue;
            Config.Option o = list.get(i);
            switch (o.type) {
                case TOGGLE -> {
                    o.value = o.value > .5f ? 0 : 1;
                    WaterClient.play("toggle");
                }
                case CHOICE -> {
                    boolean back = event.button() == 1;
                    int n = o.choices.length;
                    o.value = (Math.round(o.value) + (back ? n - 1 : 1)) % n;
                    WaterClient.play("click");
                }
                case SLIDER -> {
                    sliding = o;
                    slideTo(mx);
                }
                case COLOR -> {
                    picking = o;
                    pickDrag = 0;
                    java.awt.Color.RGBtoHSB((o.color >> 16) & 255, (o.color >> 8) & 255, o.color & 255, hsv);
                    WaterClient.play("click");
                }
                case TEXT -> typing = o;
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (typing == null) return super.charTyped(event);
        int code = event.codepoint();
        if (code >= 32 && code != 167 && typing.text.length() < 24) typing.text += Character.toString(code);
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
        int rows = (options().size() + columns - 1) / columns;
        int max = Math.max(0, rows * ROW - (h - TOP - 6));
        scrollTarget = Math.max(0, Math.min(max, scrollTarget - (float) sy * ROW));
        return true;
    }
}
