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
 * RyClient's two-tone icons: a 24x24 stroked outline, plus an optional soft fill after a '|' that is drawn at low
 * opacity behind it. Each icon is rasterized at the exact physical pixel size it is drawn at, so it stays sharp at
 * any GUI scale.
 */
public final class Icons {
    private static final Map<String, String> PATHS = new HashMap<>();
    private static final Map<String, UiAtlas.Sprite> CACHE = new HashMap<>();

    static {
        PATHS.put("sword", "M21 3l-1 5-9.2 9.2-4-4L16 4zM5 12.2l6.8 6.8M8.6 15.4L4 20M3.2 20.8h.01|M21 3l-1 5-9.2 9.2-4-4L16 4z");
        PATHS.put("door", "M6 21V4.5A1.5 1.5 0 0 1 7.5 3h9A1.5 1.5 0 0 1 18 4.5V21M3 21h18M14.5 12.5h.01|M6 21V4.5A1.5 1.5 0 0 1 7.5 3h9A1.5 1.5 0 0 1 18 4.5V21z");
        PATHS.put("pick", "M4 6.8C9 2.2 17.6 2.4 19.6 4.4s2.2 10.6-2.4 15.6C16.6 14.6 15 11.6 12.8 9.6S8.6 7 4 6.8zM13.2 10.8L3.5 20.5|M4 6.8C9 2.2 17.6 2.4 19.6 4.4s2.2 10.6-2.4 15.6C16.6 14.6 15 11.6 12.8 9.6S8.6 7 4 6.8z");
        PATHS.put("clip", "M9 3.5h6v3H9zM8 5H6.5A1.5 1.5 0 0 0 5 6.5v13A1.5 1.5 0 0 0 6.5 21h11a1.5 1.5 0 0 0 1.5-1.5v-13A1.5 1.5 0 0 0 17.5 5H16M9 12h6M9 16h4|M8 5H6.5A1.5 1.5 0 0 0 5 6.5v13A1.5 1.5 0 0 0 6.5 21h11a1.5 1.5 0 0 0 1.5-1.5v-13A1.5 1.5 0 0 0 17.5 5H16z");
        PATHS.put("bolt", "M13 2.5L4.5 13.5h6.5l-1 8 8.5-11h-6.5z|M13 2.5L4.5 13.5h6.5l-1 8 8.5-11h-6.5z");
        PATHS.put("fish", "M3 12c2.5-3.8 6.2-6 10.2-6 3.8 0 6.6 2.4 8.3 6-1.7 3.6-4.5 6-8.3 6-4 0-7.7-2.2-10.2-6zM3 12L1.5 8.5M3 12l-1.5 3.5M16.5 10.5h.01M11 8.5c.9 2.2.9 4.8 0 7|M3 12c2.5-3.8 6.2-6 10.2-6 3.8 0 6.6 2.4 8.3 6-1.7 3.6-4.5 6-8.3 6-4 0-7.7-2.2-10.2-6z");
        PATHS.put("tree", "M12 21.5V14M12 17l-2.5-2M12 16l2.5-2.5M8 15.5a4.5 4.5 0 0 1-.6-8.9 4.8 4.8 0 0 1 9.2 0 4.5 4.5 0 0 1-.6 8.9z|M8 15.5a4.5 4.5 0 0 1-.6-8.9 4.8 4.8 0 0 1 9.2 0 4.5 4.5 0 0 1-.6 8.9z");
        PATHS.put("target", "M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18zM12 16.5a4.5 4.5 0 1 0 0-9 4.5 4.5 0 0 0 0 9zM12 12h.01|M12 16.5a4.5 4.5 0 1 0 0-9 4.5 4.5 0 0 0 0 9z");
        PATHS.put("sun", "M12 16a4 4 0 1 0 0-8 4 4 0 0 0 0 8zM12 2.5v2M12 19.5v2M5.3 5.3l1.4 1.4M17.3 17.3l1.4 1.4M2.5 12h2M19.5 12h2M5.3 18.7l1.4-1.4M17.3 6.7l1.4-1.4|M12 16a4 4 0 1 0 0-8 4 4 0 0 0 0 8z");
        PATHS.put("layers", "M12 3l9 5-9 5-9-5zM3 12.5l9 5 9-5M3 16.5l9 5 9-5|M12 3l9 5-9 5-9-5z");
        PATHS.put("scan", "M4 8V5.5A1.5 1.5 0 0 1 5.5 4H8M16 4h2.5A1.5 1.5 0 0 1 20 5.5V8M20 16v2.5a1.5 1.5 0 0 1-1.5 1.5H16M8 20H5.5A1.5 1.5 0 0 1 4 18.5V16M9.5 8h5A1.5 1.5 0 0 1 16 9.5v5a1.5 1.5 0 0 1-1.5 1.5h-5A1.5 1.5 0 0 1 8 14.5v-5A1.5 1.5 0 0 1 9.5 8z|M9.5 8h5A1.5 1.5 0 0 1 16 9.5v5a1.5 1.5 0 0 1-1.5 1.5h-5A1.5 1.5 0 0 1 8 14.5v-5A1.5 1.5 0 0 1 9.5 8z");
        PATHS.put("swap", "M7 3.5L3 7.5l4 4M3 7.5h14M17 12.5l4 4-4 4M21 16.5H7");
        PATHS.put("flame", "M12 22c4 0 7-3 7-7 0-5-5-7-5-12-3 2-5 5-5 8-1-1-2-2-2-3-2 2-2 4-2 7 0 4 3 7 7 7z|M12 19.5a2.8 2.8 0 0 1-2.8-2.8c0-2 2-3.3 2.8-5.2 1.6 1.4 2.8 3.2 2.8 5.2a2.8 2.8 0 0 1-2.8 2.8z");
        PATHS.put("trend", "M3 17l6-6 4 4 8-8M15 7h6v6|M3 17l6-6 4 4 8-8v13H3z");
        PATHS.put("grid", "M4 9.5L5.5 4h13L20 9.5M4 9.5a2.7 2.7 0 0 0 5.3 0 2.7 2.7 0 0 0 5.4 0 2.7 2.7 0 0 0 5.3 0M5.5 12v8h13v-8M10 20v-4.5h4V20|M4 9.5L5.5 4h13L20 9.5a2.7 2.7 0 0 1-5.3 0 2.7 2.7 0 0 1-5.4 0 2.7 2.7 0 0 1-5.3 0z");
        PATHS.put("key", "M7.5 16.5a4.5 4.5 0 1 0 0-9 4.5 4.5 0 0 0 0 9zM12 12h9M17.5 12v3M20.5 12v2.5M7.5 12h.01|M7.5 16.5a4.5 4.5 0 1 0 0-9 4.5 4.5 0 0 0 0 9z");
        PATHS.put("rec", "M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18zM12 15.5a3.5 3.5 0 1 0 0-7 3.5 3.5 0 0 0 0 7z|M12 15.5a3.5 3.5 0 1 0 0-7 3.5 3.5 0 0 0 0 7z");
        PATHS.put("clock", "M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18zM12 7.5V12l3 2|M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18z");
        PATHS.put("pin", "M12 21.5s-7-6-7-11.5a7 7 0 0 1 14 0c0 5.5-7 11.5-7 11.5zM12 12.5a2.5 2.5 0 1 0 0-5 2.5 2.5 0 0 0 0 5z|M12 21.5s-7-6-7-11.5a7 7 0 0 1 14 0c0 5.5-7 11.5-7 11.5z");
        PATHS.put("tag", "M3.5 4.5v6.8a1.5 1.5 0 0 0 .4 1l8.3 8.3a1.5 1.5 0 0 0 2.1 0l6.3-6.3a1.5 1.5 0 0 0 0-2.1l-8.3-8.3a1.5 1.5 0 0 0-1-.4H4.5a1 1 0 0 0-1 1zM8 8h.01|M3.5 4.5v6.8a1.5 1.5 0 0 0 .4 1l8.3 8.3a1.5 1.5 0 0 0 2.1 0l6.3-6.3a1.5 1.5 0 0 0 0-2.1l-8.3-8.3a1.5 1.5 0 0 0-1-.4H4.5a1 1 0 0 0-1 1z");
        PATHS.put("eyeOff", "M3 3l18 18M10.6 6.1A9 9 0 0 1 12 6c6 0 9.5 6 9.5 6a16 16 0 0 1-3 3.6M6.5 7.5A16 16 0 0 0 2.5 12s3.5 6 9.5 6a9 9 0 0 0 4-1");
        PATHS.put("home", "M3.5 10.5L12 3.5l8.5 7V19a1.5 1.5 0 0 1-1.5 1.5h-4V15h-6v5.5H5A1.5 1.5 0 0 1 3.5 19z|M3.5 10.5L12 3.5l8.5 7V19a1.5 1.5 0 0 1-1.5 1.5h-4V15h-6v5.5H5A1.5 1.5 0 0 1 3.5 19z");
        PATHS.put("eye", "M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12zM12 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6z|M12 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6z");
        PATHS.put("coin", "M12 9.5c4.1 0 7.5-1.3 7.5-3s-3.4-3-7.5-3-7.5 1.3-7.5 3 3.4 3 7.5 3zM4.5 6.5v5.5c0 1.7 3.4 3 7.5 3s7.5-1.3 7.5-3V6.5M4.5 12v5.5c0 1.7 3.4 3 7.5 3s7.5-1.3 7.5-3V12|M12 9.5c4.1 0 7.5-1.3 7.5-3s-3.4-3-7.5-3-7.5 1.3-7.5 3 3.4 3 7.5 3z");
        PATHS.put("wrench", "M14.5 3.6a5 5 0 0 0-3.9 6.7L4 16.9a2.2 2.2 0 0 0 3.1 3.1l6.6-6.6a5 5 0 0 0 6.7-3.9l-3 1.2-2.4-1.1-1.1-2.4z|M14.5 3.6a5 5 0 0 0-3.9 6.7L4 16.9a2.2 2.2 0 0 0 3.1 3.1l6.6-6.6a5 5 0 0 0 6.7-3.9l-3 1.2-2.4-1.1-1.1-2.4z");
        PATHS.put("chat", "M5 4.5h14A2 2 0 0 1 21 6.5v8a2 2 0 0 1-2 2h-7l-4.5 3.5v-3.5H5a2 2 0 0 1-2-2v-8a2 2 0 0 1 2-2zM8.5 10.5h.01M12 10.5h.01M15.5 10.5h.01|M5 4.5h14A2 2 0 0 1 21 6.5v8a2 2 0 0 1-2 2h-7l-4.5 3.5v-3.5H5a2 2 0 0 1-2-2v-8a2 2 0 0 1 2-2z");
        PATHS.put("spark", "M10.5 3c.7 4.3 2.7 6.3 7 7-4.3.7-6.3 2.7-7 7-.7-4.3-2.7-6.3-7-7 4.3-.7 6.3-2.7 7-7zM18.5 15c.3 1.7 1 2.4 2.7 2.7-1.7.3-2.4 1-2.7 2.7-.3-1.7-1-2.4-2.7-2.7 1.7-.3 2.4-1 2.7-2.7z|M10.5 3c.7 4.3 2.7 6.3 7 7-4.3.7-6.3 2.7-7 7-.7-4.3-2.7-6.3-7-7 4.3-.7 6.3-2.7 7-7z");
        PATHS.put("shield", "M12 3l8 3v6c0 5-3.5 8-8 9-4.5-1-8-4-8-9V6zM8.8 12l2.2 2.2 4.2-4.4|M12 3l8 3v6c0 5-3.5 8-8 9-4.5-1-8-4-8-9V6z");
        PATHS.put("rotate", "M20 12a8 8 0 1 1-2.3-5.7M20 4v5h-5");
        PATHS.put("gear", "M10.46 4.97 L10.37 2.64 L13.63 2.64 L13.54 4.97 L15.88 5.94 L17.46 4.23 L19.77 6.54 L18.06 8.12 L19.03 10.46 L21.36 10.37 L21.36 13.63 L19.03 13.54 L18.06 15.88 L19.77 17.46 L17.46 19.77 L15.88 18.06 L13.54 19.03 L13.63 21.36 L10.37 21.36 L10.46 19.03 L8.12 18.06 L6.54 19.77 L4.23 17.46 L5.94 15.88 L4.97 13.54 L2.64 13.63 L2.64 10.37 L4.97 10.46 L5.94 8.12 L4.23 6.54 L6.54 4.23 L8.12 5.94zM12 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6z|M10.46 4.97 L10.37 2.64 L13.63 2.64 L13.54 4.97 L15.88 5.94 L17.46 4.23 L19.77 6.54 L18.06 8.12 L19.03 10.46 L21.36 10.37 L21.36 13.63 L19.03 13.54 L18.06 15.88 L19.77 17.46 L17.46 19.77 L15.88 18.06 L13.54 19.03 L13.63 21.36 L10.37 21.36 L10.46 19.03 L8.12 18.06 L6.54 19.77 L4.23 17.46 L5.94 15.88 L4.97 13.54 L2.64 13.63 L2.64 10.37 L4.97 10.46 L5.94 8.12 L4.23 6.54 L6.54 4.23 L8.12 5.94z");
        PATHS.put("box", "M21 7.5l-9-4.5-9 4.5v9l9 4.5 9-4.5zM3 7.5l9 4.5 9-4.5M12 12v9|M21 7.5l-9-4.5-9 4.5 9 4.5z");
        PATHS.put("chart", "M4.5 20v-6.5h3V20zM10.5 20V5h3v15zM16.5 20V10h3v10zM3 20.5h18|M4.5 20v-6.5h3V20zM10.5 20V5h3v15zM16.5 20V10h3v10z");
        PATHS.put("search", "M11 18a7 7 0 1 0 0-14 7 7 0 0 0 0 14zM20 20l-3.8-3.8|M11 18a7 7 0 1 0 0-14 7 7 0 0 0 0 14z");
        PATHS.put("close", "M6 6l12 12M18 6L6 18");
        PATHS.put("back", "M14.5 18l-6-6 6-6");
        PATHS.put("plus", "M12 5v14M5 12h14");
        PATHS.put("check", "M5 12.5l4.5 4.5L19 7");
        PATHS.put("chevronDown", "M6 9l6 6 6-6");
        PATHS.put("chevronUp", "M6 15l6-6 6 6");
        PATHS.put("chevronRight", "M9 6l6 6-6 6");
        PATHS.put("folder", "M3 6.5A1.5 1.5 0 0 1 4.5 5h4.8l2 2.2h8.2A1.5 1.5 0 0 1 21 8.7v9.8a1.5 1.5 0 0 1-1.5 1.5h-15A1.5 1.5 0 0 1 3 18.5z|M3 6.5A1.5 1.5 0 0 1 4.5 5h4.8l2 2.2h8.2A1.5 1.5 0 0 1 21 8.7v9.8a1.5 1.5 0 0 1-1.5 1.5h-15A1.5 1.5 0 0 1 3 18.5z");
        PATHS.put("type", "M4.5 7V5h15v2M9 19.5h6M12 5v14.5");
    }

