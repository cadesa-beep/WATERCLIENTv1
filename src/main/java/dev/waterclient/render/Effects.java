package dev.waterclient.render;

import dev.waterclient.config.Config;

import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

import static dev.waterclient.render.Painter.alpha;
import static dev.waterclient.render.Painter.mix;
import static dev.waterclient.render.Painter.v;

/** World-space particles, trails and sky. Positions are doubles so precision holds far from spawn. */
public final class Effects {
    private static final Random RNG = new Random();

    private static final class Particle {
        double x, y, z, vx, vy, vz, gravity;
        int age, life, color;
        float size;
    }

    private static final class Wave { double x, y, z; int age; }

    private static final List<Particle> PARTICLES = new ArrayList<>();
    private static final List<Wave> WAVES = new ArrayList<>();
    private static final List<double[]> TRAIL = new ArrayList<>();

    public static void clear() {
        PARTICLES.clear();
        WAVES.clear();
        TRAIL.clear();
    }

    public static void spawn(double x, double y, double z, double vx, double vy, double vz, double gravity, int life, float size, int color) {
        if (PARTICLES.size() >= 100 * (Config.pick("perf.quality") + 1)) return;
        Particle p = new Particle();
        p.x = x; p.y = y; p.z = z; p.vx = vx; p.vy = vy; p.vz = vz;
        p.gravity = gravity; p.life = Math.max(1, life); p.size = size; p.color = color;
        PARTICLES.add(p);
    }

    public static void burst(double x, double y, double z, int color, int count) {
        for (int i = 0; i < count; i++) {
            spawn(x, y, z, RNG.nextGaussian() * .12, RNG.nextGaussian() * .12 + .06, RNG.nextGaussian() * .12,
                    .012, 12 + RNG.nextInt(14), .06f, mix(color, 0xFFFFFFFF, RNG.nextFloat() * .4f));
        }
    }

    public static void shockwave(double x, double y, double z) {
        Wave w = new Wave();
        w.x = x; w.y = y; w.z = z;
        WAVES.add(w);
    }

    public static void sparkle(double x, double y, double z) {
        spawn(x + RNG.nextGaussian() * .2, y + RNG.nextDouble() * .2, z + RNG.nextGaussian() * .2,
                0, .02, 0, 0, 18, .045f, Config.color("steps.color"));
    }

    public static void ambient(double px, double py, double pz) {
        if (!Config.on("ambient")) return;
        int style = Config.pick("ambient.style");
        for (int i = 0; i < Config.pick("ambient.density"); i++) {
            double x = px + (RNG.nextDouble() - .5) * 24, z = pz + (RNG.nextDouble() - .5) * 24;
            switch (style) {
                case 1 -> spawn(x, py + 4 + RNG.nextDouble() * 6, z, 0, -.06, 0, 0, 100, .045f, 0xE0FFFFFF);
                case 2 -> spawn(x, py + 3 + RNG.nextDouble() * 5, z, .03, -.035, .012, 0, 110, .07f, 0xD0FFB0C8);
                case 4 -> spawn(x, py - 1 + RNG.nextDouble() * 3, z, RNG.nextGaussian() * .006, .05, RNG.nextGaussian() * .006, 0, 80, .05f, 0xB09FEAFF);
                case 3 -> spawn(x, py + RNG.nextDouble() * 2, z, 0, .045, 0, 0, 60, .04f, 0xFFFF8A3C);
                default -> spawn(x, py + RNG.nextDouble() * 4, z, RNG.nextGaussian() * .02, RNG.nextGaussian() * .012,
                        RNG.nextGaussian() * .02, 0, 80, .045f, 0xFFD8FF70);
            }
        }
    }

    public static void tick(double px, double py, double pz) {
        for (Iterator<Particle> it = PARTICLES.iterator(); it.hasNext(); ) {
            Particle p = it.next();
            if (++p.age >= p.life) { it.remove(); continue; }
            p.vy -= p.gravity;
            p.x += p.vx; p.y += p.vy; p.z += p.vz;
        }
        WAVES.removeIf(w -> ++w.age > 14);
        TRAIL.add(0, new double[]{px, py, pz});
        while (TRAIL.size() > Config.pick("trail.length")) TRAIL.remove(TRAIL.size() - 1);
    }

