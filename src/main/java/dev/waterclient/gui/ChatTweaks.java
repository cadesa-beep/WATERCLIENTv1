package dev.waterclient.gui;

import dev.waterclient.WaterClient;
import dev.waterclient.config.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public final class ChatTweaks {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static String last = "";
    private static long lastAt;

    public static boolean shouldHide(Component message) {
        if (!Config.on("chat")) return false;
        String text = message.getString();
        for (String word : Config.text("chat.filter").toLowerCase(Locale.ROOT).split(",")) {
            if (!word.isBlank() && text.toLowerCase(Locale.ROOT).contains(word.trim())) return true;
        }
        long now = System.currentTimeMillis();
        boolean repeat = Config.on("chat.repeat") && text.equals(last) && now - lastAt < 10_000;
        last = text;
        lastAt = now;
        return repeat;
    }

    public static Component decorate(Component message) {
        if (!Config.on("chat")) return message;
        MutableComponent out = Component.empty();
        if (Config.on("chat.time")) {
            out.append(Component.literal("[" + LocalTime.now().format(TIME) + "] ").withColor(Config.color("chat.time.c") & 0xFFFFFF));
        }
        String me = Minecraft.getInstance().getUser().getName();
        String text = message.getString();
        // your own lines start with your name, so they do not count as mentions
        boolean mention = Config.on("chat.mention") && text.contains(me) && !text.startsWith("<" + me + ">");
        if (mention) {
            out.append(Component.literal("\u25B6 ").withColor(Config.color("chat.mention.c") & 0xFFFFFF));
            if (Config.on("chat.ping")) WaterClient.play("toggle");
        }
        return out.append(message);
    }
}
