package dev.waterclient.render;

import dev.waterclient.config.Config;
import dev.waterclient.world.Webs;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

import static dev.waterclient.render.Painter.alpha;
import static dev.waterclient.render.Painter.v;

public final class WorldHook {
    private record Quad(Vector3f a, Vector3f b, Vector3f c, Vector3f d, int color) {}

    /** Collects quads so each render layer is written in one uninterrupted batch. */
    private static final class Batch implements Painter {
        final List<Quad> solid = new ArrayList<>(), glowing = new ArrayList<>();

        @Override
        public void quad(Vector3f a, Vector3f b, Vector3f c, Vector3f d, int argb, boolean glow) {
            if ((argb >>> 24) == 0) return;
            (glow ? glowing : solid).add(new Quad(a, b, c, d, argb));
        }
    }

    public static void render(WorldRenderContext context) {
        Minecraft mc = Minecraft.getInstance();
        PoseStack matrices = context.matrices();
        MultiBufferSource buffers = context.consumers();
        if (mc.level == null || mc.player == null || matrices == null || buffers == null) return;

        Camera camera = context.gameRenderer().getMainCamera();
        Vec3 cam = camera.position();
        float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        float time = (System.currentTimeMillis() % 3_600_000L) / 1000f;
        Batch batch = new Batch();

        if (Config.on("sky")) {
            float radius = Math.max(64f, mc.options.renderDistance().get() * 16f * 1.6f);
            Effects.sky(batch, radius, time);
            flush(batch, matrices, buffers);
        }

        for (Player player : mc.level.players()) {
            boolean self = player == mc.player;
            if (!self && !Config.on("others")) continue;
            if (self && mc.options.getCameraType().isFirstPerson()) continue;
            if (player.isInvisible() || player.isSpectator() || player.isSleeping() || player.isSwimming() || player.isFallFlying()) continue;
            Vec3 pos = player.getPosition(pt).subtract(cam);
            float yaw = Mth.rotLerp(pt, player.yBodyRotO, player.yBodyRot) * Mth.DEG_TO_RAD;
            float moving = (float) Math.min(1, player.getDeltaMovement().horizontalDistance() * 4);
            Vector3f origin = v((float) pos.x, (float) pos.y, (float) pos.z);
            // local (x, y, z) -> world: rotate by body yaw, then translate
            Painter local = (a, b, c, d, color, glow) -> batch.quad(
                    new Vector3f(a).rotateY(-yaw).add(origin), new Vector3f(b).rotateY(-yaw).add(origin),
                    new Vector3f(c).rotateY(-yaw).add(origin), new Vector3f(d).rotateY(-yaw).add(origin), color, glow);
            Cosmetics.draw(local, time, player.isCrouching() ? 1 : 0, moving);
        }

        if (Config.on("hitbox") || Config.on("hitbox.combat")) hitboxes(batch, mc, cam, pt);

        if (Config.on("webs")) {
            for (var pos : Webs.VISIBLE) {
                float x = (float) (pos.getX() - cam.x), y = (float) (pos.getY() - cam.y), z = (float) (pos.getZ() - cam.z);
                int c = Config.color("webs.color");
                batch.box(x, y, z, x + 1, y + 1, z + 1, alpha(c, Config.num("webs.fill")), false);
                batch.boxEdges(x, y, z, x + 1, y + 1, z + 1, Config.num("webs.width"), c);
            }
        }

        if (Config.on("outline") && !mc.options.hideGui && mc.hitResult instanceof BlockHitResult block
                && block.getType() == HitResult.Type.BLOCK) {
            var pos = block.getBlockPos();
            int c = Config.color("outline.color");
            if (Config.on("outline.rainbow")) c = Painter.hsv(time * .2f % 1f, .6f, 1f, c >>> 24);
            float pulse = Config.on("outline.pulse") ? .65f + .35f * (float) Math.sin(time * 4) : 1f;
            for (AABB part : mc.level.getBlockState(pos).getShape(mc.level, pos).toAabbs()) {
                AABB b = part.move(pos.getX() - cam.x, pos.getY() - cam.y, pos.getZ() - cam.z).inflate(.002);
                float x0 = (float) b.minX, y0 = (float) b.minY, z0 = (float) b.minZ;
                float x1 = (float) b.maxX, y1 = (float) b.maxY, z1 = (float) b.maxZ;
                float fill = Config.num("outline.fill") * pulse;
                if (fill > 0) batch.box(x0, y0, z0, x1, y1, z1, alpha(c, fill), false);
                batch.boxEdges(x0, y0, z0, x1, y1, z1, Config.num("outline.width"), alpha(c, pulse));
            }
        }

        if (Config.on("target") && mc.hitResult instanceof EntityHitResult hit && hit.getEntity() instanceof LivingEntity target) {
            Vec3 p = target.getPosition(pt).subtract(cam);
            float y = (float) p.y + target.getBbHeight() * (.5f + .45f * (float) Math.sin(time * 3));
            float r = target.getBbWidth() * .85f;
            int c = Config.color("target.color");
            batch.ring(v((float) p.x, y, (float) p.z), r, .04f, 40, time, 0, c, true);
            batch.ring(v((float) p.x, y, (float) p.z), r, .14f, 40, time, 0, alpha(c, .2f), true);
        }

        Vector3f right = new Vector3f(1, 0, 0).rotate(camera.rotation());
        Vector3f up = new Vector3f(0, 1, 0).rotate(camera.rotation());
        Vec3 me = mc.player.getPosition(pt);
        boolean hideTrail = mc.options.getCameraType().isFirstPerson();
        Effects.draw(batch, pt, cam.x, cam.y, cam.z, right, up, hideTrail ? null : new double[]{me.x, me.y, me.z});

        flush(batch, matrices, buffers);
    }

