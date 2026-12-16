package com.ryclient.gui.render;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Arc2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import org.joml.Matrix3x2fStack;

/**
 * RyClient's icons: Lucide (https://lucide.dev, ISC licence, see licenses/LUCIDE-LICENSE.txt), 24x24 stroked paths.
 * Each icon is rasterized at the exact physical pixel size it is drawn at, so it stays sharp at any GUI scale.
 */
public final class Icons {
    private static final Map<String, String> PATHS = new HashMap<>();
    private static final Map<String, UiAtlas.Sprite> CACHE = new HashMap<>();

    static {
        PATHS.put("sword", "M0 0m11 19-6-6M0 0m5 21-2-2M0 0m8 16-4 4M9.5 17.5 20.414 6.586A2 2 0 0 0 21 5.172V3h-2.172a2 2 0 0 0-1.414.586L6.5 14.5");
        PATHS.put("door", "M10 21H2M10 3H7a2 2 0 0 0-2 2v16M14 12h.01M19 21V5a2 2 0 0 0-1.675-1.974l-6.163-1.013A1 1 0 0 0 10 3v18a1 1 0 0 0 1.124.992zM22 21h-3");
        PATHS.put("pick", "M0 0m14 13-8.381 8.38a1 1 0 0 1-3.001-3L11 9.999M15.973 4.027A13 13 0 0 0 5.902 2.373c-1.398.342-1.092 2.158.277 2.601a19.9 19.9 0 0 1 5.822 3.024M16.001 11.999a19.9 19.9 0 0 1 3.024 5.824c.444 1.369 2.26 1.676 2.603.278A13 13 0 0 0 20 8.069M18.352 3.352a1.205 1.205 0 0 0-1.704 0l-5.296 5.296a1.205 1.205 0 0 0 0 1.704l2.296 2.296a1.205 1.205 0 0 0 1.704 0l5.296-5.296a1.205 1.205 0 0 0 0-1.704z");
        PATHS.put("clip", "M9 2h6a1 1 0 0 1 1 1v2a1 1 0 0 1 -1 1h-6a1 1 0 0 1 -1 -1v-2a1 1 0 0 1 1 -1zM16 4h2a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2h2M12 11h4M12 16h4M8 11h.01M8 16h.01");
        PATHS.put("bolt", "M15.914 4a1.5 1.5 0 0 0-2.474-1.561l-9 9A1.5 1.5 0 0 0 5.5 14h4.002a.5.5 0 0 1 .471.666L8.086 20a1.5 1.5 0 0 0 2.475 1.56l9-9A1.5 1.5 0 0 0 18.5 10h-3.997a.5.5 0 0 1-.472-.667z");
        PATHS.put("fish", "M6.5 12c.94-3.46 4.94-6 8.5-6s6.06 2.54 7 6c-.94 3.47-3.44 6-7 6s-7.56-2.53-8.5-6M18 12v.5M16 17.93a9.77 9.77 0 0 1 0-11.86M7 10.67C7 8 5.58 5.97 2.73 5.5c-1 1.5-1 5 .23 6.5-1.24 1.5-1.24 5-.23 6.5C5.58 18.03 7 16 7 13.33M10.46 7.26C10.2 5.88 9.17 4.24 8 3h5.8a2 2 0 0 1 1.98 1.67l.23 1.4M0 0m16.01 17.93-.23 1.4A2 2 0 0 1 13.8 21H9.5a5.96 5.96 0 0 0 1.49-3.98");
        PATHS.put("tree", "M0 0m17 14 3 3.3a1 1 0 0 1-.7 1.7H4.7a1 1 0 0 1-.7-1.7L7 14h-.3a1 1 0 0 1-.7-1.7L9 9h-.2A1 1 0 0 1 8 7.3L12 3l4 4.3a1 1 0 0 1-.8 1.7H15l3 3.3a1 1 0 0 1-.7 1.7zM12 22v-3");
        PATHS.put("target", "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0zM6 12a6 6 0 1 0 12 0a6 6 0 1 0 -12 0zM10 12a2 2 0 1 0 4 0a2 2 0 1 0 -4 0z");
        PATHS.put("sun", "M8 12a4 4 0 1 0 8 0a4 4 0 1 0 -8 0zM12 2v2M12 20v2M0 0m4.93 4.93 1.41 1.41M0 0m17.66 17.66 1.41 1.41M2 12h2M20 12h2M0 0m6.34 17.66-1.41 1.41M0 0m19.07 4.93-1.41 1.41");
        PATHS.put("layers", "M12.83 2.18a2 2 0 0 0-1.66 0L2.6 6.08a1 1 0 0 0 0 1.83l8.58 3.91a2 2 0 0 0 1.66 0l8.58-3.9a1 1 0 0 0 0-1.83zM2 12a1 1 0 0 0 .58.91l8.6 3.91a2 2 0 0 0 1.65 0l8.58-3.9A1 1 0 0 0 22 12M2 17a1 1 0 0 0 .58.91l8.6 3.91a2 2 0 0 0 1.65 0l8.58-3.9A1 1 0 0 0 22 17");
        PATHS.put("scan", "M3 7V5a2 2 0 0 1 2-2h2M17 3h2a2 2 0 0 1 2 2v2M21 17v2a2 2 0 0 1-2 2h-2M7 21H5a2 2 0 0 1-2-2v-2");
        PATHS.put("swap", "M8 3 4 7l4 4M4 7h16M0 0m16 21 4-4-4-4M20 17H4");
        PATHS.put("flame", "M12 3q1 4 4 6.5t3 5.5a1 1 0 0 1-14 0 5 5 0 0 1 1-3 1 1 0 0 0 5 0c0-2-1.5-3-1.5-5q0-2 2.5-4");
        PATHS.put("trend", "M16 7h6v6M0 0m22 7-8.5 8.5-5-5L2 17");
        PATHS.put("grid", "M15 21v-5a1 1 0 0 0-1-1h-4a1 1 0 0 0-1 1v5M17.774 10.31a1.12 1.12 0 0 0-1.549 0 2.5 2.5 0 0 1-3.451 0 1.12 1.12 0 0 0-1.548 0 2.5 2.5 0 0 1-3.452 0 1.12 1.12 0 0 0-1.549 0 2.5 2.5 0 0 1-3.77-3.248l2.889-4.184A2 2 0 0 1 7 2h10a2 2 0 0 1 1.653.873l2.895 4.192a2.5 2.5 0 0 1-3.774 3.244M4 10.95V19a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-8.05");
        PATHS.put("key", "M2.586 17.414A2 2 0 0 0 2 18.828V21a1 1 0 0 0 1 1h3a1 1 0 0 0 1-1v-1a1 1 0 0 1 1-1h1a1 1 0 0 0 1-1v-1a1 1 0 0 1 1-1h.172a2 2 0 0 0 1.414-.586l.814-.814a6.5 6.5 0 1 0-4-4zM16 7.5a0.5 0.5 0 1 0 1 0a0.5 0.5 0 1 0 -1 0z");
        PATHS.put("rec", "M11 12a1 1 0 1 0 2 0a1 1 0 1 0 -2 0zM2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z");
        PATHS.put("clock", "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0zM12 6v6l4 2");
        PATHS.put("pin", "M20 10c0 4.993-5.539 10.193-7.399 11.799a1 1 0 0 1-1.202 0C9.539 20.193 4 14.993 4 10a8 8 0 0 1 16 0M9 10a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z");
        PATHS.put("tag", "M12.586 2.586A2 2 0 0 0 11.172 2H4a2 2 0 0 0-2 2v7.172a2 2 0 0 0 .586 1.414l8.704 8.704a2.426 2.426 0 0 0 3.42 0l6.58-6.58a2.426 2.426 0 0 0 0-3.42zM7 7.5a0.5 0.5 0 1 0 1 0a0.5 0.5 0 1 0 -1 0z");
        PATHS.put("eyeOff", "M10.733 5.076a10.744 10.744 0 0 1 11.205 6.575 1 1 0 0 1 0 .696 10.8 10.8 0 0 1-1.444 2.49M14.084 14.158a3 3 0 0 1-4.242-4.242M17.479 17.499a10.75 10.75 0 0 1-15.417-5.151 1 1 0 0 1 0-.696 10.75 10.75 0 0 1 4.446-5.143M0 0m2 2 20 20");
        PATHS.put("home", "M15 21v-8a1 1 0 0 0-1-1h-4a1 1 0 0 0-1 1v8M3 10a2 2 0 0 1 .709-1.528l7-6a2 2 0 0 1 2.582 0l7 6A2 2 0 0 1 21 10v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z");
        PATHS.put("eye", "M2.062 12.348a1 1 0 0 1 0-.696 10.75 10.75 0 0 1 19.876 0 1 1 0 0 1 0 .696 10.75 10.75 0 0 1-19.876 0M9 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z");
        PATHS.put("coin", "M13.744 17.736a6 6 0 1 1-7.48-7.48M15 6h1v4M0 0m6.134 14.768.866-.5 2 3.464M10 8a6 6 0 1 0 12 0a6 6 0 1 0 -12 0z");
        PATHS.put("wrench", "M14.7 6.3a1 1 0 0 0 0 1.4l1.6 1.6a1 1 0 0 0 1.4 0l3.106-3.105c.32-.322.863-.22.983.218a6 6 0 0 1-8.259 7.057l-7.91 7.91a1 1 0 0 1-2.999-3l7.91-7.91a6 6 0 0 1 7.057-8.259c.438.12.54.662.219.984z");
        PATHS.put("chat", "M22 17a2 2 0 0 1-2 2H6.828a2 2 0 0 0-1.414.586l-2.202 2.202A.71.71 0 0 1 2 21.286V5a2 2 0 0 1 2-2h16a2 2 0 0 1 2 2z");
        PATHS.put("spark", "M11.017 2.814a1 1 0 0 1 1.966 0l1.051 5.558a2 2 0 0 0 1.594 1.594l5.558 1.051a1 1 0 0 1 0 1.966l-5.558 1.051a2 2 0 0 0-1.594 1.594l-1.051 5.558a1 1 0 0 1-1.966 0l-1.051-5.558a2 2 0 0 0-1.594-1.594l-5.558-1.051a1 1 0 0 1 0-1.966l5.558-1.051a2 2 0 0 0 1.594-1.594zM20 2v4M22 4h-4M2 20a2 2 0 1 0 4 0a2 2 0 1 0 -4 0z");
        PATHS.put("shield", "M20 13c0 5-3.5 7.5-7.66 8.95a1 1 0 0 1-.67-.01C7.5 20.5 4 18 4 13V6a1 1 0 0 1 1-1c2 0 4.5-1.2 6.24-2.72a1.17 1.17 0 0 1 1.52 0C14.51 3.81 17 5 19 5a1 1 0 0 1 1 1z");
        PATHS.put("rotate", "M21 12a9 9 0 1 1-9-9c2.52 0 4.93 1 6.74 2.74L21 8M21 3v5h-5");
        PATHS.put("gear", "M9.671 4.136a2.34 2.34 0 0 1 4.659 0 2.34 2.34 0 0 0 3.319 1.915 2.34 2.34 0 0 1 2.33 4.033 2.34 2.34 0 0 0 0 3.831 2.34 2.34 0 0 1-2.33 4.033 2.34 2.34 0 0 0-3.319 1.915 2.34 2.34 0 0 1-4.659 0 2.34 2.34 0 0 0-3.32-1.915 2.34 2.34 0 0 1-2.33-4.033 2.34 2.34 0 0 0 0-3.831A2.34 2.34 0 0 1 6.35 6.051a2.34 2.34 0 0 0 3.319-1.915M9 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z");
        PATHS.put("box", "M21 8a2 2 0 0 0-1-1.73l-7-4a2 2 0 0 0-2 0l-7 4A2 2 0 0 0 3 8v8a2 2 0 0 0 1 1.73l7 4a2 2 0 0 0 2 0l7-4A2 2 0 0 0 21 16ZM0 0m3.3 7 8.7 5 8.7-5M12 22V12");
        PATHS.put("chart", "M3 3v16a2 2 0 0 0 2 2h16M18 17V9M13 17V5M8 17v-3");
        PATHS.put("search", "M0 0m21 21-4.34-4.34M3 11a8 8 0 1 0 16 0a8 8 0 1 0 -16 0z");
        PATHS.put("close", "M18 6 6 18M0 0m6 6 12 12");
        PATHS.put("back", "M0 0m15 18-6-6 6-6");
        PATHS.put("plus", "M5 12h14M12 5v14");
        PATHS.put("check", "M20 6 9 17l-5-5");
        // symbols the UI fonts lack (see UiText.SYMBOLS); names ending in "Fill" are filled, not outlined
        PATHS.put("dotFill", "M7 12a5 5 0 1 0 10 0a5 5 0 1 0 -10 0z");
        PATHS.put("squareFill", "M6.5 6.5h11v11h-11z");
        PATHS.put("starFill", "M11.525 2.295a.53.53 0 0 1 .95 0l2.31 4.679a2.123 2.123 0 0 0 1.595 1.16l5.166.756a.53.53 0 0 1 .294.904l-3.736 3.638a2.123 2.123 0 0 0-.611 1.878l.882 5.14a.53.53 0 0 1-.771.56l-4.618-2.428a2.122 2.122 0 0 0-1.973 0L6.396 21.01a.53.53 0 0 1-.77-.56l.881-5.139a2.122 2.122 0 0 0-.611-1.879L2.16 9.795a.53.53 0 0 1 .294-.906l5.165-.755a2.122 2.122 0 0 0 1.597-1.16z");
        PATHS.put("warn", "M0 0m21.73 18-8-14a2 2 0 0 0-3.48 0l-8 14A2 2 0 0 0 4 21h16a2 2 0 0 0 1.73-3M12 9v4M12 17h.01");
        PATHS.put("chevronDown", "M0 0m6 9 6 6 6-6");
        PATHS.put("chevronUp", "M0 0m18 15-6-6-6 6");
        PATHS.put("chevronRight", "M0 0m9 18 6-6-6-6");
        PATHS.put("folder", "M20 20a2 2 0 0 0 2-2V8a2 2 0 0 0-2-2h-7.9a2 2 0 0 1-1.69-.9L9.6 3.9A2 2 0 0 0 7.93 3H4a2 2 0 0 0-2 2v13a2 2 0 0 0 2 2Z");
        PATHS.put("type", "M12 4v16M4 7V5a1 1 0 0 1 1-1h14a1 1 0 0 1 1 1v2M9 20h6");
        PATHS.put("gem", "M6 3h12l4 6-10 12L2 9zM2 9h20M12 21 8 9l4-6 4 6-4 12");
        PATHS.put("cube", "M21 8 12 3 3 8v8l9 5 9-5zM3 8l9 5 9-5M12 13v8");
        PATHS.put("hourglass", "M5 22h14M5 2h14M17 22v-4.17a2 2 0 0 0-.59-1.42L12 12l-4.41 4.41A2 2 0 0 0 7 17.83V22M7 2v4.17a2 2 0 0 0 .59 1.42L12 12l4.41-4.41A2 2 0 0 0 17 6.17V2");
        PATHS.put("crosshair", "M12 2v4M12 18v4M2 12h4M18 12h4M8 12a4 4 0 1 0 8 0a4 4 0 1 0-8 0");
        PATHS.put("volume", "M11 5 6 9H2v6h4l5 4zM15.5 8.5a5 5 0 0 1 0 7M19 5a10 10 0 0 1 0 14");
        PATHS.put("route", "M3 19a3 3 0 1 0 6 0a3 3 0 1 0-6 0M15 5a3 3 0 1 0 6 0a3 3 0 1 0-6 0M9 19h8.5a3.5 3.5 0 0 0 0-7h-11a3.5 3.5 0 0 1 0-7H15");
        PATHS.put("octagon", "M7.86 2h8.28L22 7.86v8.28L16.14 22H7.86L2 16.14V7.86zM8 12h8");
        PATHS.put("axe", "M14 12 4 22M15 3l6 6-3 3c-2 0-4-1-5-2s-2-3-2-5z");
        PATHS.put("skull", "M8 21h8M12 17v4M5 10a7 7 0 1 1 14 0c0 3-2 5-3 6H8c-1-1-3-3-3-6zM9 11h.01M15 11h.01");
        PATHS.put("bell", "M6 8a6 6 0 0 1 12 0c0 7 3 9 3 9H3s3-2 3-9M10.3 21a1.94 1.94 0 0 0 3.4 0");
        PATHS.put("arrow", "M5 12h14M13 6l6 6-6 6");
        PATHS.put("shovel", "M2 22l7-7M9 15l-2-2 7-7h4v4l-7 7z");
        PATHS.put("brain", "M12 5a3 3 0 0 0-6 1 3 3 0 0 0-2 5 3 3 0 0 0 2 5 3 3 0 0 0 6 2zM12 5a3 3 0 0 1 6 1 3 3 0 0 1 2 5 3 3 0 0 1-2 5 3 3 0 0 1-6 2z");
        PATHS.put("hand", "M18 11V6a2 2 0 0 0-4 0M14 10V4a2 2 0 0 0-4 0v2M10 10.5V6a2 2 0 0 0-4 0v8M18 8a2 2 0 1 1 4 0v6a8 8 0 0 1-8 8h-2c-2.8 0-4.5-.86-5.99-2.34l-3.6-3.6a2 2 0 0 1 2.83-2.82L7 15");
    }

