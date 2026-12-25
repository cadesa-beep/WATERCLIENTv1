package dev.waterclient.gui;

import dev.waterclient.WaterClient;
import dev.waterclient.config.Config;
import dev.waterclient.world.MendAid;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/** Effect timers, armour durability, mending help and PvP info. Display only. */
public final class StatusHud {
    private static final EquipmentSlot[] GEAR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
            EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND};
    private static final ArrayDeque<Long> CLICKS = new ArrayDeque<>();

    private record Line(String text, int color, ItemStack icon) {}

    // text is rebuilt 10 times a second instead of every frame
    private static final List<Line> EFFECTS = new ArrayList<>(), ARMOR = new ArrayList<>(), MEND = new ArrayList<>(), PVP = new ArrayList<>();
    private static long builtAt, warnedAt;

    public static void click() { CLICKS.add(System.currentTimeMillis()); }

    public static void draw(GuiGraphics g, Minecraft mc) {
        long now = System.currentTimeMillis();
        if (now - builtAt >= 100) {
            builtAt = now;
            build(mc, now);
        }
        panel(g, mc, "effects", EFFECTS);
        panel(g, mc, "armor", ARMOR);
        panel(g, mc, "mend", MEND);
        panel(g, mc, "pvp", PVP);
    }

    private static void build(Minecraft mc, long now) {
        EFFECTS.clear();
        ARMOR.clear();
        MEND.clear();
        PVP.clear();
        if (Config.on("effects")) effects(mc, now);
        boolean low = false;
        int missing = 0;
        boolean anyMending = false;
        for (EquipmentSlot slot : GEAR) {
            ItemStack stack = mc.player.getItemBySlot(slot);
            if (stack.isEmpty() || !stack.isDamageableItem()) continue;
            int left = stack.getMaxDamage() - stack.getDamageValue();
            int percent = left * 100 / Math.max(1, stack.getMaxDamage());
            if (Config.on("armor")) {
                boolean warn = percent <= Config.num("armor.warn");
                low |= warn;
                int colour = warn ? 0xFFFF5566 : percent < 50 ? 0xFFFFD85E : 0xFF7CFFA8;
                ARMOR.add(new Line(Config.on("armor.percent") ? percent + "%" : String.valueOf(left), colour, stack));
            }
            boolean mending = stack.getEnchantments().keySet().stream().anyMatch(e -> e.is(Enchantments.MENDING));
            if (mending) {
                anyMending = true;
                if (stack.getDamageValue() > 0) {
                    missing += stack.getDamageValue();
                    MEND.add(new Line("needs " + stack.getDamageValue(), 0xFFE8F6FF, stack));
                }
            }
        }
        ItemStack off = mc.player.getOffhandItem();
        if (Config.on("mend") && MendAid.mending(off)) {
            MEND.add(new Line(off.getDamageValue() > 0 ? "offhand repairing" : "offhand done, press mend key", 0xFF7CFFA8, off));
        }
        if (!Config.on("mend")) MEND.clear();
        else if (missing > 0) {
            // 1 XP repairs 2 durability and a bottle averages 7 XP
            int bottles = (missing + 13) / 14;
            int have = count(mc, Items.EXPERIENCE_BOTTLE);
            MEND.add(new Line("about " + bottles + " bottles (have " + have + ")", have >= bottles ? 0xFF7CFFA8 : 0xFFFFD85E, ItemStack.EMPTY));
        } else if (anyMending && count(mc, Items.EXPERIENCE_BOTTLE) > 0
                && mc.player.getMainHandItem().is(Items.EXPERIENCE_BOTTLE)) {
            MEND.add(new Line("Fully mended, stop throwing", 0xFF7CFFA8, ItemStack.EMPTY));
        }
        if (low && Config.on("armor.sound") && now - warnedAt > 10_000) {
            warnedAt = now;
            WaterClient.play("heartbeat");
        }
        pvp(mc, now);
    }

    private static void effects(Minecraft mc, long now) {
        for (MobEffectInstance effect : mc.player.getActiveEffects()) {
            int seconds = effect.getDuration() / 20;
            String time = effect.isInfiniteDuration() ? "inf" : String.format("%d:%02d", seconds / 60, seconds % 60);
            String level = effect.getAmplifier() > 0 ? " " + (effect.getAmplifier() + 1) : "";
            int colour = 0xFF000000 | effect.getEffect().value().getColor();
            boolean ending = !effect.isInfiniteDuration() && seconds < 10;
            if (ending && Config.on("effects.flash") && now / 250 % 2 == 0) colour = 0xFFFF5566;
            EFFECTS.add(new Line(effect.getEffect().value().getDisplayName().getString() + level + "  " + time, colour, ItemStack.EMPTY));
        }
    }

    private static void pvp(Minecraft mc, long now) {
        int colour = Config.color("pvp.color");
        while (!CLICKS.isEmpty() && now - CLICKS.peek() > 1000) CLICKS.poll();
        if (Config.on("pvp.cps")) PVP.add(new Line(CLICKS.size() + " CPS", colour, ItemStack.EMPTY));
        if (Config.on("pvp.ping")) {
            PlayerInfo info = mc.player.connection.getPlayerInfo(mc.player.getUUID());
            if (info != null) PVP.add(new Line(info.getLatency() + " ms", colour, ItemStack.EMPTY));
        }
        if (Config.on("pvp.coords")) {
            PVP.add(new Line(mc.player.getBlockX() + " " + mc.player.getBlockY() + " " + mc.player.getBlockZ(), colour, ItemStack.EMPTY));
        }
        if (Config.on("pvp.counts")) {
            for (Item item : new Item[]{Items.TOTEM_OF_UNDYING, Items.ENDER_PEARL, Items.GOLDEN_APPLE, Items.ENCHANTED_GOLDEN_APPLE}) {
                int n = count(mc, item);
                if (n > 0) PVP.add(new Line("x" + n, colour, new ItemStack(item)));
            }
        }
        if (Config.on("pvp.totemwarn") && !mc.player.getOffhandItem().is(Items.TOTEM_OF_UNDYING)) {
            PVP.add(new Line("NO TOTEM", 0xFFFF5566, ItemStack.EMPTY));
        }
    }

    private static int count(Minecraft mc, Item item) {
        int total = 0;
        for (int i = 0; i < mc.player.getInventory().getContainerSize(); i++) {
            ItemStack stack = mc.player.getInventory().getItem(i);
            if (stack.is(item)) total += stack.getCount();
        }
        return total;
    }

    private static void panel(GuiGraphics g, Minecraft mc, String key, List<Line> lines) {
        if (lines.isEmpty()) return;
        int width = 0, height = 6;
        for (Line line : lines) {
            width = Math.max(width, mc.font.width(line.text()) + (line.icon().isEmpty() ? 0 : 20));
            height += line.icon().isEmpty() ? 11 : 17;
        }
        width += 10;
        Hud.begin(g, key, width, height);
        Glass.panel(g, 0, 0, width, height, 0x70101C28);
        int y = 3;
        for (Line line : lines) {
            boolean icon = !line.icon().isEmpty();
            if (icon) g.renderItem(line.icon(), 4, y);
            g.drawString(mc.font, line.text(), icon ? 24 : 5, y + (icon ? 4 : 2), line.color(), true);
            y += icon ? 17 : 11;
        }
        g.pose().popMatrix();
    }
}
