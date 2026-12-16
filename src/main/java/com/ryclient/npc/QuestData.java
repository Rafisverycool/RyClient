package com.ryclient.npc;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.ryclient.core.Log;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;

/**
 * The quest runner's data file, config/ryclient/quests.json, made with defaults the first time and re-read whenever
 * it changes (no rebuild to add a spot):
 * <ul>
 *   <li>{@code spots}: keyword → where (a wiki zone name, or exact island + x y z)</li>
 *   <li>{@code blocks}: keyword → block ids to collect for it</li>
 *   <li>{@code mobs}: keyword → the mob name the fighter should go for</li>
 *   <li>{@code steps}: objective text (lower case, start of it) → what to do instead ("talk NPC", "goto ZONE",
 *       "collect ITEM", "fight MOB", "skip")</li>
 *   <li>{@code protect}: item names auto sell must never sell while quests run</li>
 *   <li>{@code skip}: objectives to skip</li>
 *   <li>{@code maxSpend}: most coins one quest step may spend buying things (0: never buy)</li>
 * </ul>
 */
public final class QuestData {
    public static final class Spot {
        public String zone;
        public String island;
        public Double x;
        public Double y;
        public Double z;

        static Spot zone(String z) {
            Spot s = new Spot();
            s.zone = z;
            return s;
        }
    }

    public Map<String, Spot> spots = new LinkedHashMap<>();
    public Map<String, List<String>> blocks = new LinkedHashMap<>();
    public Map<String, String> mobs = new LinkedHashMap<>();
    public Map<String, String> steps = new LinkedHashMap<>();
    public List<String> protect = new ArrayList<>();
    public List<String> skip = new ArrayList<>();
    public long maxSpend = 0L;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static QuestData data;
    private static long readAt;
    private static long modified;

    private QuestData() {
    }

