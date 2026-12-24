package dev.waterclient.combat;

import dev.waterclient.config.Config;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.EntityHitResult;

/** When you click a blocking player, switch to a hotbar axe first, then switch back. */
public final class AxeSwap {
    private static int previous = -1, ticks;

    public static void beforeClick(Minecraft mc, LocalPlayer player) {
        if (!Config.on("axeswap") || !(mc.hitResult instanceof EntityHitResult hit)) return;
        if (!(hit.getEntity() instanceof Player target) || !target.isBlocking() || !target.getUseItem().is(Items.SHIELD)) return;
        if (player.getMainHandItem().is(ItemTags.AXES)) return;
        for (int slot = 0; slot < 9; slot++) {
            if (player.getInventory().getItem(slot).is(ItemTags.AXES)) {
                previous = player.getInventory().getSelectedSlot();
                player.getInventory().setSelectedSlot(slot);
                ticks = Config.pick("axeswap.back");
                return;
            }
        }
    }

    public static void tick(LocalPlayer player) {
        if (previous >= 0 && --ticks <= 0) {
            player.getInventory().setSelectedSlot(previous);
            previous = -1;
        }
    }
}
