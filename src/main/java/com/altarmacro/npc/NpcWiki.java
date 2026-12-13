package com.altarmacro.npc;

import com.altarmacro.altar.calc.*;
import com.altarmacro.altar.macro.*;
import com.altarmacro.bazaar.craft.*;
import com.altarmacro.bazaar.data.*;
import com.altarmacro.bazaar.finder.*;
import com.altarmacro.bazaar.flipper.*;
import com.altarmacro.combat.*;
import com.altarmacro.core.*;
import com.altarmacro.core.inventory.*;
import com.altarmacro.core.travel.*;
import com.altarmacro.dungeons.*;
import com.altarmacro.foraging.*;
import com.altarmacro.gui.*;
import com.altarmacro.gui.altar.*;
import com.altarmacro.gui.bazaar.*;
import com.altarmacro.gui.dungeons.*;
import com.altarmacro.gui.keys.*;
import com.altarmacro.gui.misc.*;
import com.altarmacro.gui.npc.*;
import com.altarmacro.gui.recorder.*;
import com.altarmacro.gui.rift.*;
import com.altarmacro.gui.scheduler.*;
import com.altarmacro.gui.skills.*;
import com.altarmacro.hunting.*;
import com.altarmacro.keys.*;
import com.altarmacro.mining.*;
import com.altarmacro.misc.*;
import com.altarmacro.recorder.*;
import com.altarmacro.scheduler.*;
import com.altarmacro.*;


