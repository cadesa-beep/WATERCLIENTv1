package dev.waterclient.world;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import dev.waterclient.config.Config;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/** Per-item looks for dropped items, saved to their own file. */
public final class ItemRules {
    public record Rule(float scale, boolean beam, boolean hide, int color) {}

    private static Map<String, Rule> rules;

    private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("waterclient-items.json"); }

    private static Map<String, Rule> rules() {
        if (rules != null) return rules;
        rules = new HashMap<>();
        try {
            if (Files.exists(file())) {
                Map<String, Rule> read = new Gson().fromJson(Files.readString(file()), new TypeToken<Map<String, Rule>>() {}.getType());
                if (read != null) rules.putAll(read);
            }
        } catch (Exception e) {
            System.err.println("[WaterClient] could not load item rules: " + e);
        }
        return rules;
    }

    public static Rule of(ItemStack stack) {
        Rule rule = rules().get(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
        if (rule != null) return rule;
        return new Rule(Config.num("items.scale"), Config.on("items.beam"), false, Config.color("items.color"));
    }

    private static String typedId() {
        String id = Config.text("item.id").trim().toLowerCase(java.util.Locale.ROOT);
        return id.isEmpty() || id.contains(":") ? id : "minecraft:" + id;
    }

    public static void loadHeld() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.getMainHandItem().isEmpty()) return;
        String id = BuiltInRegistries.ITEM.getKey(mc.player.getMainHandItem().getItem()).toString();
        Config.option("item.id").text = id;
        Rule r = rules().get(id);
        if (r == null) return;
        Config.option("item.scale").value = r.scale();
        Config.option("item.beam").value = r.beam() ? 1 : 0;
        Config.option("item.hide").value = r.hide() ? 1 : 0;
        Config.option("item.color").color = r.color();
    }

    public static void save() {
        if (typedId().isEmpty()) return;
        rules().put(typedId(), new Rule(Config.num("item.scale"), Config.on("item.beam"), Config.on("item.hide"), Config.color("item.color")));
        write();
    }

    public static void delete() {
        rules().remove(typedId());
        write();
    }

    private static void write() {
        try {
            Files.writeString(file(), new Gson().toJson(rules));
        } catch (Exception e) {
            System.err.println("[WaterClient] could not save item rules: " + e);
        }
    }
}