    private Icons() {
    }

    public static boolean exists(String name) {
        return PATHS.containsKey(name);
    }

    /** Draws icon {@code name} in a size x size GUI-pixel box, tinted {@code color}. */
    /** An icon that fits a settings category by its name (sidebars of the settings pages). */
    public static String forSection(String section) {
        String s = section.toLowerCase(java.util.Locale.ROOT);
        String[][] map = {
            // specific names first (the first match wins)
            {"overview", "home"}, {"mithril", "gem"}, {"custom block", "cube"}, {"tick glid", "hourglass"},
            {"nuker", "crosshair"}, {"mining qol", "spark"}, {"mining mode", "pick"}, {"excavator", "shovel"},
            {"commission", "clip"}, {"route", "route"}, {"self-learning", "brain"}, {"learn", "brain"},
            {"etherwarp", "swap"}, {"travel", "layers"}, {"rotation", "rotate"}, {"throw", "axe"},
            {"selected tree", "check"}, {"tree", "tree"}, {"stopping", "octagon"}, {"stop", "octagon"},
            {"which mobs", "skull"}, {"mobs", "skull"}, {"mob", "skull"}, {"fighting", "sword"}, {"fight", "sword"},
            {"combat", "sword"}, {"catch", "hand"}, {"helper", "wrench"}, {"sound", "volume"}, {"hud", "grid"},
            {"safety", "shield"}, {"when one", "bell"}, {"fish", "fish"}, {"mudworm", "scan"}, {"lushlilac", "sun"},
            {"speed", "bolt"}, {"feel", "spark"}, {"blatant", "flame"}, {"walk", "arrow"}, {"moving", "arrow"},
            {"movement", "arrow"}, {"you", "eye"}, {"macro", "gear"}, {"server", "box"}, {"player", "eye"},
            {"chat", "chat"}, {"storage", "box"}, {"wardrobe", "folder"}, {"loadout", "layers"}, {"leap", "door"},
            {"equipment", "shield"}, {"pet", "spark"}, {"esp", "eye"}, {"m7", "flame"}, {"glide", "hourglass"},
            {"block", "cube"}, {"list", "box"}, {"gemstone", "gem"}, {"mining", "pick"}, {"ore", "pick"},
            {"vein", "pick"}, {"stat", "chart"}, {"key", "key"}, {"time", "clock"}, {"selected", "check"},
            {"bottom bar", "grid"}, {"other", "gear"}, {"pattern", "layers"}, {"angle", "rotate"}, {"credit", "spark"}, {"row", "swap"},
            {"custom", "wrench"}, {"auto", "rotate"}};
        for (String[] m : map) {
            if (s.contains(m[0])) {
                return m[1];
            }
        }
        return "grid";
    }

