package dev.waterclient.config;


import dev.waterclient.render.Capes;
import dev.waterclient.world.Afk;
import dev.waterclient.world.ItemRules;
import dev.waterclient.world.Presets;
import dev.waterclient.world.Optimizer;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** All settings live here; the menu is generated from this registry. */
public final class Config {
    public enum Type { TOGGLE, SLIDER, CHOICE, COLOR, TEXT, ACTION }

    public static final class Option {
        public final String category, key, label;
        public final Type type;
        public final float min, max, def;
        public final String[] choices;
        /** toggle 0/1, slider value, choice index */
        public float value;
        /** ARGB for colour options */
        public int color;
        private final int defColor;
        public String text = "", defText = "";
        public Runnable action;

        public boolean whole() { return max > 20 || label.contains("(ticks)"); }

        Option(String category, String key, String label, Type type, float def, float min, float max, int color, String[] choices) {
            this.category = category; this.key = key; this.label = label; this.type = type;
            this.def = def; this.value = def; this.min = min; this.max = max;
            this.color = color; this.defColor = color; this.choices = choices;
        }

        public void reset() { value = def; color = defColor; text = defText; }
    }

    public static final String[] GROUPS = {"Cosmetics", "World", "Combat", "HUD", "Client", "Presets"};
    public static final String[][] SECTIONS = {{"Wings", "Halo", "Capes", "Extras", "Particles"}, {"Sky", "Blocks", "Hitboxes", "Items"},
            {"Combat", "PvP"}, {"HUD", "Status", "AppleSkin", "Chat", "Tab"}, {"Optimization", "AFK", "Sounds", "Client"}, {"Presets"}};
    private static final Map<String, Option> OPTIONS = new LinkedHashMap<>();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static String cat;

