package com.ryclient.gui.render;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import org.lwjgl.stb.STBTTFontinfo;
import org.lwjgl.stb.STBTruetype;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

/** One TrueType/OpenType font file, rasterized with STB TrueType (which ships with the game). */
public final class TtfFont {
    public final String name;
    public final Path path;
    private final ByteBuffer data; // must stay alive as long as info
    private final STBTTFontinfo info;
    private final Map<Integer, Integer> glyphs = new HashMap<>();
    private final Map<Integer, Integer> advances = new HashMap<>();
    /** Rasterized glyphs, keyed by pixel-size bucket (quarter pixels) and glyph index. */
    private final Map<Long, Glyph> sprites = new HashMap<>();

    /** A rasterized glyph: its atlas sprite and offset from the pen position on the baseline. */
    public record Glyph(UiAtlas.Sprite sprite, int xoff, int yoff) {
    }

    private TtfFont(String name, Path path, ByteBuffer data, STBTTFontinfo info) {
        this.name = name;
        this.path = path;
        this.data = data;
        this.info = info;
    }

    /** Loads a .ttf, .otf or the first font of a .ttc; null if the file is not a usable font. */
    public static TtfFont load(Path path, String name) {
        ByteBuffer buf = null;
        try {
            byte[] bytes = Files.readAllBytes(path);
            buf = MemoryUtil.memAlloc(bytes.length);
            buf.put(bytes).flip();
            int offset = STBTruetype.stbtt_GetFontOffsetForIndex(buf, 0);
            STBTTFontinfo info = STBTTFontinfo.malloc();
            if (offset < 0 || !STBTruetype.stbtt_InitFont(info, buf, offset)) {
                info.free();
                MemoryUtil.memFree(buf);
                return null;
            }
            TtfFont f = new TtfFont(name, path, buf, info);
            return name == null ? new TtfFont(f.familyName(path), path, buf, info) : f;
        } catch (IOException | RuntimeException e) {
            if (buf != null) {
                MemoryUtil.memFree(buf);
            }
            return null;
        }
    }

    /** The font's own full name from its name table (falls back to the file name). */
    private String familyName(Path path) {
        for (int id : new int[]{4, 1}) {
            ByteBuffer s = STBTruetype.stbtt_GetFontNameString(this.info, STBTruetype.STBTT_PLATFORM_ID_MICROSOFT,
                STBTruetype.STBTT_MS_EID_UNICODE_BMP, STBTruetype.STBTT_MS_LANG_ENGLISH, id);
            if (s != null && s.remaining() > 1) {
                byte[] b = new byte[s.remaining()];
                s.get(b);
                String n = new String(b, StandardCharsets.UTF_16BE).trim();
                if (!n.isEmpty()) {
                    return n;
                }
            }
        }
        String file = path.getFileName().toString();
        int dot = file.lastIndexOf('.');
        return dot > 0 ? file.substring(0, dot) : file;
    }

    private int glyph(int cp) {
        return this.glyphs.computeIfAbsent(cp, c -> STBTruetype.stbtt_FindGlyphIndex(this.info, c));
    }

    public boolean has(int cp) {
        return cp == ' ' || this.glyph(cp) != 0;
    }

    /** Scale from font units to pixels for an em of {@code px} pixels. */
    public float scale(float px) {
        return STBTruetype.stbtt_ScaleForMappingEmToPixels(this.info, px);
    }

    /** Advance width of a code point in pixels at an em of {@code px}. */
    public float advance(int cp, float px) {
        int g = this.glyph(cp);
        int adv = this.advances.computeIfAbsent(g, gi -> {
            try (MemoryStack stack = MemoryStack.stackPush()) {
                IntBuffer a = stack.mallocInt(1);
                IntBuffer l = stack.mallocInt(1);
                STBTruetype.stbtt_GetGlyphHMetrics(this.info, gi, a, l);
                return a.get(0);
            }
        });
        return adv * this.scale(px);
    }

    public float kern(int cp1, int cp2, float px) {
        return STBTruetype.stbtt_GetGlyphKernAdvance(this.info, this.glyph(cp1), this.glyph(cp2)) * this.scale(px);
    }

    /** The glyph rasterized for an em of {@code px} physical pixels (cached); null for blank glyphs. */
    public Glyph raster(int cp, float px) {
        int bucket = Math.max(4, Math.round(px * 4.0F));
        int g = this.glyph(cp);
        long key = (long) bucket << 32 | (g & 0xFFFFFFFFL);
        if (this.sprites.containsKey(key)) {
            return this.sprites.get(key);
        }
        Glyph out = null;
        float sc = this.scale(bucket / 4.0F);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer w = stack.mallocInt(1);
            IntBuffer h = stack.mallocInt(1);
            IntBuffer xo = stack.mallocInt(1);
            IntBuffer yo = stack.mallocInt(1);
            ByteBuffer bmp = STBTruetype.stbtt_GetGlyphBitmap(this.info, sc, sc, g, w, h, xo, yo);
            if (bmp != null) {
                try {
                    int gw = w.get(0);
                    int gh = h.get(0);
                    if (gw > 0 && gh > 0) {
                        int[] cov = new int[gw * gh];
                        for (int i = 0; i < cov.length; i++) {
                            cov[i] = bmp.get(i) & 0xFF;
                        }
                        UiAtlas.Sprite s = UiAtlas.add(cov, gw, gh);
                        if (s != null) {
                            out = new Glyph(s, xo.get(0), yo.get(0));
                        }
                    }
                } finally {
                    STBTruetype.stbtt_FreeBitmap(bmp);
                }
            }
        }
        this.sprites.put(key, out);
        return out;
    }
}