    static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("ryclient").resolve("quests.json");
    }

    /** The data, re-read at most every 5 s when the file changed. */
    public static QuestData get() {
        long now = System.currentTimeMillis();
        if (data != null && now - readAt < 5000L) {
            return data;
        }
        readAt = now;
        Path f = file();
        try {
            if (!Files.exists(f)) {
                data = defaults();
                Files.createDirectories(f.getParent());
                try (Writer w = Files.newBufferedWriter(f, StandardCharsets.UTF_8)) {
                    GSON.toJson(data, w);
                }
                modified = Files.getLastModifiedTime(f).toMillis();
            } else {
                long m = Files.getLastModifiedTime(f).toMillis();
                if (data == null || m != modified) {
                    try (Reader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
                        QuestData d = GSON.fromJson(r, QuestData.class);
                        data = d == null ? defaults() : d.fill();
                    }
                    modified = m;
                }
            }
        } catch (Exception e) {
            Log.log("quest", "quests.json: %s", e.toString());
            if (data == null) {
                data = defaults();
            }
        }
        return data;
    }

    private QuestData fill() {
        QuestData d = defaults();
        if (spots == null) spots = d.spots;
        if (blocks == null) blocks = d.blocks;
        if (mobs == null) mobs = d.mobs;
        if (steps == null) steps = d.steps;
        if (protect == null) protect = d.protect;
        if (skip == null) skip = d.skip;
        return this;
    }

    /** First keyword of the map found in the text (longest keyword first, so "dark oak" beats "oak"). */
    static <T> Map.Entry<String, T> match(Map<String, T> map, String text) {
        String low = text.toLowerCase(Locale.ROOT);
        Map.Entry<String, T> best = null;
        for (Map.Entry<String, T> e : map.entrySet()) {
            if (low.contains(e.getKey().toLowerCase(Locale.ROOT)) && (best == null || e.getKey().length() > best.getKey().length())) {
                best = e;
            }
        }
        return best;
    }

    public static boolean protectedItem(String name) {
        if (!QuestRunner.running()) {
            return false;
        }
        String low = name.toLowerCase(Locale.ROOT);
        for (String p : get().protect) {
            if (!p.isBlank() && low.contains(p.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return QuestRunner.wantedItem(low);
    }

    private static void spot(QuestData d, String zone, String... keys) {
        for (String k : keys) {
            d.spots.put(k, Spot.zone(zone));
        }
    }

    private static void blocks(QuestData d, String key, String... ids) {
        List<String> l = new ArrayList<>();
        for (String id : ids) {
            l.add(id.contains(":") ? id : "minecraft:" + id);
        }
        d.blocks.put(key, l);
    }

    static QuestData defaults() {
        QuestData d = new QuestData();
        spot(d, "Graveyard", "zombie", "crypt ghoul", "rotten flesh");
        spot(d, "Ruins", "wolf", "wolves", "bone");
        spot(d, "Spider's Den", "spider", "silverfish", "string", "spider eye", "slime");
        spot(d, "The End", "enderm", "end stone", "ender pearl");
        spot(d, "Dragon's Nest", "zealot");
        spot(d, "Crimson Isle", "blaze", "magma cube", "nether wart", "glowstone", "quartz");
        spot(d, "The Barn", "pig", "cow", "chicken", "sheep", "wheat", "carrot", "potato", "pumpkin", "melon", "leather", "pork", "beef", "mutton", "feather");
        spot(d, "Mushroom Desert", "rabbit", "sugar cane", "cactus", "mushroom", "cocoa", "sand");
        spot(d, "Coal Mine", "coal", "cobblestone");
        spot(d, "Gold Mine", "iron", "gold");
        spot(d, "Lapis Quarry", "lapis");
        spot(d, "Pigmen's Den", "redstone");
        spot(d, "Slimehill", "emerald");
        spot(d, "Diamond Reserve", "diamond");
        spot(d, "Obsidian Sanctuary", "obsidian");
        spot(d, "Dwarven Mines", "mithril");
        spot(d, "Crystal Hollows", "gemstone");
        spot(d, "Glacite Tunnels", "glacite");
        spot(d, "Forest", "oak", "log", "wood");
        spot(d, "Birch Park", "birch");
        spot(d, "Spruce Woods", "spruce");
        spot(d, "Dark Thicket", "dark oak");
        spot(d, "Savanna Woodland", "acacia");
        spot(d, "Jungle Island", "jungle");
        spot(d, "Gravel Pit", "gravel", "flint");

        blocks(d, "coal", "coal_ore");
        blocks(d, "cobblestone", "stone", "cobblestone");
        blocks(d, "stone", "stone");
        blocks(d, "iron", "iron_ore");
        blocks(d, "gold", "gold_ore");
        blocks(d, "lapis", "lapis_ore");
        blocks(d, "redstone", "redstone_ore");
        blocks(d, "emerald", "emerald_ore");
        blocks(d, "diamond", "diamond_ore", "diamond_block");
        blocks(d, "obsidian", "obsidian");
        blocks(d, "end stone", "end_stone");
        blocks(d, "glowstone", "glowstone");
        blocks(d, "quartz", "nether_quartz_ore");
        blocks(d, "sand", "sand");
        blocks(d, "gravel", "gravel");
        blocks(d, "flint", "gravel");
        blocks(d, "ice", "ice", "packed_ice");
        blocks(d, "clay", "clay");
        blocks(d, "netherrack", "netherrack");
        blocks(d, "oak", "oak_log");
        blocks(d, "dark oak", "dark_oak_log");
        blocks(d, "birch", "birch_log");
        blocks(d, "spruce", "spruce_log");
        blocks(d, "acacia", "acacia_log");
        blocks(d, "jungle", "jungle_log");
        blocks(d, "log", "oak_log", "birch_log", "spruce_log", "dark_oak_log", "acacia_log", "jungle_log");
        blocks(d, "wheat", "wheat");
        blocks(d, "carrot", "carrots");
        blocks(d, "potato", "potatoes");
        blocks(d, "pumpkin", "pumpkin");
        blocks(d, "melon", "melon");
        blocks(d, "sugar cane", "sugar_cane");
        blocks(d, "cactus", "cactus");
        blocks(d, "cocoa", "cocoa");
        blocks(d, "nether wart", "nether_wart");
        blocks(d, "red mushroom", "red_mushroom", "red_mushroom_block");
        blocks(d, "brown mushroom", "brown_mushroom", "brown_mushroom_block");
        blocks(d, "mushroom", "red_mushroom", "brown_mushroom");
        blocks(d, "dandelion", "dandelion");
        blocks(d, "poppy", "poppy");
        blocks(d, "rose", "rose_bush", "poppy");
        blocks(d, "flower", "dandelion", "poppy", "blue_orchid", "allium", "azure_bluet", "oxeye_daisy", "cornflower", "lily_of_the_valley");
        blocks(d, "lily pad", "lily_pad");
        blocks(d, "seeds", "wheat", "short_grass", "tall_grass");
        blocks(d, "leaves", "oak_leaves", "birch_leaves", "spruce_leaves");
        blocks(d, "snow", "snow_block", "snow");
        blocks(d, "mycelium", "mycelium");
        blocks(d, "red sand", "red_sand");

        d.mobs.put("zombie villager", "Zombie Villager");
        d.mobs.put("zombie", "Zombie");
        d.mobs.put("crypt ghoul", "Crypt Ghoul");
        d.mobs.put("wolf", "Wolf");
        d.mobs.put("wolves", "Wolf");
        d.mobs.put("spider", "Spider");
        d.mobs.put("silverfish", "Silverfish");
        d.mobs.put("enderm", "Enderman");
        d.mobs.put("zealot", "Zealot");
        d.mobs.put("blaze", "Blaze");
        d.mobs.put("magma cube", "Magma Cube");
        d.mobs.put("slime", "Slime");
        d.mobs.put("skeleton", "Skeleton");
        d.mobs.put("creeper", "Creeper");
        d.mobs.put("pig", "Pig");
        d.mobs.put("cow", "Cow");
        d.mobs.put("chicken", "Chicken");
        d.mobs.put("sheep", "Sheep");
        d.mobs.put("rabbit", "Rabbit");
        d.mobs.put("rotten flesh", "Zombie");
        d.mobs.put("bone", "Skeleton");
        d.mobs.put("string", "Spider");
        d.mobs.put("spider eye", "Spider");
        d.mobs.put("gunpowder", "Creeper");
        d.mobs.put("leather", "Cow");
        d.mobs.put("beef", "Cow");
        d.mobs.put("pork", "Pig");
        d.mobs.put("feather", "Chicken");
        d.mobs.put("mutton", "Sheep");
        d.mobs.put("ender pearl", "Enderman");
        d.mobs.put("blaze rod", "Blaze");
        d.mobs.put("magma cream", "Magma Cube");
        d.mobs.put("slimeball", "Slime");
        return d;
    }
}
