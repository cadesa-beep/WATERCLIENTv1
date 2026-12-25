package dev.waterclient.render;

import dev.waterclient.config.Config;
import dev.waterclient.world.Webs;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import dev.waterclient.world.ItemRules;
import dev.waterclient.world.Optimizer;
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

import static dev.waterclient.render.Painter.alpha;
import static dev.waterclient.render.Painter.v;

public final class WorldHook {
    private static final Mesh FRAME = new Mesh(), SKY = new Mesh();
    private static final Mesh[] BODY = {new Mesh(), new Mesh()};
    private static final long[] BODY_AT = new long[2];
    private static long skyAt;

    public static void render(WorldRenderContext context) {
        Minecraft mc = Minecraft.getInstance();
        PoseStack matrices = context.matrices();
        MultiBufferSource buffers = context.consumers();
        if (mc.level == null || mc.player == null || matrices == null || buffers == null) return;

        Camera camera = context.gameRenderer().getMainCamera();
        Vec3 cam = camera.position();
        float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        float time = (System.currentTimeMillis() % 3_600_000L) / 1000f;
        Mesh batch = FRAME;
        batch.clear();
        long now = System.currentTimeMillis();

        if (Config.on("sky")) {
            float radius = Math.max(64f, mc.options.renderDistance().get() * 16f * 1.6f);
            // the sky barely moves, so rebuild it only 15 times a second
            if (now - skyAt >= 66) {
                skyAt = now;
                SKY.clear();
                Effects.sky(SKY, radius, time);
            }
            flush(SKY, matrices, buffers);
        }

        for (Player player : mc.level.players()) {
            if (Optimizer.cosmeticsPaused(mc)) break;
            boolean self = player == mc.player;
            if (!self && !Config.on("others")) continue;
            if (self && mc.options.getCameraType().isFirstPerson()) continue;
            if (player.isInvisible() || player.isSpectator() || player.isSleeping() || player.isSwimming() || player.isFallFlying()) continue;
            Vec3 pos = player.getPosition(pt).subtract(cam);
            if (pos.lengthSqr() > 48 * 48) continue;
            float yaw = Mth.rotLerp(pt, player.yBodyRotO, player.yBodyRot) * Mth.DEG_TO_RAD;
            int pose = player.isCrouching() ? 1 : 0;
            if (now - BODY_AT[pose] >= 1000 / Config.pick("perf.rate")) {
                BODY_AT[pose] = now;
                BODY[pose].clear();
                float moving = (float) Math.min(1, mc.player.getDeltaMovement().horizontalDistance() * 4);
                Cosmetics.draw(BODY[pose], time, pose, moving);
            }
            batch.add(BODY[pose], yaw, (float) pos.x, (float) pos.y, (float) pos.z);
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

        if (Config.on("items")) {
            for (Entity e : mc.level.entitiesForRendering()) {
                if (!(e instanceof ItemEntity item) || e.distanceToSqr(mc.player) > 48 * 48) continue;
                ItemRules.Rule rule = ItemRules.of(item.getItem());
                if (!rule.beam() || rule.hide()) continue;
                Vec3 p = item.getPosition(pt).subtract(cam);
                float x = (float) p.x, y = (float) p.y, z = (float) p.z;
                batch.quad(v(x - .04f, y, z), v(x + .04f, y, z), v(x + .04f, y + 2.5f, z), v(x - .04f, y + 2.5f, z), rule.color(), true);
                batch.quad(v(x, y, z - .04f), v(x, y, z + .04f), v(x, y + 2.5f, z + .04f), v(x, y + 2.5f, z - .04f), rule.color(), true);
                batch.ring(v(x, y + .05f, z), .35f * rule.scale(), .04f, 24, 0, 0, rule.color(), true);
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

    private static void hitboxes(Mesh batch, Minecraft mc, Vec3 cam, float pt) {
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

    private static void flush(Mesh mesh, PoseStack matrices, MultiBufferSource buffers) {
        PoseStack.Pose pose = matrices.last();
        if (mesh.has(false)) mesh.emit(buffers.getBuffer(RenderTypes.debugQuads()), pose, false);
        if (mesh.has(true)) mesh.emit(buffers.getBuffer(RenderTypes.lightning()), pose, true);
    }
}
