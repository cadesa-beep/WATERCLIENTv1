package dev.waterclient.render;

import dev.waterclient.config.Config;

import org.joml.Vector3f;

import static dev.waterclient.render.Painter.alpha;
import static dev.waterclient.render.Painter.mix;
import static dev.waterclient.render.Painter.v;

/** Player-local space: feet at origin, +Y up, +Z forward. Time is in seconds. */
public final class Cosmetics {
    private static final float PI = 3.1415927f;

    public static void draw(Painter p, float time, float crouch, float moving) {
        if (Config.on("wings")) wings(p, time, crouch, moving);
        if (Config.on("halo")) halo(p, time, crouch);
        if (Config.on("cape")) cape(p, time, crouch, moving);
        if (Config.on("hat")) hat(p, crouch);
        if (Config.on("aura")) aura(p, time);
        if (Config.on("orbs")) orbs(p, time);
    }

    private static int rainbow(int base, float offset, float time) {
        return Painter.hsv((time * .15f + offset) % 1f, .6f, 1f, base >>> 24);
    }

    // ---------------- wings ----------------

    private static void wings(Painter p, float time, float crouch, float moving) {
        int style = Config.pick("wings.style");
        float speed = Config.num("wings.speed") * (style == 2 ? 2f : 1f) * (1 + moving * .8f);
        float wave = (float) Math.sin(time * 3f * speed);
        float sweep = (float) Math.toRadians(Config.num("wings.spread") + wave * 22f * Config.num("wings.flap"));
        float lift = (float) Math.sin(time * 3f * speed - .9f) * .09f * Config.num("wings.flap");
        float size = Config.num("wings.size");
        float y = 1.28f + Config.num("wings.height") - crouch * .2f;
        for (int side = -1; side <= 1; side += 2) {
            Wing w = new Wing(p, side, sweep, lift, size, y, -.17f - crouch * .12f, time);
            switch (style) {
                case 1 -> demon(w);
                case 2 -> butterfly(w);
                case 3 -> crystal(w);
                case 4 -> mecha(w);
                case 5 -> phoenix(w);
                case 6 -> tide(w);
                default -> angel(w);
            }
        }
    }

    /** Maps wing coordinates (u = outwards, h = up) into player space with flapping and tip bend. */
    private record Wing(Painter p, int side, float sweep, float lift, float size, float y, float z, float time) {
        Vector3f at(float u, float h) {
            float x = (float) Math.cos(sweep) * u * size;
            float back = (float) Math.sin(sweep) * u * size;
            return v(side * (.08f + x), y + h * size + lift * u * u, z - back);
        }

        int col(float u) {
            int c = mix(Config.color("wings.c1"), Config.color("wings.c2"), u);
            return Config.on("wings.rainbow") ? rainbow(c, u * .4f, time) : c;
        }

        void quad(float u1, float h1, float u2, float h2, float u3, float h3, float u4, float h4, int c) {
            p.quad(at(u1, h1), at(u2, h2), at(u3, h3), at(u4, h4), c);
        }

        void edge(float u1, float h1, float u2, float h2, float width) {
            int c = col(Math.max(u1, u2));
            boolean glow = Config.on("wings.glow");
            if (glow) p.line(at(u1, h1), at(u2, h2), width * size * 2.6f, v(0, 0, 1), alpha(c, .25f * Config.num("glow.strength")), true);
            p.line(at(u1, h1), at(u2, h2), width * size, v(0, 0, 1), c, glow);
        }

        /** Tapered blade from a root point towards an angle. */
        void feather(float u, float h, float angle, float len, float wid, float shadeT) {
            float dx = (float) Math.cos(angle), dy = (float) Math.sin(angle);
            float nx = -dy * wid, ny = dx * wid;
            float mu = u + dx * len * .65f, mh = h + dy * len * .65f;
            int c = col(shadeT);
            p.quad(at(u, h), at(mu + nx, mh + ny), at(u + dx * len, h + dy * len), at(mu - nx, mh - ny), c);
            p.line(at(u, h), at(u + dx * len * .9f, h + dy * len * .9f), .008f, v(0, 0, 1), Painter.shade(c, .75f), false);
        }
    }

    /** Height of the leading bone at distance u. */
    private static float arm(float u) { return .42f * (float) Math.sin(u * 2.2f); }

    private static void angel(Wing w) {
        for (int i = 0; i < 14; i++) {
            float t = i / 13f, u = t * 1.2f;
            float ang = -PI / 2 + t * t * 1.25f + (float) Math.sin(w.time() * 2 + i * .5f) * .02f;
            w.feather(u, arm(u), ang, .42f + .5f * (float) Math.sin(t * 2.3f), .075f, t);
        }
        for (int i = 0; i < 9; i++) {
            float t = i / 8f, u = t * 1.05f;
            w.feather(u, arm(u) + .02f, -PI / 2 + t * .7f, .28f + .12f * t, .08f, t * .5f);
        }
        for (int i = 0; i < 6; i++) w.edge(i * .2f, arm(i * .2f) + .03f, (i + 1) * .2f, arm((i + 1) * .2f) + .03f, .05f);
    }

