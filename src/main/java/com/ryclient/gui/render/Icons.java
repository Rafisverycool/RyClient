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
 * RyClient's line icons (24x24 stroked paths, the same set as the dashboard design). Each icon is rasterized at the
 * exact physical pixel size it is drawn at, so it stays sharp at any GUI scale.
 */
public final class Icons {
    private static final Map<String, String> PATHS = new HashMap<>();
    private static final Map<String, UiAtlas.Sprite> CACHE = new HashMap<>();

    static {
        PATHS.put("sword", "M14.5 17.5L3 6V3h3l11.5 11.5M13 19l6-6M16 16l4 4M19 21l2-2");
        PATHS.put("door", "M6 21V4a1 1 0 0 1 1-1h10a1 1 0 0 1 1 1v17M3 21h18M14 12h.01");
        PATHS.put("pick", "M3 21l10-10M7 5c4-2 9-1 12 2s4 8 2 12c-2-5-5-9-14-14z");
        PATHS.put("clip", "M9 3h6v3H9zM7 4.5H5V21h14V4.5h-2M9 12h6M9 16h4");
        PATHS.put("bolt", "M13 2L4 14h7l-1 8 9-12h-7z");
        PATHS.put("fish", "M3 12c3-4 7-5 11-5 3 0 5 2 7 5-2 3-4 5-7 5-4 0-8-1-11-5zM3 12L1.5 9M3 12l-1.5 3M16 11h.01");
        PATHS.put("tree", "M12 22v-5M12 2l6 8h-3l4 6H5l4-6H6z");
        PATHS.put("target", "M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18zM12 16a4 4 0 1 0 0-8 4 4 0 0 0 0 8zM12 12h.01");
        PATHS.put("sun", "M12 16a4 4 0 1 0 0-8 4 4 0 0 0 0 8zM12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4");
        PATHS.put("layers", "M12 3l9 5-9 5-9-5zM3 13l9 5 9-5");
        PATHS.put("scan", "M4 8V4h4M16 4h4v4M20 16v4h-4M8 20H4v-4M9 9h6v6H9z");
        PATHS.put("swap", "M7 4L3 8l4 4M3 8h14M17 20l4-4-4-4M21 16H7");
        PATHS.put("flame", "M12 22c4 0 7-3 7-7 0-5-5-7-5-12-3 2-5 5-5 8-1-1-2-2-2-3-2 2-2 4-2 7 0 4 3 7 7 7z");
        PATHS.put("trend", "M3 17l6-6 4 4 8-8M15 7h6v6");
        PATHS.put("grid", "M4 4h16v16H4zM4 10h16M4 15h16M10 4v16M15 4v16");
        PATHS.put("key", "M14 4a6 6 0 1 1-1.8 11.7L10 18H8v2H6v2H2v-4l7.3-7.3A6 6 0 0 1 14 4zM16 8h.01");
        PATHS.put("rec", "M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18zM12 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6z");
        PATHS.put("clock", "M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18zM12 7v5l3 2");
        PATHS.put("pin", "M12 21s-7-6-7-11a7 7 0 0 1 14 0c0 5-7 11-7 11zM12 12a2 2 0 1 0 0-4 2 2 0 0 0 0 4z");
        PATHS.put("tag", "M3 12V4h8l10 10-8 8zM7.5 7.5h.01");
        PATHS.put("eyeOff", "M3 3l18 18M10.6 6.1A9 9 0 0 1 12 6c6 0 9.5 6 9.5 6a16 16 0 0 1-3 3.6M6.5 7.5A16 16 0 0 0 2.5 12s3.5 6 9.5 6a9 9 0 0 0 4-1");
        PATHS.put("home", "M3 11l9-7 9 7v9a1 1 0 0 1-1 1h-5v-6H9v6H4a1 1 0 0 1-1-1z");
        PATHS.put("eye", "M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12zM12 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6z");
        PATHS.put("coin", "M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18zM14.5 9.5C14 8.5 13 8 12 8c-1.5 0-2.5.8-2.5 2s1 1.6 2.5 2 2.5.8 2.5 2-1 2-2.5 2c-1 0-2-.5-2.5-1.5M12 6.5V8M12 16v1.5");
        PATHS.put("wrench", "M15 4a5 5 0 0 0-4.6 6.9L3 18.3 5.7 21l7.4-7.4A5 5 0 0 0 20 9l-3 3-3-1-1-3 3-3a5 5 0 0 0-1-1z");
        PATHS.put("chat", "M4 5h16v11H10l-5 4v-4H4z");
        PATHS.put("spark", "M12 3v4M12 17v4M3 12h4M17 12h4M6 6l2.5 2.5M15.5 15.5L18 18M6 18l2.5-2.5M15.5 8.5L18 6");
        PATHS.put("shield", "M12 3l8 3v6c0 5-3.5 8-8 9-4.5-1-8-4-8-9V6z");
        PATHS.put("rotate", "M20 12a8 8 0 1 1-2.3-5.7M20 4v5h-5");
        PATHS.put("gear", "M12 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6zM12 2v3M12 19v3M4.2 4.2l2.1 2.1M17.7 17.7l2.1 2.1M2 12h3M19 12h3M4.2 19.8l2.1-2.1M17.7 6.3l2.1-2.1");
        PATHS.put("box", "M21 8l-9-5-9 5v8l9 5 9-5zM3 8l9 5 9-5M12 13v8");
        PATHS.put("chart", "M4 20V10M10 20V4M16 20v-7M22 20H2");
        PATHS.put("search", "M11 18a7 7 0 1 0 0-14 7 7 0 0 0 0 14zM20 20l-3.5-3.5");
        PATHS.put("close", "M6 6l12 12M18 6L6 18");
        PATHS.put("back", "M15 18l-6-6 6-6");
        PATHS.put("plus", "M12 5v14M5 12h14");
        PATHS.put("check", "M5 12l5 5 9-10");
        PATHS.put("chevronDown", "M6 9l6 6 6-6");
        PATHS.put("chevronUp", "M6 15l6-6 6 6");
        PATHS.put("chevronRight", "M9 6l6 6-6 6");
        PATHS.put("folder", "M3 6a1 1 0 0 1 1-1h5l2 2h9a1 1 0 0 1 1 1v10a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1z");
        PATHS.put("type", "M4 7V5h16v2M9 19h6M12 5v14");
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
            float stroke = Math.max(2.0F, 24.0F / px * 1.1F);
            g2.setStroke(new BasicStroke(stroke, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.setColor(Color.WHITE);
            g2.draw(parse(d));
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