    static {
        cat = "Wings";
        toggle("wings", "Enable wings", true);
        choice("wings.style", "Design", 6, "Angel", "Demon", "Butterfly", "Crystal", "Mecha", "Phoenix", "Tide");
        color("wings.c1", "Inner colour", 0xE0CFFBFF);
        color("wings.c2", "Tip colour", 0xC01E7BFF);
        slider("wings.size", "Size", 1f, .5f, 2f);
        slider("wings.speed", "Flap speed", 1f, 0f, 3f);
        slider("wings.flap", "Flap range", 1f, 0f, 2f);
        slider("wings.spread", "Resting spread", 25f, 0f, 70f);
        slider("wings.height", "Height offset", 0f, -.5f, .5f);
        toggle("wings.glow", "Glow edges", false);
        toggle("wings.rainbow", "Rainbow", false);

        cat = "Halo";
        toggle("halo", "Enable halo", true);
        choice("halo.style", "Style", 6, "Ring", "Double", "Crown", "Orbit", "Runes", "Star", "Ripple");
        color("halo.color", "Colour", 0xFF5FE6FF);
        slider("halo.radius", "Radius", .32f, .15f, .8f);
        slider("halo.height", "Height", .28f, 0f, .8f);
        slider("halo.thickness", "Thickness", .05f, .01f, .12f);
        slider("halo.spin", "Spin speed", 1f, -4f, 4f);
        slider("halo.bob", "Bobbing", 1f, 0f, 3f);
        slider("halo.tilt", "Tilt", 0f, -30f, 30f);
        toggle("halo.glow", "Glow", true);
        toggle("halo.rainbow", "Rainbow", false);

        cat = "Capes";
        toggle("cape", "Custom cape", false);
        text("cape.file", "Picture name", "");
        action("cape.next", "Use next picture in folder", () -> Capes.next());
        action("cape.folder", "Open cape folder", () -> Capes.openFolder());
        choice("cape.res", "Picture detail", 1, "Low", "Medium", "High");
        slider("cape.flow", "Cape movement", 1f, 0f, 2f);
        slider("cape.length", "Cape length", 1f, .6f, 1.4f);

        cat = "Extras";
        toggle("hat", "Cone hat", false);
        color("hat.color", "Hat colour", 0xA02BB8E8);
        slider("hat.radius", "Hat radius", .6f, .3f, 1f);
        toggle("aura", "Ground aura", false);
        color("aura.color", "Aura colour", 0xB035D0FF);
        slider("aura.radius", "Aura radius", .8f, .4f, 2f);
        toggle("orbs", "Orbiting shards", false);
        color("orbs.color", "Shard colour", 0xFF7FE9FF);
        slider("orbs.count", "Shard count", 4f, 1f, 12f);
        toggle("others", "Show cosmetics on other players", false);

        cat = "Hitboxes";
        toggle("hitbox", "Enable hitboxes", false);
        toggle("hitbox.players", "Players", true);
        color("hitbox.players.c", "Player colour", 0xFF5EC8FF);
        toggle("hitbox.hostile", "Hostile mobs", true);
        color("hitbox.hostile.c", "Hostile colour", 0xFFFF5566);
        toggle("hitbox.passive", "Passive mobs", true);
        color("hitbox.passive.c", "Passive colour", 0xFF6BFF8F);
        toggle("hitbox.other", "Items and other", false);
        color("hitbox.other.c", "Other colour", 0xFFFFE066);
        color("hitbox.hurt", "Hurt flash colour", 0xFFFFFFFF);
        toggle("hitbox.outline", "Outline", true);
        slider("hitbox.width", "Outline thickness", .015f, .004f, .06f);
        slider("hitbox.fill", "Fill opacity", .12f, 0f, .8f);
        toggle("hitbox.look", "Look direction line", false);
        slider("hitbox.range", "Range", 32f, 8f, 128f);

        cat = "Blocks";
        toggle("webs", "Highlight visible cobwebs", false);
        color("webs.color", "Cobweb colour", 0xFFB8F4FF);
        slider("webs.width", "Cobweb outline thickness", .02f, .004f, .08f);
        slider("webs.fill", "Cobweb fill opacity", .1f, 0f, .8f);
        slider("webs.range", "Cobweb range", 8f, 2f, 16f);

        toggle("outline", "Custom block outline", false);
        color("outline.color", "Block outline colour", 0xFF35D0FF);
        slider("outline.width", "Block outline thickness", .012f, .004f, .08f);
        slider("outline.fill", "Block fill opacity", .15f, 0f, .8f);
        toggle("outline.pulse", "Block outline pulse", false);
        toggle("outline.rainbow", "Block outline rainbow", false);

        cat = "Sky";
        toggle("sky", "Custom sky", false);
        choice("sky.preset", "Skybox", 6, "Sunset", "Aurora night", "Nebula", "Synthwave", "Void", "Custom", "Deep ocean");
        color("sky.top", "Custom zenith", 0xFF101848);
        color("sky.mid", "Custom horizon", 0xFFFF8A65);
        color("sky.low", "Custom lower", 0xFF2A1638);
        slider("sky.opacity", "Sky opacity", 1f, .2f, 1f);
        slider("sky.stars", "Stars", 200f, 0f, 600f);
        toggle("sky.sun", "Sun / moon disc", true);
        toggle("sky.aurora", "Aurora ribbons", true);
        toggle("sky.shooting", "Shooting stars", true);
        slider("sky.haze", "Horizon haze", .35f, 0f, 1f);
        color("sky.hazecolor", "Haze colour", 0xFF6FE8E0);
        slider("sky.speed", "Animation speed", 1f, 0f, 3f);

        cat = "Particles";
        toggle("trail", "Ribbon trail", false);
        color("trail.color", "Trail colour", 0xB035C8FF);
        slider("trail.length", "Trail length", 20f, 5f, 60f);
        slider("trail.height", "Trail width", .7f, .1f, 1.6f);
        toggle("steps", "Movement sparkles", false);
        color("steps.color", "Sparkle colour", 0xFFA8F0FF);
        toggle("burst", "Hit bursts", true);
        color("burst.color", "Burst colour", 0xFF4FCBFF);
        slider("burst.count", "Burst amount", 12f, 5f, 80f);
        toggle("shockwave", "Landing shockwave", true);
        toggle("ambient", "Ambient particles", false);
        choice("ambient.style", "Ambient style", 4, "Fireflies", "Snow", "Petals", "Embers", "Bubbles");
        slider("ambient.density", "Ambient density", 2f, 1f, 10f);
        toggle("target", "Target ring", true);
        color("target.color", "Target colour", 0xE02EE6D6);
        slider("particle.size", "Particle size", 1f, .3f, 3f);

        cat = "Sounds";
        toggle("sounds", "Enable custom sounds", true);
        slider("sounds.volume", "Volume", .7f, 0f, 1f);
        slider("sounds.pitch", "Pitch", 1f, .5f, 1.8f);
        for (String[] s : new String[][]{{"click", "Menu clicks"}, {"hit", "Hit"}, {"crit", "Critical hit"}, {"kill", "Kill chime"},
                {"jump", "Jump"}, {"land", "Landing"}, {"break", "Block break"}, {"heartbeat", "Low health heartbeat"}}) {
            toggle("sound." + s[0], s[1], !s[0].equals("jump"));
        }

        cat = "Combat";
        toggle("hitbox.combat", "Combat hitboxes", false);
        color("hitbox.combat.out", "Out of range colour", 0xFF35D0FF);
        color("hitbox.combat.in", "In range colour", 0xFFFF4D5E);
        toggle("fastplace", "Fast place", false);
        slider("fastplace.min", "Min delay (ticks)", 1f, 1f, 4f);
        slider("fastplace.max", "Max delay (ticks)", 3f, 1f, 4f);
        toggle("shieldclick", "Shield double click", false);
        slider("shieldclick.min", "Min delay (ms)", 50f, 0f, 500f);
        slider("shieldclick.max", "Max delay (ms)", 70f, 0f, 500f);
        toggle("axeswap", "Axe swap on shield", false);
        slider("axeswap.back", "Swap back (ticks)", 4f, 2f, 40f);

        cat = "HUD";
        toggle("watermark", "Watermark", true);
        text("watermark.text", "Watermark text", "WaterClient");
        color("watermark.c1", "Watermark left colour", 0xFF1E6BFF);
        color("watermark.c2", "Watermark right colour", 0xFF5FF0FF);
        hud("watermark", 0, 100, 1.5f);
        toggle("fps", "FPS counter", true);
        text("fps.label", "FPS label", "FPS");
        color("fps.color", "FPS colour", 0xFFBFF4FF);
        toggle("fps.bg", "FPS background", false);
        toggle("fps.fake", "Fake FPS", false);
        slider("fps.value", "Fake FPS value", 500f, 1f, 5000f);
        slider("fps.jitter", "Fake FPS jitter", 15f, 0f, 200f);
        hud("fps", 0, 0, 1f);
        toggle("name", "Name tag on HUD", false);
        toggle("name.spoof", "Fake name (only you see it)", false);
        text("name.text", "Fake name", "Steve");
        color("name.color", "Name colour", 0xFF7FE9FF);
        hud("name", 0, 6, 1f);
        toggle("inv", "Inventory HUD", false);
        color("inv.bg", "Inventory background", 0x90041826);
        color("inv.border", "Inventory border", 0xC035D0FF);
        toggle("inv.slots", "Show slot squares", true);
        hud("inv", 100, 100, 1f);
        toggle("crosshair", "Custom crosshair ring", false);
        color("crosshair.color", "Crosshair colour", 0xD0BFF4FF);

        cat = "AppleSkin";
        toggle("food", "Food overlay", true);
        toggle("food.saturation", "Show saturation", true);
        color("food.saturation.c", "Saturation colour", 0xFFFFD83D);
        toggle("food.preview", "Preview held food", true);
        color("food.preview.c", "Preview colour", 0xFF5FF0FF);
        toggle("food.flash", "Pulse preview", true);
        toggle("food.tooltip", "Food values in tooltips", true);
        color("food.tooltip.c", "Tooltip colour", 0xFF7FE9FF);
        toggle("food.text", "Hunger and saturation numbers", false);
        color("food.text.c", "Number colour", 0xFFFFFFFF);

        cat = "Items";
        toggle("items", "Custom dropped items", false);
        slider("items.scale", "All items: size", 1f, .25f, 4f);
        toggle("items.beam", "All items: beam", false);
        color("items.color", "All items: beam colour", 0xC035D0FF);
        text("item.id", "Item ID to customise", "");
        action("item.load", "Use the item in my hand", () -> ItemRules.loadHeld());
        slider("item.scale", "This item: size", 1.5f, .25f, 4f);
        toggle("item.beam", "This item: beam", true);
        color("item.color", "This item: beam colour", 0xE0FFD83D);
        toggle("item.hide", "This item: hide it", false);
        action("item.save", "Save rule for this item", () -> ItemRules.save());
        action("item.delete", "Delete rule for this item", () -> ItemRules.delete());

        cat = "Chat";
        toggle("chat", "Better chat", true);
        toggle("chat.time", "Timestamps", true);
        color("chat.time.c", "Timestamp colour", 0xFF6FA8BF);
        toggle("chat.mention", "Highlight my name", true);
        color("chat.mention.c", "Mention colour", 0xFFFFD83D);
        toggle("chat.ping", "Sound on mention", true);
        toggle("chat.repeat", "Hide repeated messages", true);
        text("chat.filter", "Hide messages containing (a,b)", "");

        cat = "Tab";
        toggle("tab", "Better tab list", true);
        toggle("tab.heads", "Player heads", true);
        toggle("tab.ping", "Ping as numbers", true);
        toggle("tab.header", "Server header and footer", true);
        slider("tab.rows", "Players per column", 20f, 5f, 40f);
        slider("tab.scale", "Tab scale", 1f, .5f, 1.5f);
        color("tab.bg", "Background colour", 0xD0061420);
        color("tab.name", "Name colour", 0xFFE8F1F7);
        color("tab.self", "My name colour", 0xFF5FF0FF);

        cat = "Optimization";
        action("opt.max", "MAX FPS preset (one click)", () -> Optimizer.maxFps());
        action("opt.video", "Apply fast video settings", () -> Optimizer.fastVideo());
        toggle("opt.unfocused", "Limit FPS when tabbed out", true);
        slider("opt.unfocused.fps", "Tabbed-out FPS", 30f, 10f, 60f);
        toggle("opt.xp", "Hide XP orbs", false);
        toggle("opt.arrows", "Hide far arrows", false);
        toggle("opt.stands", "Hide all armour stands", false);
        toggle("opt.particles", "Reduce game particles", false);
        slider("opt.particles.keep", "Particles kept %", 30f, 0f, 100f);
        toggle("opt.cull", "Hide far entities", false);
        slider("opt.cull.mobs", "Mob distance", 48f, 16f, 128f);
        slider("opt.cull.items", "Dropped item distance", 24f, 8f, 128f);
        slider("opt.cull.decor", "Stand and frame distance", 32f, 8f, 128f);
        toggle("opt.weather", "Hide rain and snow", false);
        toggle("opt.auto", "Pause cosmetics on low FPS", true);
        slider("opt.auto.fps", "Pause below FPS", 45f, 20f, 240f);

        cat = "Status";
        toggle("effects", "Potion effect timers", true);
        toggle("effects.flash", "Flash when nearly over", true);
        hud("effects", 100, 30, 1f);
        toggle("armor", "Armour durability", true);
        toggle("armor.percent", "Show as percent", true);
        slider("armor.warn", "Warn below %", 15f, 0f, 60f);
        toggle("armor.sound", "Warning sound", true);
        hud("armor", 0, 55, 1f);
        toggle("mend", "Mend helper", true);
        hud("mend", 100, 65, 1f);

        cat = "PvP";
        action("pvp.video", "Apply PvP view settings", () -> Optimizer.pvpVideo());
        toggle("pvp.counts", "Totem, pearl, gapple counts", true);
        toggle("pvp.cps", "Clicks per second", true);
        toggle("pvp.ping", "Ping", true);
        toggle("pvp.coords", "Coordinates", false);
        color("pvp.color", "Text colour", 0xFFE8F6FF);
        toggle("pvp.totemwarn", "Warn when no totem in offhand", false);
        hud("pvp", 0, 35, 1f);

        cat = "Presets";
        action("preset.fps", "Max FPS", () -> Presets.maxFps());
        action("preset.pvp", "PvP", () -> Presets.pvp());
        action("preset.style", "Cosmetic showcase", () -> Presets.showcase());
        action("preset.default", "Reset everything to default", () -> Presets.defaults());
        for (int i = 1; i <= 3; i++) {
            int slot = i;
            action("preset.save" + i, "Save my settings to slot " + i, () -> Presets.save(slot));
            action("preset.load" + i, "Load slot " + i, () -> Presets.load(slot));
        }

        cat = "AFK";
        action("afk.now", "Start AFK mode now", () -> Afk.start(net.minecraft.client.Minecraft.getInstance()));
        slider("afk.auto", "Auto AFK after minutes (0 = off)", 0f, 0f, 30f);
        slider("afk.fps", "AFK frame cap", 10f, 10f, 30f);
        toggle("afk.damage", "Wake up if I take damage", true);

        cat = "Client";
        choice("perf.quality", "Detail", 1, "Low", "Medium", "High");
        slider("perf.rate", "Cosmetic animation rate", 30f, 10f, 60f);
        color("ui.accent", "Menu accent", 0xFF35D0FF);
        slider("ui.anim", "Animation speed", 1f, .25f, 3f);
        slider("ui.dim", "Background dim", .45f, 0f, .85f);
        toggle("ui.preview", "Live preview", false);
        slider("glow.strength", "Glow strength", 1f, 0f, 2f);
    }