    /** right/up are the camera axes; cx, cy, cz the camera position; head is the interpolated player position. */
    public static void draw(Painter out, float pt, double cx, double cy, double cz, Vector3f right, Vector3f up, double[] head) {
        float sizeMul = Config.num("particle.size");
        for (Particle p : PARTICLES) {
            // previous position is derived from velocity, so motion stays smooth between ticks
            float back = 1 - pt;
            Vector3f c = v((float) (p.x - p.vx * back - cx), (float) (p.y - p.vy * back - cy), (float) (p.z - p.vz * back - cz));
            float fade = 1 - (p.age + pt) / p.life;
            float s = p.size * sizeMul * (.5f + fade * .5f);
            billboard(out, c, right, up, s, alpha(p.color, Math.min(1, fade * 2)));
            if (Config.pick("perf.quality") == 2) billboard(out, c, right, up, s * 2.4f, alpha(p.color, fade * .2f * Config.num("glow.strength")));
        }
        for (Wave w : WAVES) {
            float k = (w.age + pt) / 15f;
            out.ring(v((float) (w.x - cx), (float) (w.y - cy) + .05f, (float) (w.z - cz)), .3f + k * 2.2f,
                    .2f * (1 - k), 48, 0, 0, alpha(Config.color("trail.color"), 1 - k), true);
        }
        if (Config.on("trail") && head != null && TRAIL.size() > 1) {
            float h = Config.num("trail.height");
            double[] prev = head;
            for (int i = 1; i < TRAIL.size(); i++) {
                double[] cur = TRAIL.get(i);
                float a = 1 - (i - 1) / (float) TRAIL.size(), b = 1 - i / (float) TRAIL.size();
                double dx = cur[0] - prev[0], dy = cur[1] - prev[1], dz = cur[2] - prev[2];
                double d = dx * dx + dy * dy + dz * dz;
                if (d > .0004 && d < 16) {
                    out.quad(v((float) (prev[0] - cx), (float) (prev[1] - cy) + .1f, (float) (prev[2] - cz)),
                            v((float) (cur[0] - cx), (float) (cur[1] - cy) + .1f, (float) (cur[2] - cz)),
                            v((float) (cur[0] - cx), (float) (cur[1] - cy) + .1f + h * b, (float) (cur[2] - cz)),
                            v((float) (prev[0] - cx), (float) (prev[1] - cy) + .1f + h * a, (float) (prev[2] - cz)),
                            alpha(Config.color("trail.color"), (a + b) / 2 * .8f), false);
                }
                prev = cur;
            }
        }
    }

    public static void billboard(Painter p, Vector3f c, Vector3f right, Vector3f up, float s, int color) {
        Vector3f r = new Vector3f(right).mul(s), u = new Vector3f(up).mul(s);
        // diamond shape reads as a soft sparkle
        p.quad(new Vector3f(c).add(r), new Vector3f(c).add(u), new Vector3f(c).sub(r), new Vector3f(c).sub(u), color);
    }

    // ---------------- sky ----------------

    public static int[] skyColors() {
        return switch (Config.pick("sky.preset")) {
            case 1 -> new int[]{0xFF030716, 0xFF0B2740, 0xFF050B14};
            case 2 -> new int[]{0xFF12062B, 0xFF5A1D6E, 0xFF0A0418};
            case 3 -> new int[]{0xFF17063A, 0xFFFF2E97, 0xFF12021F};
            case 4 -> new int[]{0xFF000000, 0xFF0B0B14, 0xFF000000};
            case 5 -> new int[]{Config.color("sky.top"), Config.color("sky.mid"), Config.color("sky.low")};
            case 6 -> new int[]{0xFF020B1F, 0xFF0E7C9E, 0xFF01060F};
            default -> new int[]{0xFF27306B, 0xFFFF8A65, 0xFF3A1C45};
        };
    }