    private static void phoenix(Wing w) {
        for (int i = 0; i < 16; i++) {
            float t = i / 15f, u = t * 1.25f;
            float flick = (float) Math.sin(w.time() * 9 + i * 1.7f) * .09f;
            w.feather(u, arm(u), -PI / 2 + t * 1.55f + flick, .4f + .65f * t + flick, .06f, .3f + t * .7f);
        }
        for (int i = 0; i < 6; i++) w.edge(i * .21f, arm(i * .21f), (i + 1) * .21f, arm((i + 1) * .21f), .06f);
    }

    /** Layered streams of water that ripple outwards, shedding droplets. */
    private static void tide(Wing w) {
        for (int s = 0; s < 6; s++) {
            float k = s / 5f, len = 1.45f - k * .5f, ang = .6f - k * 1.55f;
            float pu = 0, ph = 0;
            for (int i = 1; i <= 14; i++) {
                float t = i / 14f;
                float ripple = (float) Math.sin(t * 9 - w.time() * 4 + s) * .06f * t;
                float u = (float) Math.cos(ang) * len * t;
                float h = (float) Math.sin(ang) * len * t + .3f * (float) Math.sin(t * PI) + ripple;
                w.edge(pu, ph, u, h, .1f * (1 - t) + .012f);
                pu = u;
                ph = h;
            }
            float drop = (w.time() * .7f + s * .17f) % 1f;
            diamond(w.p(), w.at(pu, ph - drop * .5f), .03f * (1 - drop), w.col(1), true);
        }
    }

    private static void demon(Wing w) {
        float[][] tips = {{1.45f, .35f}, {1.3f, -.25f}, {.95f, -.6f}, {.5f, -.75f}, {.05f, -.45f}};
        float ku = .55f, kh = .5f;
        for (int i = 0; i < tips.length - 1; i++) {
            float[] a = tips[i], b = tips[i + 1];
            float mu = (a[0] + b[0]) / 2 * .9f + ku * .1f, mh = (a[1] + b[1]) / 2 * .8f + kh * .2f;
            w.quad(ku, kh, a[0], a[1], mu, mh, mu, mh, w.col(a[0] / 1.5f));
            w.quad(ku, kh, mu, mh, b[0], b[1], b[0], b[1], w.col(b[0] / 1.5f));
        }
        w.quad(0, .05f, ku, kh, .05f, -.45f, 0, -.2f, w.col(0));
        w.edge(0, 0, ku, kh, .07f);
        for (int i = 0; i < 4; i++) w.edge(ku, kh, tips[i][0], tips[i][1], .035f);
        w.edge(ku, kh, ku + .03f, kh + .22f, .03f);
    }

    private static void butterfly(Wing w) {
        lobe(w, .55f, .38f, .62f, .46f, .55f);
        lobe(w, .4f, -.38f, .42f, .4f, -.65f);
        w.edge(0, .05f, .4f, .9f, .012f);
    }

    private static void lobe(Wing w, float cu, float ch, float ru, float rh, float rot) {
        int n = 28;
        float cos = (float) Math.cos(rot), sin = (float) Math.sin(rot);
        float[][] pts = new float[n + 1][];
        for (int i = 0; i <= n; i++) {
            float a = i * 2 * PI / n;
            float k = 1 + .06f * (float) Math.sin(a * 6);
            float x = (float) Math.cos(a) * ru * k, y = (float) Math.sin(a) * rh * k;
            pts[i] = new float[]{cu + x * cos - y * sin, ch + x * sin + y * cos};
        }
        for (int i = 0; i < n; i++) {
            float[] a = pts[i], b = pts[i + 1];
            float ax = cu + (a[0] - cu) * .6f, ay = ch + (a[1] - ch) * .6f;
            float bx = cu + (b[0] - cu) * .6f, by = ch + (b[1] - ch) * .6f;
            w.quad(cu, ch, ax, ay, bx, by, bx, by, w.col(0));
            w.quad(ax, ay, a[0], a[1], b[0], b[1], bx, by, w.col(1));
            w.edge(a[0], a[1], b[0], b[1], .025f);
            if (i % 4 == 0) w.edge(0, 0, a[0], a[1], .01f);
        }
    }

