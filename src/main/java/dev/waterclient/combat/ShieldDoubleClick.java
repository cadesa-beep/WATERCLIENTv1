package dev.waterclient.combat;

import dev.waterclient.config.Config;

import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.EntityHitResult;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

/** One click on a shield holder becomes two, the second after a random delay. */
public final class ShieldDoubleClick {
    private static boolean pending, sending;

    public static void onAttack(Entity entity) {
        if (pending || sending || !Config.on("shieldclick")) return;
        if (!(entity instanceof Player target) || !holdsShield(target)) return;
        pending = true;
        int a = Config.pick("shieldclick.min"), b = Config.pick("shieldclick.max");
        int low = Math.min(a, b), high = Math.max(a, b);
        long delay = ThreadLocalRandom.current().nextLong(low, high + 1);
        CompletableFuture.delayedExecutor(delay, TimeUnit.MILLISECONDS)
                .execute(() -> Minecraft.getInstance().execute(() -> followUp(target)));
    }

    private static boolean holdsShield(Player p) {
        return p.isBlocking() && p.getUseItem().is(Items.SHIELD);
    }

    private static void followUp(Player target) {
        pending = false;
        Minecraft mc = Minecraft.getInstance();
        // only if you are still aiming at the same player
        if (mc.player == null || mc.gameMode == null || mc.screen != null || !target.isAlive()) return;
        if (!(mc.hitResult instanceof EntityHitResult hit) || hit.getEntity() != target) return;
        sending = true;
        try {
            mc.gameMode.attack(mc.player, target);
            mc.player.swing(InteractionHand.MAIN_HAND);
        } finally {
            sending = false;
        }
    }
}