    private static void add(Option o) { OPTIONS.put(o.key, o); }
    private static void toggle(String k, String l, boolean d) { add(new Option(cat, k, l, Type.TOGGLE, d ? 1 : 0, 0, 1, 0, null)); }
    private static void slider(String k, String l, float d, float min, float max) { add(new Option(cat, k, l, Type.SLIDER, d, min, max, 0, null)); }
    private static void choice(String k, String l, int d, String... c) { add(new Option(cat, k, l, Type.CHOICE, d, 0, c.length - 1, 0, c)); }
    private static void color(String k, String l, int d) { add(new Option(cat, k, l, Type.COLOR, 0, 0, 0, d, null)); }

    private static void text(String k, String l, String d) {
        Option o = new Option(cat, k, l, Type.TEXT, 0, 0, 0, 0, null);
        o.text = d;
        o.defText = d;
        add(o);
    }
    private static void action(String k, String l, Runnable run) {
        Option o = new Option(cat, k, l, Type.ACTION, 0, 0, 0, 0, null);
        o.action = run;
        add(o);
    }
    public static Option option(String key) { return OPTIONS.get(key); }
    private static void hud(String k, float x, float y, float scale) {
        String n = Character.toUpperCase(k.charAt(0)) + k.substring(1);
        slider(k + ".x", n + " X position %", x, 0f, 100f);
        slider(k + ".y", n + " Y position %", y, 0f, 100f);
        slider(k + ".scale", n + " scale", scale, .5f, 3f);
    }