    public static void draw(GuiGraphicsExtractor g, String name, int x, int y, int size, int color) {
        String path = PATHS.get(name);
        if (path == null || color >>> 24 == 0) {
            return;
        }
        Matrix3x2fStack pose = g.pose();
        float ps = (float) Math.sqrt(pose.m00() * pose.m00() + pose.m01() * pose.m01());
        float r = (float) UiText.guiScale() * (ps > 0.0F ? ps : 1.0F);
        int px = Math.max(4, Math.round(size * r));
        UiAtlas.Sprite s = CACHE.computeIfAbsent(name + "@" + px, k -> raster(path, px, name.endsWith("Fill")));
        if (s == null) {
            return;
        }
        UiAtlas.flush();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(1.0F / r, 1.0F / r);
        g.blit(RenderPipelines.GUI_TEXTURED, s.texture(), 0, 0, s.u(), s.v(), s.w(), s.h(), UiAtlas.SIZE, UiAtlas.SIZE, color);
        pose.popMatrix();
    }

    private static UiAtlas.Sprite raster(String d, int px, boolean fill) {
        BufferedImage img = new BufferedImage(px, px, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = img.createGraphics();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g2.scale(px / 24.0, px / 24.0);
            // keep lines at least ~1 physical pixel wide at tiny sizes
            float stroke = Math.max(2.0F, 24.0F / px * 1.1F);
            g2.setStroke(new BasicStroke(stroke, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.setColor(Color.WHITE);
            if (fill) {
                g2.fill(parse(d));
            } else {
                g2.draw(parse(d));
            }
        } finally {
            g2.dispose();
        }
        int[] cov = new int[px * px];
        for (int y = 0; y < px; y++) {
            for (int x = 0; x < px; x++) {
                cov[y * px + x] = img.getRGB(x, y) >>> 24;
            }
        }
        return UiAtlas.add(cov, px, px);
    }

    // ------------------------------------------------------------------ SVG path data -> Java2D

    private static final class Reader {
        final String s;
        int i;

        Reader(String s) {
            this.s = s;
        }

        void skip() {
            while (this.i < this.s.length() && (this.s.charAt(this.i) == ' ' || this.s.charAt(this.i) == ',')) {
                this.i++;
            }
        }

        boolean number() {
            this.skip();
            if (this.i >= this.s.length()) {
                return false;
            }
            char c = this.s.charAt(this.i);
            return c == '-' || c == '.' || Character.isDigit(c);
        }

        double num() {
            this.skip();
            int start = this.i;
            if (this.i < this.s.length() && (this.s.charAt(this.i) == '-' || this.s.charAt(this.i) == '+')) {
                this.i++;
            }
            boolean dot = false;
            while (this.i < this.s.length()) {
                char c = this.s.charAt(this.i);
                if (Character.isDigit(c)) {
                    this.i++;
                } else if (c == '.' && !dot) {
                    dot = true;
                    this.i++;
                } else {
                    break;
                }
            }
            return Double.parseDouble(this.s.substring(start, this.i));
        }

        /** Arc flags may be written without separators ("0 1 0" or "010"). */
        boolean flag() {
            this.skip();
            return this.s.charAt(this.i++) == '1';
        }
    }

    static Path2D parse(String d) {
        Path2D.Double p = new Path2D.Double();
        Reader r = new Reader(d);
        double cx = 0;
        double cy = 0;
        double sx = 0;
        double sy = 0;
        double lcx = 0;
        double lcy = 0;
        char cmd = 'M';
        char prev = ' ';
        while (true) {
            r.skip();
            if (r.i >= d.length()) {
                break;
            }
            char c = d.charAt(r.i);
            if (Character.isLetter(c)) {
                cmd = c;
                r.i++;
            } else if (cmd == 'M') {
                cmd = 'L';
            } else if (cmd == 'm') {
                cmd = 'l';
            }
            boolean rel = Character.isLowerCase(cmd);
            double ox = rel ? cx : 0;
            double oy = rel ? cy : 0;
            switch (Character.toUpperCase(cmd)) {
                case 'M' -> {
                    cx = ox + r.num();
                    cy = oy + r.num();
                    p.moveTo(cx, cy);
                    sx = cx;
                    sy = cy;
                }
                case 'L' -> {
                    cx = ox + r.num();
                    cy = oy + r.num();
                    p.lineTo(cx, cy);
                }
                case 'H' -> {
                    cx = (rel ? cx : 0) + r.num();
                    p.lineTo(cx, cy);
                }
                case 'V' -> {
                    cy = (rel ? cy : 0) + r.num();
                    p.lineTo(cx, cy);
                }
                case 'C' -> {
                    double x1 = ox + r.num();
                    double y1 = oy + r.num();
                    lcx = ox + r.num();
                    lcy = oy + r.num();
                    cx = ox + r.num();
                    cy = oy + r.num();
                    p.curveTo(x1, y1, lcx, lcy, cx, cy);
                }
                case 'S' -> {
                    boolean smooth = "CcSs".indexOf(prev) >= 0;
                    double x1 = smooth ? 2 * cx - lcx : cx;
                    double y1 = smooth ? 2 * cy - lcy : cy;
                    lcx = ox + r.num();
                    lcy = oy + r.num();
                    cx = ox + r.num();
                    cy = oy + r.num();
                    p.curveTo(x1, y1, lcx, lcy, cx, cy);
                }
                case 'Q' -> {
                    lcx = ox + r.num();
                    lcy = oy + r.num();
                    cx = ox + r.num();
                    cy = oy + r.num();
                    p.quadTo(lcx, lcy, cx, cy);
                }
                case 'T' -> {
                    boolean smooth = "QqTt".indexOf(prev) >= 0;
                    lcx = smooth ? 2 * cx - lcx : cx;
                    lcy = smooth ? 2 * cy - lcy : cy;
                    cx = ox + r.num();
                    cy = oy + r.num();
                    p.quadTo(lcx, lcy, cx, cy);
                }
                case 'A' -> {
                    double rx = r.num();
                    double ry = r.num();
                    double rot = r.num();
                    boolean large = r.flag();
                    boolean sweep = r.flag();
                    double x = ox + r.num();
                    double y = oy + r.num();
                    arc(p, cx, cy, rx, ry, rot, large, sweep, x, y);
                    cx = x;
                    cy = y;
                }
                case 'Z' -> {
                    p.closePath();
                    cx = sx;
                    cy = sy;
                }
                default -> r.i++;
            }
            prev = cmd;
        }
        return p;
    }

    /** SVG endpoint arc to Java2D (SVG spec F.6.5). */
    private static void arc(Path2D p, double x0, double y0, double rx, double ry, double angle, boolean large, boolean sweep, double x, double y) {
        if (rx == 0 || ry == 0 || x0 == x && y0 == y) {
            p.lineTo(x, y);
            return;
        }
        rx = Math.abs(rx);
        ry = Math.abs(ry);
        double phi = Math.toRadians(angle % 360.0);
        double cos = Math.cos(phi);
        double sin = Math.sin(phi);
        double dx2 = (x0 - x) / 2.0;
        double dy2 = (y0 - y) / 2.0;
        double x1 = cos * dx2 + sin * dy2;
        double y1 = -sin * dx2 + cos * dy2;
        double lambda = x1 * x1 / (rx * rx) + y1 * y1 / (ry * ry);
        if (lambda > 1) {
            rx *= Math.sqrt(lambda);
            ry *= Math.sqrt(lambda);
        }
        double num = rx * rx * ry * ry - rx * rx * y1 * y1 - ry * ry * x1 * x1;
        double den = rx * rx * y1 * y1 + ry * ry * x1 * x1;
        double coef = Math.sqrt(Math.max(0, num / den)) * (large == sweep ? -1 : 1);
        double cxp = coef * rx * y1 / ry;
        double cyp = coef * -ry * x1 / rx;
        double cxc = cos * cxp - sin * cyp + (x0 + x) / 2.0;
        double cyc = sin * cxp + cos * cyp + (y0 + y) / 2.0;
        double ux = (x1 - cxp) / rx;
        double uy = (y1 - cyp) / ry;
        double vx = (-x1 - cxp) / rx;
        double vy = (-y1 - cyp) / ry;
        double start = Math.toDegrees(Math.atan2(uy, ux));
        double extent = Math.toDegrees(Math.atan2(ux * vy - uy * vx, ux * vx + uy * vy));
        if (!sweep && extent > 0) {
            extent -= 360;
        } else if (sweep && extent < 0) {
            extent += 360;
        }
        // Arc2D angles run counter-clockwise in a y-up sense: flip signs for y-down coordinates
        Arc2D.Double a = new Arc2D.Double(-rx, -ry, rx * 2, ry * 2, -start, -extent, Arc2D.OPEN);
        AffineTransform t = new AffineTransform();
        t.translate(cxc, cyc);
        t.rotate(phi);
        p.append(t.createTransformedShape(a).getPathIterator(null), true);
    }
}