    private static void crystal(Wing w) {
        for (int i = 0; i < 7; i++) {
            float t = i / 6f;
            float ang = .95f - t * 2.1f;
            float drift = (float) Math.sin(w.time() * 2 + i) * .035f;
            float r = .25f + drift, len = .95f - Math.abs(t - .25f) * .55f;
            float dx = (float) Math.cos(ang), dy = (float) Math.sin(ang);
            float u0 = dx * r, h0 = dy * r, u1 = dx * (r + len), h1 = dy * (r + len);
            float mu = dx * (r + len * .3f), mh = dy * (r + len * .3f), nx = -dy * .085f, ny = dx * .085f;
            w.quad(u0, h0, mu + nx, mh + ny, u1, h1, mu, mh, w.col(t * .5f + .5f));
            w.quad(u0, h0, mu, mh, u1, h1, mu - nx, mh - ny, Painter.shade(w.col(t * .5f), .75f));
            w.edge(u0, h0, mu + nx, mh + ny, .012f);
            w.edge(mu + nx, mh + ny, u1, h1, .012f);
        }
    }

    private static void mecha(Wing w) {
        for (int i = 0; i < 4; i++) {
            float ang = .7f - i * .48f + (float) Math.sin(w.time() * 1.5f) * .05f * (i - 1.5f);
            float len = 1.3f - i * .18f;
            float dx = (float) Math.cos(ang), dy = (float) Math.sin(ang), nx = -dy, ny = dx;
            float u0 = dx * .18f, h0 = dy * .18f, u1 = dx * len, h1 = dy * len;
            w.quad(u0 + nx * .05f, h0 + ny * .05f, u1 + nx * .09f, h1 + ny * .09f,
                    u1 + dx * .18f - nx * .03f, h1 + dy * .18f - ny * .03f, u0 - nx * .05f, h0 - ny * .05f, w.col(.1f + i * .08f));
            w.edge(u0, h0, u1, h1, .025f);
        }
        w.edge(0, .15f, 0, -.2f, .1f);
    }

    // ---------------- halo ----------------

    private static void halo(Painter p, float time, float crouch) {
        int c = Config.color("halo.color");
        if (Config.on("halo.rainbow")) c = rainbow(c, 0, time);
        boolean glow = Config.on("halo.glow");
        float r = Config.num("halo.radius"), t = Config.num("halo.thickness");
        float spin = time * Config.num("halo.spin");
        float tilt = (float) Math.toRadians(Config.num("halo.tilt"));
        Vector3f o = v(0, 1.8f + Config.num("halo.height") - crouch * .3f + (float) Math.sin(time * 2) * .025f * Config.num("halo.bob"), 0);
        if (glow) {
            float g = Config.num("glow.strength");
            p.ring(o, r, t * 2.5f, 40, 0, tilt, alpha(c, .22f * g), true);
            p.ring(o, r, t * 5f, 40, 0, tilt, alpha(c, .08f * g), true);
        }
        switch (Config.pick("halo.style")) {
            case 6 -> {
                for (int k = 0; k < 3; k++) {
                    float f = (time * .6f + k / 3f) % 1f;
                    p.ring(o, r * (.55f + f), t * (1 - f * .6f), 40, 0, tilt, alpha(c, 1 - f), glow);
                }
                p.ring(o, r * .55f, t, 40, spin, tilt, c, glow);
                for (int i = 0; i < 3; i++) diamond(p, Painter.onRing(o, r, spin * 2 + i * 2 * PI / 3, tilt), .03f, c, glow);
            }
            case 1 -> {
                p.ring(o, r, t, 40, spin, tilt, c, glow);
                p.ring(new Vector3f(o).add(0, .08f, 0), r * .65f, t * .7f, 32, -spin, -tilt, c, glow);
            }
            case 2 -> {
                p.ring(o, r, t, 40, spin, tilt, c, glow);
                for (int i = 0; i < 8; i++) {
                    float a = spin + i * PI / 4;
                    Vector3f top = Painter.onRing(o, r, a, tilt).add(0, i % 2 == 0 ? .2f : .11f, 0);
                    p.tri(Painter.onRing(o, r, a - .3f, tilt), top, Painter.onRing(o, r, a + .3f, tilt), c, glow);
                }
            }
            case 3 -> {
                p.ring(o, r, t * .4f, 40, 0, tilt, alpha(c, .5f), glow);
                for (int i = 0; i < 5; i++) diamond(p, Painter.onRing(o, r, spin * 1.5f + i * 2 * PI / 5, tilt), .05f + t * .5f, c, glow);
            }
            case 4 -> {
                p.ring(o, r, t * .35f, 40, 0, tilt, c, glow);
                p.ring(o, r * 1.35f, t * .35f, 40, 0, tilt, c, glow);
                for (int i = 0; i < 10; i++) {
                    float a = spin * .6f + i * PI / 5;
                    p.line(Painter.onRing(o, r * 1.08f, a, tilt), Painter.onRing(o, r * 1.27f, a + (i % 3 - 1) * .18f, tilt), t * .5f, v(0, 1, 0), c, glow);
                }
            }
            case 5 -> {
                for (int i = 0; i < 5; i++) {
                    p.line(Painter.onRing(o, r, spin + i * 2 * PI / 5, tilt), Painter.onRing(o, r, spin + (i + 2) * 2 * PI / 5, tilt), t * .6f, v(0, 1, 0), c, glow);
                }
                p.ring(o, r, t * .5f, 40, 0, tilt, c, glow);
            }
            default -> {
                p.ring(o, r, t, 40, spin, tilt, c, glow);
                p.ring(new Vector3f(o).add(0, t * .5f, 0), r, t * .4f, 40, spin, tilt, mix(c, 0xFFFFFFFF, .55f), glow);
            }
        }
    }

