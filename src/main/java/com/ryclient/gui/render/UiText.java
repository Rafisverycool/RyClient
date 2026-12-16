package com.ryclient.gui.render;

import com.ryclient.gui.GuiFont;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix3x2fStack;

/**
 * Draws and measures RyClient UI text with the chosen TrueType font. Text sits on the same baseline as the game's
 * font (7 GUI pixels below the top), so every existing layout lines up. Characters the font lacks fall back to the
 * game's font.
 */
public final class UiText {
    /** Set while drawing a fallback character with the game's font, so the hook lets it through. */
    private static boolean fallback;

    private UiText() {
    }

    public static double guiScale() {
        return Minecraft.getInstance().getWindow().getGuiScale();
    }

    /** True when RyClient's UI is being drawn and a TrueType font is selected. */
    public static boolean on() {
        return GuiFont.active && !fallback && UiFonts.current() != null;
    }

    /** Width of one character in GUI pixels, or NaN when the game's font should measure it. */
    /** Symbols the UI fonts don't have, drawn as RyClient's own icons so they match the text instead of falling back to the game's pixel font. */
    static String symbol(int cp) {
        return switch (cp) {
            case 0x25BE, 0x25BC -> "chevronDown";
            case 0x25B4, 0x25B2 -> "chevronUp";
            case 0x25B8, 0x25BA, 0x203A -> "chevronRight";
            case 0x2713, 0x2714 -> "check";
            case 0x26A0 -> "warn";
            case 0x25CF -> "dotFill";
            case 0x25CB -> "rec";
            case 0x25A0 -> "squareFill";
            case 0x2605 -> "starFill";
            case 0x27F3, 0x21BB -> "rotate";
            default -> null;
        };
    }

    public static float advance(int cp, Style style) {
        if (symbol(cp) != null && UiFonts.current() != null) {
            return UiFonts.size() + 1.0F;
        }
        TtfFont f = UiFonts.current();
        if (f == null || !f.has(cp)) {
            return Float.NaN;
        }
        float r = (float) guiScale();
        float w = f.advance(cp, UiFonts.size() * r);
        if (style.isBold()) {
            w += bold(r);
        }
        return w / r;
    }

    private static int bold(float r) {
        return Math.max(1, Math.round(r * 0.5F));
    }

    private record Ch(int cp, Style style) {
    }

    private record Fallback(String s, int x, int color) {
    }

    /** Draws text in the TrueType font; false if the game's font should draw it instead. */
    public static boolean draw(GuiGraphicsExtractor g, Font vanilla, FormattedCharSequence seq, int x, int y, int color) {
        TtfFont f = UiFonts.current();
        if (f == null || fallback) {
            return false;
        }
        if (color >>> 24 == 0 || seq == null) {
            return true;
        }
        List<Ch> chars = new ArrayList<>();
        seq.accept((i, style, cp) -> {
            chars.add(new Ch(cp, style));
            return true;
        });
        Matrix3x2fStack pose = g.pose();
        float ps = (float) Math.sqrt(pose.m00() * pose.m00() + pose.m01() * pose.m01());
        float r = (float) guiScale() * (ps > 0.0F ? ps : 1.0F);
        float em = UiFonts.size() * r;
        int base = Math.round(7.0F * r);
        int b = bold(r);
        List<Fallback> fallbacks = new ArrayList<>();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(1.0F / r, 1.0F / r);
        float pen = 0.0F;
        for (Ch c : chars) {
            Style st = c.style();
            TextColor tc = st.getColor();
            int col = tc == null ? color : color & 0xFF000000 | tc.getValue() & 0xFFFFFF;
            boolean bold = st.isBold();
            String icon = symbol(c.cp());
            if (icon != null) {
                // sized to the text, sitting on its baseline; the 1/r pose makes these device pixels
                int sz = Math.round(em * 0.95F);
                Icons.draw(g, icon, Math.round(pen), base - Math.round(em * 0.78F), Math.max(4, sz), col);
                pen += (UiFonts.size() + 1.0F) * r;
                continue;
            }
            if (!f.has(c.cp())) {
                String s = new String(Character.toChars(c.cp()));
                fallbacks.add(new Fallback(s, Math.round(pen / r), col));
                pen += vanilla.width(s) * r;
                continue;
            }
            int px = Math.round(pen);
            TtfFont.Glyph gl = f.raster(c.cp(), em);
            if (gl != null) {
                UiAtlas.Sprite s = gl.sprite();
                int gx = px + gl.xoff();
                int gy = base + gl.yoff();
                g.blit(RenderPipelines.GUI_TEXTURED, s.texture(), gx, gy, s.u(), s.v(), s.w(), s.h(), UiAtlas.SIZE, UiAtlas.SIZE, col);
                if (bold) {
                    g.blit(RenderPipelines.GUI_TEXTURED, s.texture(), gx + b, gy, s.u(), s.v(), s.w(), s.h(), UiAtlas.SIZE, UiAtlas.SIZE, col);
                }
            }
            float adv = f.advance(c.cp(), em) + (bold ? b : 0);
            int line = Math.max(1, Math.round(r * 0.75F));
            if (st.isUnderlined()) {
                g.fill(px, base + line, Math.round(pen + adv), base + line * 2, col);
            }
            if (st.isStrikethrough()) {
                int mid = Math.round(base - em * 0.3F);
                g.fill(px, mid, Math.round(pen + adv), mid + line, col);
            }
            pen += adv;
        }
        pose.popMatrix();
        UiAtlas.flush();
        if (!fallbacks.isEmpty()) {
            fallback = true;
            try {
                for (Fallback fb : fallbacks) {
                    g.text(vanilla, fb.s(), x + fb.x(), y, fb.color(), false);
                }
            } finally {
                fallback = false;
            }
        }
        return true;
    }
}