    /** Dome centred on the camera; terrain in front of it hides it through the depth test. */
    public static void sky(Painter p, float radius, float time) {
        int[] col = skyColors();
        float op = Config.num("sky.opacity"), haze = Config.num("sky.haze");
        int slices = 16, stacks = 10;
        for (int j = 0; j < stacks; j++) {
            float e0 = -1.5708f + 3.14159f * j / stacks, e1 = -1.5708f + 3.14159f * (j + 1) / stacks;
            // colour per band, weighted so the horizon stays rich
            float m = (float) Math.sin((e0 + e1) / 2);
            int c = mix(col[1], m >= 0 ? col[0] : col[2], (float) Math.pow(Math.abs(m), .65));
            c = mix(c, Config.color("sky.hazecolor"), haze * (float) Math.pow(1 - Math.abs(m), 6));
            c = alpha(c | 0xFF000000, op);
            for (int i = 0; i < slices; i++) {
                float a0 = 6.28318f * i / slices, a1 = 6.28318f * (i + 1) / slices;
                p.quad(dir(a0, e0, radius), dir(a1, e0, radius), dir(a1, e1, radius), dir(a0, e1, radius), c);
            }
        }
        float t = time * Config.num("sky.speed");
        Random r = new Random(7);
        int stars = Config.pick("sky.stars");
        for (int i = 0; i < stars; i++) {
            float az = r.nextFloat() * 6.28318f, el = (float) Math.asin(r.nextFloat() * .98f);
            float tw = .6f + .4f * (float) Math.sin(t * 2 + i);
            flat(p, az, el, radius * .97f, radius * (.0009f + r.nextFloat() * .0018f), alpha(0xFFFFFFFF, tw * op));
        }
        if (Config.pick("sky.preset") == 2) {
            for (int i = 0; i < 45; i++) {
                float az = r.nextFloat() * 6.28318f, el = .1f + r.nextFloat() * 1.1f;
                int c = i % 2 == 0 ? 0x14FF4FD8 : 0x144FB8FF;
                for (int k = 1; k <= 3; k++) flat(p, az, el, radius * .96f, radius * .05f * k, c);
            }
        }
        if (Config.on("sky.sun")) {
            boolean night = Config.pick("sky.preset") == 1 || Config.pick("sky.preset") == 4;
            int c = night ? 0xFFE8EEFF : 0xFFFFD27A;
            disc(p, 0f, .25f, radius * .95f, radius * .09f, c);
            disc(p, 0f, .25f, radius * .951f, radius * .15f, alpha(c, .18f));
        }
        if (Config.on("sky.aurora")) {
            for (int band = 0; band < 3; band++) {
                int c = band == 1 ? 0x7058A8FF : 0x7040FFB0;
                for (int i = 0; i < 48; i++) {
                    float a0 = 1.6f + i * .065f, a1 = a0 + .065f;
                    float e0 = .35f + band * .17f + (float) Math.sin(a0 * 3 + t * .5f + band) * .09f;
                    float e1 = .35f + band * .17f + (float) Math.sin(a1 * 3 + t * .5f + band) * .09f;
                    float fade = (float) Math.sin(3.14159f * (i + .5f) / 48) * (.7f + .3f * (float) Math.sin(i * .9f + t * 2));
                    int low = alpha(c, fade), high = alpha(c, fade * .3f);
                    p.quad(dir(a0, e0, radius * .94f), dir(a1, e1, radius * .94f), dir(a1, e1 + .07f, radius * .94f), dir(a0, e0 + .07f, radius * .94f), low);
                    p.quad(dir(a0, e0 + .07f, radius * .94f), dir(a1, e1 + .07f, radius * .94f), dir(a1, e1 + .2f, radius * .94f), dir(a0, e0 + .2f, radius * .94f), high);
                }
            }
        }
        if (Config.on("sky.shooting")) {
            float cycle = t / 3f;
            Random s = new Random((long) cycle);
            float k = (cycle % 1f) * 4;
            if (k < 1) {
                float az = s.nextFloat() * 6.28318f, el = .5f + s.nextFloat() * .6f;
                p.line(dir(az + k * .35f, el - k * .2f, radius * .9f), dir(az + k * .35f - .09f, el - k * .2f + .05f, radius * .9f),
                        radius * .004f, dir(az, el, 1), alpha(0xFFFFFFFF, 1 - k), false);
            }
        }
    }

    private static Vector3f dir(float az, float el, float r) {
        float c = (float) Math.cos(el) * r;
        return v((float) Math.sin(az) * c, (float) Math.sin(el) * r, (float) Math.cos(az) * c);
    }

    private static void flat(Painter p, float az, float el, float r, float s, int color) {
        Vector3f c = dir(az, el, r);
        Vector3f right = v((float) Math.cos(az), 0, -(float) Math.sin(az));
        Vector3f up = new Vector3f(c).cross(right).normalize();
        billboard(p, c, right, up, s, color);
    }

    private static void disc(Painter p, float az, float el, float r, float s, int color) {
        Vector3f c = dir(az, el, r);
        Vector3f right = v((float) Math.cos(az), 0, -(float) Math.sin(az));
        Vector3f up = new Vector3f(c).cross(right).normalize();
        for (int i = 0; i < 32; i++) {
            float a = i * .19635f, b = (i + 1) * .19635f;
            p.tri(c, new Vector3f(right).mul((float) Math.cos(a) * s).add(new Vector3f(up).mul((float) Math.sin(a) * s)).add(c),
                    new Vector3f(right).mul((float) Math.cos(b) * s).add(new Vector3f(up).mul((float) Math.sin(b) * s)).add(c), color, false);
        }
    }
}