    private static void hitboxes(Batch batch, Minecraft mc, Vec3 cam, float pt) {
        double range = Config.num("hitbox.range");
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e == mc.player && mc.options.getCameraType().isFirstPerson()) continue;
            if (e.isInvisible() || e.distanceToSqr(mc.player) > range * range) continue;
            String kind;
            if (e instanceof Player) kind = "hitbox.players";
            else if (e instanceof ItemEntity || !(e instanceof LivingEntity)) kind = "hitbox.other";
            else if (e.getType().getCategory() == MobCategory.MONSTER) kind = "hitbox.hostile";
            else kind = "hitbox.passive";
            if (!Config.on(kind)) continue;
            int color = Config.color(kind + ".c");
            if (e instanceof LivingEntity living && living.hurtTime > 0) color = Config.color("hitbox.hurt");
            if (Config.on("hitbox.combat") && e instanceof LivingEntity && e != mc.player) {
                double reach = mc.player.entityInteractionRange();
                boolean inRange = e.getBoundingBox().distanceToSqr(mc.player.getEyePosition(pt)) <= reach * reach;
                color = Config.color(inRange ? "hitbox.combat.in" : "hitbox.combat.out");
            }
            Vec3 shift = e.getPosition(pt).subtract(e.position()).subtract(cam);
            AABB b = e.getBoundingBox().move(shift.x, shift.y, shift.z);
            float x0 = (float) b.minX, y0 = (float) b.minY, z0 = (float) b.minZ;
            float x1 = (float) b.maxX, y1 = (float) b.maxY, z1 = (float) b.maxZ;
            float fill = Config.num("hitbox.fill");
            if (fill > 0) batch.box(x0, y0, z0, x1, y1, z1, alpha(color, fill), false);
            if (Config.on("hitbox.outline")) batch.boxEdges(x0, y0, z0, x1, y1, z1, Config.num("hitbox.width"), color);
            if (Config.on("hitbox.look") && e instanceof LivingEntity) {
                Vec3 eye = e.getEyePosition(pt).subtract(cam);
                Vec3 look = e.getViewVector(pt).scale(1.5);
                Vector3f from = v((float) eye.x, (float) eye.y, (float) eye.z);
                Vector3f to = new Vector3f(from).add((float) look.x, (float) look.y, (float) look.z);
                batch.line(from, to, Config.num("hitbox.width") * 1.5f, new Vector3f(from).negate(), color, false);
            }
        }
    }

    private static void flush(Batch batch, PoseStack matrices, MultiBufferSource buffers) {
        PoseStack.Pose pose = matrices.last();
        if (!batch.solid.isEmpty()) {
            VertexConsumer out = buffers.getBuffer(RenderTypes.debugQuads());
            for (Quad q : batch.solid) emit(out, pose, q.a, q.b, q.c, q.d, q.color);
        }
        if (!batch.glowing.isEmpty()) {
            VertexConsumer out = buffers.getBuffer(RenderTypes.lightning());
            for (Quad q : batch.glowing) {
                // both windings, as this layer culls back faces
                emit(out, pose, q.a, q.b, q.c, q.d, q.color);
                emit(out, pose, q.d, q.c, q.b, q.a, q.color);
            }
        }
        batch.solid.clear();
        batch.glowing.clear();
    }

    private static void emit(VertexConsumer out, PoseStack.Pose pose, Vector3f a, Vector3f b, Vector3f c, Vector3f d, int color) {
        out.addVertex(pose, a.x, a.y, a.z).setColor(color);
        out.addVertex(pose, b.x, b.y, b.z).setColor(color);
        out.addVertex(pose, c.x, c.y, c.z).setColor(color);
        out.addVertex(pose, d.x, d.y, d.z).setColor(color);
    }
}
