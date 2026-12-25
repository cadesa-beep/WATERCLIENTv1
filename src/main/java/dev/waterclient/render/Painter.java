package dev.waterclient.render;


import dev.waterclient.config.Config;
import org.joml.Vector3f;

/** Everything visual is made of coloured quads, shared by the world renderer and the menu preview. */
public interface Painter {
    void quad(Vector3f a, Vector3f b, Vector3f c, Vector3f d, int argb, boolean glow);

    default void quad(Vector3f a, Vector3f b, Vector3f c, Vector3f d, int argb) { quad(a, b, c, d, argb, false); }

    default void tri(Vector3f a, Vector3f b, Vector3f c, int argb, boolean glow) { quad(a, b, c, c, argb, glow); }

    /** Flat ribbon between two points, lying in the plane with the given normal. */
    default void line(Vector3f a, Vector3f b, float width, Vector3f normal, int argb, boolean glow) {
        Vector3f side = new Vector3f(b).sub(a).cross(normal);
        if (side.lengthSquared() < 1e-9f) return;
        side.normalize(width / 2);
        quad(new Vector3f(a).add(side), new Vector3f(b).add(side), new Vector3f(b).sub(side), new Vector3f(a).sub(side), argb, glow);
    }

    default void box(float x0, float y0, float z0, float x1, float y1, float z1, int c, boolean glow) {
        Vector3f a = v(x0, y0, z0), b = v(x1, y0, z0), cc = v(x1, y0, z1), d = v(x0, y0, z1);
        Vector3f e = v(x0, y1, z0), f = v(x1, y1, z0), g = v(x1, y1, z1), h = v(x0, y1, z1);
        quad(a, b, cc, d, c, glow);
        quad(e, h, g, f, c, glow);
        quad(a, e, f, b, shade(c, .85f), glow);
        quad(d, cc, g, h, shade(c, .85f), glow);
        quad(a, d, h, e, shade(c, .7f), glow);
        quad(b, f, g, cc, shade(c, .7f), glow);
    }

    default void boxEdges(float x0, float y0, float z0, float x1, float y1, float z1, float w, int c) {
        float h = w / 2;
        for (float y : new float[]{y0, y1}) for (float z : new float[]{z0, z1}) box(x0 - h, y - h, z - h, x1 + h, y + h, z + h, c, false);
        for (float x : new float[]{x0, x1}) for (float z : new float[]{z0, z1}) box(x - h, y0, z - h, x + h, y1, z + h, c, false);
        for (float x : new float[]{x0, x1}) for (float y : new float[]{y0, y1}) box(x - h, y - h, z0, x + h, y + h, z1, c, false);
    }

    /** Horizontal annulus; tilt rotates around the X axis (radians). */
    default void ring(Vector3f centre, float radius, float thickness, int segments, float phase, float tilt, int argb, boolean glow) {
        segments = Math.max(10, segments * (Config.pick("perf.quality") + 1) / 3);
        for (int i = 0; i < segments; i++) {
            float a = phase + i * 6.2831855f / segments, b = phase + (i + 1) * 6.2831855f / segments;
            quad(onRing(centre, radius - thickness / 2, a, tilt), onRing(centre, radius + thickness / 2, a, tilt),
                    onRing(centre, radius + thickness / 2, b, tilt), onRing(centre, radius - thickness / 2, b, tilt), argb, glow);
        }
    }

    static Vector3f onRing(Vector3f c, float r, float a, float tilt) {
        return new Vector3f((float) Math.cos(a) * r, 0, (float) Math.sin(a) * r).rotateX(tilt).add(c);
    }

    static Vector3f v(float x, float y, float z) { return new Vector3f(x, y, z); }

    static int alpha(int argb, float mul) {
        int a = Math.max(0, Math.min(255, (int) ((argb >>> 24) * mul)));
        return (argb & 0xFFFFFF) | (a << 24);
    }

    static int shade(int argb, float mul) {
        int r = Math.min(255, (int) (((argb >> 16) & 255) * mul));
        int g = Math.min(255, (int) (((argb >> 8) & 255) * mul));
        int b = Math.min(255, (int) ((argb & 255) * mul));
        return (argb & 0xFF000000) | r << 16 | g << 8 | b;
    }

    static int mix(int from, int to, float t) {
        t = Math.max(0, Math.min(1, t));
        int out = 0;
        for (int s = 0; s < 32; s += 8) {
            int a = (from >>> s) & 255, b = (to >>> s) & 255;
            out |= (int) (a + (b - a) * t) << s;
        }
        return out;
    }

    static int hsv(float h, float s, float v, int a) {
        return (java.awt.Color.HSBtoRGB(h, s, v) & 0xFFFFFF) | (a << 24);
    }
}
