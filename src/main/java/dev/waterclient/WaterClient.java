package dev.waterclient;

import dev.waterclient.config.Config;
import dev.waterclient.render.Effects;
import dev.waterclient.render.WorldHook;
import dev.waterclient.gui.MenuScreen;
import dev.waterclient.gui.AppleSkin;
import dev.waterclient.gui.BetterTab;
import dev.waterclient.gui.StatusHud;
import dev.waterclient.world.Afk;
import dev.waterclient.world.MendAid;
import dev.waterclient.world.Optimizer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import dev.waterclient.gui.Hud;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import dev.waterclient.combat.FastPlace;
import dev.waterclient.combat.ShieldDoubleClick;
import dev.waterclient.combat.AxeSwap;
import dev.waterclient.world.Webs;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.client.player.ClientPlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import org.lwjgl.glfw.GLFW;

public final class WaterClient implements ClientModInitializer {
    private static boolean wasOnGround = true;
    private static double fallSpeed;
    private static int ticks, watch;
    private static LivingEntity lastHit;
    private static Object lastLevel;

    @Override
    public void onInitializeClient() {
        Config.load();
        KeyMapping menu = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.waterclient.menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, KeyMapping.Category.MISC));

        KeyMapping afk = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.waterclient.afk", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, KeyMapping.Category.MISC));
        KeyMapping mend = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.waterclient.mend", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, KeyMapping.Category.MISC));
        ClientLifecycleEvents.CLIENT_STOPPING.register(Optimizer::restoreCap);

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (menu.consumeClick()) if (mc.screen == null) mc.setScreen(new MenuScreen());
            while (afk.consumeClick()) {
                if (Afk.active()) Afk.stop();
                else Afk.start(mc);
            }
            Afk.tick(mc);
            while (mend.consumeClick()) MendAid.press(mc);
            tick(mc);
        });
        ClientPreAttackCallback.EVENT.register((mc, player, clickCount) -> {
            if (clickCount > 0) {
                StatusHud.click();
                AxeSwap.beforeClick(mc, player);
            }
            return false;
        });
        // hide the vanilla outline while the custom one is on
        WorldRenderEvents.BEFORE_BLOCK_OUTLINE.register((context, outline) -> !Config.on("outline"));
        WorldRenderEvents.AFTER_ENTITIES.register(WorldHook::render);

        AttackEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
            if (level.isClientSide() && entity instanceof LivingEntity living) {
                boolean crit = player.fallDistance > 0 && !player.onGround() && !player.isInWater();
                play(crit ? "crit" : "hit");
                if (Config.on("burst")) {
                    Effects.burst(entity.getX(), entity.getY() + entity.getBbHeight() * .6, entity.getZ(),
                            Config.color("burst.color"), Config.pick("burst.count"));
                }
                ShieldDoubleClick.onAttack(entity);
                lastHit = living;
                watch = 60;
            }
            return InteractionResult.PASS;
        });
        ClientPlayerBlockBreakEvents.AFTER.register((level, player, pos, state) -> play("break"));

        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("waterclient", "hud"), Hud::draw);
        HudElementRegistry.attachElementAfter(VanillaHudElements.FOOD_BAR,
                Identifier.fromNamespaceAndPath("waterclient", "food"), AppleSkin::draw);
        HudElementRegistry.replaceElement(VanillaHudElements.PLAYER_LIST, original -> (g, delta) -> {
            if (Config.on("tab")) BetterTab.draw(g);
            else original.render(g, delta);
        });
        ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> AppleSkin.tooltip(stack, lines));
    }

    private static void tick(Minecraft mc) {
        if (mc.level != lastLevel) {
            lastLevel = mc.level;
            lastHit = null;
            MendAid.reset();
            Effects.clear();
        }
        if (mc.level == null || mc.player == null || mc.isPaused() || Afk.active()) return;
        var p = mc.player;
        ticks++;
        AxeSwap.tick(p);
        FastPlace.tick(mc);
        Webs.tick(mc);
        Optimizer.tick(mc);

        boolean ground = p.onGround();
        double vy = p.getDeltaMovement().y;
        if (wasOnGround && !ground && vy > .2) play("jump");
        if (!wasOnGround && ground && fallSpeed < -.55) {
            play("land");
            if (Config.on("shockwave")) Effects.shockwave(p.getX(), p.getY(), p.getZ());
        }
        fallSpeed = ground ? 0 : vy;
        wasOnGround = ground;

        if (Config.on("steps") && p.getDeltaMovement().horizontalDistanceSqr() > .01) Effects.sparkle(p.getX(), p.getY(), p.getZ());
        Effects.ambient(p.getX(), p.getY(), p.getZ());

        if (lastHit != null && watch-- > 0) {
            if (lastHit.isDeadOrDying()) {
                play("kill");
                if (Config.on("burst")) Effects.burst(lastHit.getX(), lastHit.getY() + 1, lastHit.getZ(), 0xFFFFE066, 60);
                lastHit = null;
            }
        }
        if (p.getHealth() <= 6 && p.isAlive() && !p.isCreative() && !p.isSpectator() && ticks % 20 == 0) play("heartbeat");

        Effects.tick(p.getX(), p.getY(), p.getZ());
    }

    public static void play(String name) {
        if (!Config.on("sounds") || !Config.on("sound." + (name.equals("toggle") ? "click" : name))) return;
        SoundEvent event = SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("waterclient", name));
        Minecraft.getInstance().getSoundManager().play(
                SimpleSoundInstance.forUI(event, Config.num("sounds.pitch"), Config.num("sounds.volume")));
    }
}