    public static void diamond(Painter p, Vector3f c, float s, int color, boolean glow) {
        Vector3f top = new Vector3f(c).add(0, s * 1.6f, 0), bot = new Vector3f(c).sub(0, s * 1.6f, 0);
        Vector3f[] m = {new Vector3f(c).add(s, 0, 0), new Vector3f(c).add(0, 0, s), new Vector3f(c).add(-s, 0, 0), new Vector3f(c).add(0, 0, -s)};
        for (int i = 0; i < 4; i++) {
            float shade = i % 2 == 0 ? 1f : .7f;
            p.tri(m[i], m[(i + 1) % 4], top, Painter.shade(color, shade), glow);
            p.tri(m[i], m[(i + 1) % 4], bot, Painter.shade(color, shade * .8f), glow);
        }
    }

    // ---------------- cape ----------------

    private static void cape(Painter p, float time, float crouch, float moving) {
        int[][] grid = Capes.grid();
        if (grid == null) return;
        int rows = grid.length, cols = grid[0].length;
        float flow = Config.num("cape.flow"), length = Config.num("cape.length");
        float angle = .12f + crouch * .45f + moving * .8f * flow;
        float top = 1.43f - crouch * .2f, back = -.15f - crouch * .1f, width = .62f;
        for (int r = 0; r < rows; r++) {
            float t0 = r / (float) rows, t1 = (r + 1) / (float) rows;
            float w0 = (float) Math.sin(time * 3 - t0 * 4) * .04f * flow * t0, w1 = (float) Math.sin(time * 3 - t1 * 4) * .04f * flow * t1;
            float y0 = top - t0 * length * (float) Math.cos(angle), y1 = top - t1 * length * (float) Math.cos(angle);
            float z0 = back - t0 * length * (float) Math.sin(angle) - w0, z1 = back - t1 * length * (float) Math.sin(angle) - w1;
            // neighbouring cells of the same colour are merged into one quad
            for (int c = 0; c < cols; ) {
                int colour = grid[r][c], end = c + 1;
                while (end < cols && grid[r][end] == colour) end++;
                // viewed from behind, the picture reads left to right
                float x0 = width / 2 - width * c / cols, x1 = width / 2 - width * end / cols;
                p.quad(v(x0, y0, z0), v(x1, y0, z0), v(x1, y1, z1), v(x0, y1, z1), colour);
                c = end;
            }
        }
    }

    // ---------------- extras ----------------

    private static void hat(Painter p, float crouch) {
        int c = Config.color("hat.color");
        float r = Config.num("hat.radius"), y = 1.85f - crouch * .3f;
        Vector3f top = v(0, y + .3f, 0), centre = v(0, y, 0);
        for (int i = 0; i < 32; i++) {
            float a = i * PI / 16, b = (i + 1) * PI / 16;
            p.tri(Painter.onRing(centre, r, a, 0), Painter.onRing(centre, r, b, 0), top, Painter.shade(c, .8f + .2f * (float) Math.sin(a)), false);
        }
        p.ring(centre, r, .025f, 32, 0, 0, c | 0xFF000000, true);
    }

    private static void aura(Painter p, float time) {
        int c = Config.color("aura.color");
        float r = Config.num("aura.radius");
        for (int i = 0; i < 3; i++) {
            float k = (time * .5f + i / 3f) % 1f;
            p.ring(v(0, .03f + i * .002f, 0), r * k, .05f, 48, 0, 0, alpha(c, 1 - k), true);
        }
        p.ring(v(0, .025f, 0), r, .03f, 6, time, 0, c, true);
        p.ring(v(0, .027f, 0), r * .75f, .02f, 3, -time * 1.4f, 0, c, true);
    }

    private static void orbs(Painter p, float time) {
        int n = Config.pick("orbs.count");
        for (int i = 0; i < n; i++) {
            float a = time * 1.6f + i * 2 * PI / n;
            Vector3f at = v((float) Math.cos(a) * .75f, 1f + (float) Math.sin(time * 2 + i) * .25f, (float) Math.sin(a) * .75f);
            diamond(p, at, .055f, Config.color("orbs.color"), true);
        }
    }
}