    private Icons() {
    }

    public static boolean exists(String name) {
        return PATHS.containsKey(name);
    }

    /** Draws icon {@code name} in a size x size GUI-pixel box, tinted {@code color}. */
    public static void draw(GuiGraphicsExtractor g, String name, int x, int y, int size, int color) {
        String path = PATHS.get(name);
        if (path == null || color >>> 24 == 0) {
            return;
        }
        Matrix3x2fStack pose = g.pose();
        float ps = (float) Math.sqrt(pose.m00() * pose.m00() + pose.m01() * pose.m01());
        float r = (float) UiText.guiScale() * (ps > 0.0F ? ps : 1.0F);
        int px = Math.max(4, Math.round(size * r));
        UiAtlas.Sprite s = CACHE.computeIfAbsent(name + "@" + px, k -> raster(path, px));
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

    private static UiAtlas.Sprite raster(String d, int px) {
        BufferedImage img = new BufferedImage(px, px, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = img.createGraphics();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g2.scale(px / 24.0, px / 24.0);
            // keep lines at least ~1 physical pixel wide at tiny sizes
            float stroke = Math.max(1.75F, 24.0F / px * 1.1F);
            String[] parts = d.split("\\|", 2);
            if (parts.length > 1) {
                g2.setColor(new Color(255, 255, 255, 70));
                g2.fill(parse(parts[1]));
            }
            g2.setStroke(new BasicStroke(stroke, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.setColor(Color.WHITE);
            g2.draw(parse(parts[0]));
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
