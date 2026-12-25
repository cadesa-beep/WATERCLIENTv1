package dev.waterclient.world;

import dev.waterclient.config.Config;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Finds cobwebs that are in line of sight, for highlighting only. */
public final class Webs {
    public static final List<BlockPos> VISIBLE = new ArrayList<>();
    private static int ticks;

    public static void tick(Minecraft mc) {
        if (++ticks % 10 != 0) return;
        VISIBLE.clear();
        if (!Config.on("webs") || mc.level == null || mc.player == null) return;
        int r = Config.pick("webs.range");
        BlockPos centre = mc.player.blockPosition();
        Vec3 eye = mc.player.getEyePosition();
        for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-r, -r, -r), centre.offset(r, r, r))) {
            if (!mc.level.getBlockState(pos).is(Blocks.COBWEB)) continue;
            BlockHitResult hit = mc.level.clip(new ClipContext(eye, Vec3.atCenterOf(pos),
                    ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, mc.player));
            if (hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(pos)) VISIBLE.add(pos.immutable());
            if (VISIBLE.size() >= 200) break;
        }
    }
}