    public static String text(String key) { return OPTIONS.get(key).text; }
    public static boolean on(String key) { return OPTIONS.get(key).value > .5f; }
    public static float num(String key) { return OPTIONS.get(key).value; }
    public static int pick(String key) { return Math.round(OPTIONS.get(key).value); }
    public static int color(String key) { return OPTIONS.get(key).color; }

    public static List<Option> in(String category) {
        List<Option> list = new ArrayList<>();
        for (Option o : OPTIONS.values()) if (o.category.equals(category)) list.add(o);
        return list;
    }

    private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("waterclient-v3.json"); }

    public static void load() { read(file()); }

    public static void save() { write(file()); }

    public static void resetAll() { OPTIONS.values().forEach(Option::reset); }

    public static void read(Path path) {
        try {
            if (!Files.exists(path)) return;
            JsonObject json = GSON.fromJson(Files.readString(path), JsonObject.class);
            for (Option o : OPTIONS.values()) {
                JsonElement e = json.get(o.key);
                if (e == null) continue;
                if (o.type == Type.TEXT) o.text = e.getAsString();
                else if (o.type == Type.COLOR) o.color = e.getAsInt();
                else o.value = Math.max(o.min, Math.min(o.max, e.getAsFloat()));
            }
        } catch (Exception e) {
            System.err.println("[WaterClient] could not load config: " + e);
        }
    }

    public static void write(Path path) {
        JsonObject json = new JsonObject();
        for (Option o : OPTIONS.values()) {
            if (o.type == Type.TEXT) json.addProperty(o.key, o.text);
            else json.add(o.key, o.type == Type.COLOR ? new JsonPrimitive(o.color) : new JsonPrimitive(o.value));
        }
        try {
            Files.writeString(path, GSON.toJson(json));
        } catch (Exception e) {
            System.err.println("[WaterClient] could not save config: " + e);
        }
    }
}