import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class NpcWiki {
    private static final int FORMAT = 1;
    private static final String API = "https://hypixelskyblock.minecraft.wiki/api.php";
    private static final long WEEK = 604800000L;
    private static final Gson GSON = new Gson();
    private static volatile List<NpcWiki.Place> places = List.of();
    private static volatile long loadedAt;
    private static volatile long failedAt;
    private static volatile boolean loading;
    private static volatile boolean readDisk;
    private static volatile String error;
    private static List<NpcWiki.Place> zonesOf;
    private static Map<String, String> zoneMap = Map.of();
    private static final Map<String, String> PARENT = Map.of(
        "the mint", "Golemforge", "dragontail blacksmith", "Dragontail", "arachne's burrow", "Spider's Den", "blazing fortress", "Crimson Isle"
    );
    private static final Pattern COMMENT = Pattern.compile("<!--.*?-->", 32);
    private static final Pattern LINK = Pattern.compile("\\[\\[([^|\\]#]+)");
    private static final Pattern ZONE = Pattern.compile("\\{\\{zone\\|([^|}]+)", 2);
    private static final Pattern TEMPLATE = Pattern.compile("\\{\\{[^{}|]*(?:\\|([^{}|]*))?[^{}]*}}");

    private NpcWiki() {
    }

    public static List<NpcWiki.Place> places() {
        return places;
    }

    public static boolean loading() {
        return loading;
    }

    public static String error() {
        return error;
    }

    public static void load(Path var0, boolean var1) {
        synchronized (NpcWiki.class) {
            if (loading) {
                return;
            }

            long var3 = System.currentTimeMillis();
            if (!var1 && readDisk && (var3 - loadedAt < 604800000L || var3 - failedAt < 60000L)) {
                return;
            }

            loading = true;
        }

        Thread.ofVirtual().name("hearth-npc-wiki").start(() -> {
            try {
                if (!readDisk) {
                    read(var0);
                    readDisk = true;
                }

                if (var1 || System.currentTimeMillis() - loadedAt >= 604800000L) {
                    List var2 = download();
                    if (var2.size() < 100) {
                        throw new IOException("the wiki only returned " + var2.size() + " NPCs");
                    }

                    places = var2;
                    loadedAt = System.currentTimeMillis();
                    error = null;
                    Files.createDirectories(var0.getParent());
                    Files.writeString(var0, GSON.toJson(new NpcWiki.Saved(1, loadedAt, var2)), StandardCharsets.UTF_8);
                    return;
                }
            } catch (Exception var61) {
                failedAt = System.currentTimeMillis();
                error = var61.getMessage() == null ? var61.getClass().getSimpleName() : var61.getMessage();
                return;
            } finally {
                loading = false;
            }
        });
    }

    private static void read(Path var0) {
        try {
            if (Files.notExists(var0)) {
                return;
            }

            NpcWiki.Saved var1 = (NpcWiki.Saved)GSON.fromJson(Files.readString(var0, StandardCharsets.UTF_8), NpcWiki.Saved.class);
            if (var1 == null || var1.format != 1 || var1.places == null) {
                return;
            }

            places = List.copyOf(var1.places);
            loadedAt = var1.at;
        } catch (Exception var21) {
            error = "couldn't read the saved list";
        }
    }

    public static List<NpcWiki.Place> search(String var0) {
        String var1 = var0.toLowerCase(Locale.ROOT).trim();
        List<NpcWiki.Place> var2 = places;
        if (var1.isEmpty()) {
            return var2;
        } else {
            ArrayList<NpcWiki.Place> var3 = new ArrayList<>();

            for (NpcWiki.Place var5 : var2) {
                if (rank(var5, var1) < 9) {
                    var3.add(var5);
                }
            }

            var3.sort(Comparator.comparingInt(var1xx -> rank(var1xx, var1)));
            return var3;
        }
    }

    private static int rank(NpcWiki.Place var0, String var1) {
        String var2 = var0.name.toLowerCase(Locale.ROOT);
        if (var2.equals(var1)) {
            return 0;
        } else if (var2.startsWith(var1)) {
            return 1;
        } else if (var2.contains(var1)) {
            return 2;
        } else if (var0.quests.toLowerCase(Locale.ROOT).contains(var1)) {
            return 3;
        } else if (var0.zone.toLowerCase(Locale.ROOT).contains(var1)) {
            return 4;
        } else {
            return var0.island.toLowerCase(Locale.ROOT).contains(var1) ? 5 : 9;
        }
    }

    public static boolean sameIsland(String var0, String var1) {
        String var2 = core(var0);
        String var3 = core(var1);
        if (var2.equals(var3)) {
            return true;
        } else {
            String var4 = zoneIsland().get(var2);
            return var4 != null && core(var4).equals(var3);
        }
    }

    public static Map<String, String> zoneIsland() {
        List<NpcWiki.Place> var0 = places;
        if (var0 != zonesOf) {
            HashMap var1 = new HashMap();

            for (NpcWiki.Place var3 : var0) {
                if (!var3.zone.isEmpty() && !var3.island.isEmpty()) {
                    var1.putIfAbsent(core(var3.zone), var3.island);
                }
            }

            zoneMap = var1;
            zonesOf = var0;
        }

        return zoneMap;
    }

    private static String core(String var0) {
        var0 = var0.toLowerCase(Locale.ROOT).replaceAll("\\b(the|island|dimension)\\b", " ").replaceAll("[^a-z]+", " ").trim();

        return switch (var0) {
            case "barn", "mushroom desert" -> "farming islands";
            case "gold mine" -> "golemforge";
            default -> var0;
        };
    }

    public static List<NpcWiki.Place> download() throws IOException, InterruptedException {
        List var2;
        try (HttpClient var0 = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10L)).build()) {
            Map var1 = pages(var0, "Template:Infobox/Location");
            var2 = parse(pages(var0, "Template:Infobox/Character"), var1);
        }

        return var2;
    }

    private static Map<String, String> pages(HttpClient var0, String var1) throws IOException, InterruptedException {
        LinkedHashMap var2 = new LinkedHashMap();
        Object var3 = Map.of();

        for (int var4 = 0; var4 < 60; var4++) {
            LinkedHashMap<String, String> var5 = new LinkedHashMap<>(
                Map.of(
                    "action",
                    "query",
                    "format",
                    "json",
                    "formatversion",
                    "2",
                    "generator",
                    "embeddedin",
                    "geititle",
                    var1,
                    "geinamespace",
                    "0",
                    "geilimit",
                    "50",
                    "prop",
                    "revisions",
                    "rvprop",
                    "content"
                )
            );
            var5.put("rvslots", "main");
            var5.put("rvsection", "0");
            var5.putAll((Map<? extends String, ? extends String>)var3);
            StringBuilder var6 = new StringBuilder("https://hypixelskyblock.minecraft.wiki/api.php").append('?');
            var5.forEach(
                (var1x, var2x) -> var6.append(URLEncoder.encode(var1x, StandardCharsets.UTF_8))
                    .append('=')
                    .append(URLEncoder.encode(var2x, StandardCharsets.UTF_8))
                    .append('&')
            );
            HttpResponse var7 = var0.send(
                HttpRequest.newBuilder(URI.create(var6.toString())).timeout(Duration.ofSeconds(30L)).header("User-Agent", "Hearth-mod/2.0").build(),
                BodyHandlers.ofString()
            );
            if (var7.statusCode() != 200) {
                throw new IOException("the wiki answered " + var7.statusCode());
            }

            JsonObject var8 = JsonParser.parseString((String)var7.body()).getAsJsonObject();
            if (var8.has("error")) {
                throw new IOException("the wiki refused the request");
            }

            if (var8.has("query")) {
                JsonArray var9 = var8.getAsJsonObject("query").getAsJsonArray("pages");
                if (var9 != null) {
                    for (JsonElement var11 : var9) {
                        JsonObject var12 = var11.getAsJsonObject();
                        if (var12.has("revisions")) {
                            var2.put(
                                var12.get("title").getAsString(),
                                var12.getAsJsonArray("revisions")
                                    .get(0)
                                    .getAsJsonObject()
                                    .getAsJsonObject("slots")
                                    .getAsJsonObject("main")
                                    .get("content")
                                    .getAsString()
                            );
                        }
                    }
                }
            }

            if (!var8.has("continue")) {
                return var2;
            }

            HashMap var13 = new HashMap();
            var8.getAsJsonObject("continue").entrySet().forEach(var1x -> var13.put((String)var1x.getKey(), ((JsonElement)var1x.getValue()).getAsString()));
            var3 = var13;
            Thread.sleep(250L);
        }

        throw new IOException("the wiki's list didn't end");
    }

    public static List<NpcWiki.Place> parse(Map<String, String> var0, Map<String, String> var1) {
        HashMap var2 = new HashMap();
        HashMap<String, String> var3 = new HashMap<>();
        var1.forEach((var2xx, var3xx) -> {
            String var4x = var2xx.toLowerCase(Locale.ROOT);
            var3.put(var4x, var2xx);
            String var5 = link(box(var3xx, "Infobox/Location").getOrDefault("location", ""));
            if (!var5.isEmpty()) {
                var2.put(var4x, var5);
            }
        });
        PARENT.forEach(var2::putIfAbsent);
        ArrayList var4 = new ArrayList();
        var0.forEach(
            (var3xx, var4xx) -> {
                if (!var4xx.toLowerCase(Locale.ROOT).contains("{{historical")) {
                    Map<String, String> var5 = box(var4xx, "Infobox/Character");
                    String var6 = plain(var5.getOrDefault("quests", ""));

                    for (int var7 = 1; var7 <= 30; var7++) {
                        String var8 = var7 == 1 ? "" : String.valueOf(var7);
                        Double var9 = num(var5.get("x" + var8));
                        Double var10 = num(var5.get("y" + var8));
                        Double var11 = num(var5.get("z" + var8));
                        if (var9 != null && var10 != null && var11 != null) {
                            String var12 = link(var5.getOrDefault("location" + var8, var5.getOrDefault("location", "")));
                            String var13 = plain(var5.getOrDefault("location_page_description" + var8, var5.getOrDefault("location_page_description", "")));
                            var4.add(
                                new NpcWiki.Place(
                                    var3xx, var3.getOrDefault(var12.toLowerCase(Locale.ROOT), var12), top(var12, var2, var3), var9, var10, var11, var6, var13
                                )
                            );
                        }
                    }
                }
            }
        );
        var4.sort(Comparator.comparing(NpcWiki.Place::name, String.CASE_INSENSITIVE_ORDER));
        return List.copyOf(var4);
    }

    private static String top(String var0, Map<String, String> var1, Map<String, String> var2) {
        HashSet var3 = new HashSet();
        String var4 = var0;

        while (var3.add(var4.toLowerCase(Locale.ROOT)) && var1.containsKey(var4.toLowerCase(Locale.ROOT))) {
            var4 = var1.get(var4.toLowerCase(Locale.ROOT));
        }

        return var2.getOrDefault(var4.toLowerCase(Locale.ROOT), var4);
    }

    static Map<String, String> box(String var0, String var1) {
        HashMap var2 = new HashMap();
        var0 = COMMENT.matcher(var0).replaceAll("");
        Matcher var3 = Pattern.compile("\\{\\{\\s*" + var1 + "\\s*(?=[|}])", 2).matcher(var0);
        if (!var3.find()) {
            return var2;
        } else {
            int var4 = 0;
            int var5 = 0;
            StringBuilder var6 = new StringBuilder();

            for (int var7 = var3.end(); var7 < var0.length(); var7++) {
                if (var0.startsWith("{{", var7)) {
                    var4++;
                    var6.append("{{");
                    var7++;
                } else if (var0.startsWith("}}", var7)) {
                    if (var4-- == 0) {
                        break;
                    }

                    var6.append("}}");
                    var7++;
                } else if (var0.startsWith("[[", var7)) {
                    var5++;
                    var6.append("[[");
                    var7++;
                } else if (var0.startsWith("]]", var7)) {
                    var5 = Math.max(0, var5 - 1);
                    var6.append("]]");
                    var7++;
                } else if (var0.charAt(var7) == '|' && var4 == 0 && var5 == 0) {
                    put(var2, var6);
                    var6.setLength(0);
                } else {
                    var6.append(var0.charAt(var7));
                }
            }

            put(var2, var6);
            return var2;
        }
    }

    private static void put(Map<String, String> var0, CharSequence var1) {
        String var2 = var1.toString();
        int var3 = var2.indexOf(61);
        if (var3 > 0) {
            var0.put(var2.substring(0, var3).trim().toLowerCase(Locale.ROOT), var2.substring(var3 + 1).trim());
        }
    }

    private static Double num(String var0) {
        return var0 != null && var0.matches("-?\\d{1,5}(\\.\\d+)?") ? Double.parseDouble(var0) : null;
    }

    private static String link(String var0) {
        Matcher var1 = LINK.matcher(var0);
        if (var1.find()) {
            return var1.group(1).trim();
        } else {
            var1 = ZONE.matcher(var0);
            return var1.find() ? var1.group(1).trim() : var0.split("<|,|\n")[0].replaceAll("[\\[\\]{}*]", "").trim();
        }
    }

    static String plain(String var0) {
        for (int var1 = 0; var1 < 5 && var0.contains("{{"); var1++) {
            var0 = TEMPLATE.matcher(var0).replaceAll(var0x -> Matcher.quoteReplacement(var0x.group(1) == null ? "" : var0x.group(1)));
        }

        return var0.replaceAll("\\[\\[(?:[^|\\]]*\\|)?([^\\]]*)]]", "$1")
            .replaceAll("(?i)<br\\s*/?>", ", ")
            .replaceAll("<[^>]*>", "")
            .replace("'''", "")
            .replace("''", "")
            .replaceAll("(?m)^\\*\\s*", "")
            .replaceAll("\\s*\\n\\s*", ", ")
            .replaceAll("\\s+", " ")
            .trim();
    }

    public record Place(String name, String zone, String island, double x, double y, double z, String quests, String about) {
    }

    private record Saved(int format, long at, List<NpcWiki.Place> places) {
    }
}
