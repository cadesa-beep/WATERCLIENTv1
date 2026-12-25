package dev.waterclient.world;

import net.minecraft.client.Minecraft;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;

/** One key press moves your most damaged Mending item into the offhand. You throw the bottles. */
public final class MendAid {
    /** Inventory slot that received your original offhand item, or -1. */
    private static int parked = -1;

    public static boolean mending(ItemStack stack) {
        return stack.isDamageableItem() && stack.getEnchantments().keySet().stream().anyMatch(e -> e.is(Enchantments.MENDING));
    }

    private static int mostDamaged(Minecraft mc) {
        int best = -1, worst = 0;
        for (int i = 0; i < 36; i++) {
            ItemStack stack = mc.player.getInventory().getItem(i);
            if (mending(stack) && stack.getDamageValue() > worst) {
                worst = stack.getDamageValue();
                best = i;
            }
        }
        return best;
    }

    public static void press(Minecraft mc) {
        if (mc.player == null || mc.gameMode == null || mc.screen != null) return;
        ItemStack off = mc.player.getOffhandItem();
        // still repairing the current item, so leave it alone
        if (mending(off) && off.getDamageValue() > 0) return;
        int slot = mostDamaged(mc);
        if (slot >= 0) {
            swap(mc, slot);
            if (parked < 0) parked = slot;
        } else if (parked >= 0) {
            swap(mc, parked);
            parked = -1;
        }
    }

    public static void reset() { parked = -1; }

    private static void swap(Minecraft mc, int slot) {
        int menuSlot = slot < 9 ? 36 + slot : slot;
        mc.gameMode.handleInventoryMouseClick(mc.player.inventoryMenu.containerId, menuSlot, 40, ClickType.SWAP, mc.player);
    }
}
