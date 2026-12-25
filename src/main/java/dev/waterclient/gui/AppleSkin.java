package dev.waterclient.gui;

import dev.waterclient.config.Config;
import dev.waterclient.render.Painter;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Saturation and food previews drawn over the vanilla hunger bar. */
public final class AppleSkin {
    public static void draw(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (!Config.on("food") || mc.options.hideGui || mc.player == null || mc.gameMode == null) return;
        if (!mc.gameMode.canHurtPlayer() || mc.player.getVehicle() instanceof LivingEntity) return;
        int right = g.guiWidth() / 2 + 91, y = g.guiHeight() - 39;
        int hunger = mc.player.getFoodData().getFoodLevel();
        float saturation = mc.player.getFoodData().getSaturationLevel();

        FoodProperties food = mc.player.getMainHandItem().get(DataComponents.FOOD);
        if (food == null) food = mc.player.getOffhandItem().get(DataComponents.FOOD);
        if (food != null && Config.on("food.preview")) {
            float pulse = Config.on("food.flash") ? .55f + .35f * (float) Math.sin(System.currentTimeMillis() / 200.0) : .7f;
            int colour = Painter.alpha(Config.color("food.preview.c"), pulse);
            int after = Math.min(20, hunger + food.nutrition());
            for (int point = hunger; point < after; point++) {
                // each icon holds two points and fills from its right side
                int x = right - (point / 2) * 8 - 9 + (point % 2 == 0 ? 5 : 1);
                g.fill(x, y + 2, x + 3, y + 7, colour);
            }
            if (Config.on("food.saturation")) {
                float total = Math.min(after, saturation + food.saturation());
                bar(g, right, y + 10, saturation, total, colour);
            }
        }
        if (Config.on("food.saturation")) bar(g, right, y + 10, 0, saturation, Config.color("food.saturation.c"));
        if (Config.on("food.text")) {
            String text = hunger + " / " + String.format("%.1f", saturation);
            g.drawString(mc.font, text, right + 4, y + 1, Config.color("food.text.c"), true);
        }
    }

    /** A thin line under the hunger icons, 4 pixels per saturation point, filling right to left. */
    private static void bar(GuiGraphics g, int right, int y, float from, float to, int colour) {
        int a = right - Math.round(to * 4), b = right - Math.round(from * 4);
        if (b > a) g.fill(a, y - 1, b, y, colour);
    }

    public static void tooltip(ItemStack stack, List<Component> lines) {
        if (!Config.on("food") || !Config.on("food.tooltip")) return;
        FoodProperties food = stack.get(DataComponents.FOOD);
        if (food == null) return;
        String text = "Hunger +" + food.nutrition() + "  Saturation +" + String.format("%.1f", food.saturation());
        lines.add(Component.literal(text).withColor(Config.color("food.tooltip.c") & 0xFFFFFF));
    }
}
