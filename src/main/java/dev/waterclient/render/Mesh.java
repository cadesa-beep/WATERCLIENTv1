package dev.waterclient.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Vector3f;

import java.util.Arrays;

/** Reusable quad buffer: no per-quad objects, so cached shapes cost very little to redraw. */
public final class Mesh implements Painter {
    private float[] xyz = new float[12 * 256];
    private int[] colors = new int[256];
    private boolean[] glows = new boolean[256];
    private int size;

    public void clear() { size = 0; }

    private int next(int color, boolean glow) {
        if (size == colors.length) {
            colors = Arrays.copyOf(colors, size * 2);
            glows = Arrays.copyOf(glows, size * 2);
            xyz = Arrays.copyOf(xyz, size * 24);
        }
        colors[size] = color;
        glows[size] = glow;
        return size++ * 12;
    }

    private void put(int i, float x, float y, float z) {
        xyz[i] = x;
        xyz[i + 1] = y;
        xyz[i + 2] = z;
    }

    @Override
    public void quad(Vector3f a, Vector3f b, Vector3f c, Vector3f d, int argb, boolean glow) {
        if ((argb >>> 24) == 0) return;
        int i = next(argb, glow);
        put(i, a.x, a.y, a.z);
        put(i + 3, b.x, b.y, b.z);
        put(i + 6, c.x, c.y, c.z);
        put(i + 9, d.x, d.y, d.z);
    }

    /** Each edge is two crossed flat strips instead of a six-sided box. */
    @Override
    public void boxEdges(float x0, float y0, float z0, float x1, float y1, float z1, float w, int c) {
        float h = w / 2;
        for (int i = 0; i < 4; i++) {
            float a = (i & 1) == 0 ? 0 : 1, b = (i & 2) == 0 ? 0 : 1;
            float x = a == 0 ? x0 : x1;
            float z = b == 0 ? z0 : z1, yb = b == 0 ? y0 : y1; // x, z and y of this edge
            flat(x0, yb - h, z0 + (z1 - z0) * a, x1, yb - h, z0 + (z1 - z0) * a, 0, w, 0, c);
            flat(x0, yb, z0 + (z1 - z0) * a - h, x1, yb, z0 + (z1 - z0) * a - h, 0, 0, w, c);
            flat(x - h, y0, z, x - h, y1, z, w, 0, 0, c);
            flat(x, y0, z - h, x, y1, z - h, 0, 0, w, c);
            flat(x, yb - h, z0, x, yb - h, z1, 0, w, 0, c);
            flat(x - h, yb, z0, x - h, yb, z1, w, 0, 0, c);
        }
    }

    private void flat(float ax, float ay, float az, float bx, float by, float bz, float ox, float oy, float oz, int c) {
        if ((c >>> 24) == 0) return;
        int i = next(c, false);
        put(i, ax, ay, az);
        put(i + 3, bx, by, bz);
        put(i + 6, bx + ox, by + oy, bz + oz);
        put(i + 9, ax + ox, ay + oy, az + oz);
    }

    /** Adds another mesh rotated by a body yaw (radians) and moved to (x, y, z). */
    public void add(Mesh other, float yaw, float x, float y, float z) {
        float cos = (float) Math.cos(yaw), sin = (float) Math.sin(yaw);
        for (int q = 0; q < other.size; q++) {
            int i = next(other.colors[q], other.glows[q]), j = q * 12;
            for (int k = 0; k < 12; k += 3) {
                float lx = other.xyz[j + k], lz = other.xyz[j + k + 2];
                put(i + k, lx * cos - lz * sin + x, other.xyz[j + k + 1] + y, lx * sin + lz * cos + z);
            }
        }
    }

    public boolean has(boolean glow) {
        for (int q = 0; q < size; q++) if (glows[q] == glow) return true;
        return false;
    }

    public void emit(VertexConsumer out, PoseStack.Pose pose, boolean glow) {
        for (int q = 0; q < size; q++) {
            if (glows[q] != glow) continue;
            int i = q * 12;
            for (int k = 0; k < 4; k++) vertex(out, pose, i + k * 3, colors[q]);
            // the glow layer culls back faces, so it needs the reverse side too
            if (glow) for (int k = 3; k >= 0; k--) vertex(out, pose, i + k * 3, colors[q]);
        }
    }

    private void vertex(VertexConsumer out, PoseStack.Pose pose, int i, int color) {
        out.addVertex(pose, xyz[i], xyz[i + 1], xyz[i + 2]).setColor(color);
    }
}
