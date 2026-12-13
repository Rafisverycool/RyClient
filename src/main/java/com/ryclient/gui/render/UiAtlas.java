package com.ryclient.gui.render;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/**
 * Texture pages that hold rasterized glyphs and icons for RyClient's UI. Every sprite is white with its coverage in
 * the alpha channel, so one tinted blit draws it in any colour. Sprites are drawn 1:1 in physical pixels, which keeps
 * them sharp at every GUI scale.
 */
public final class UiAtlas {
    public static final int SIZE = 1024;
    private static final int PAD = 1;
    private static final List<Page> PAGES = new ArrayList<>();

    private UiAtlas() {
    }

    /** A placed sprite: page texture plus its texel rectangle. */
    public record Sprite(Identifier texture, int u, int v, int w, int h) {
    }

    private static final class Page {
        final NativeImage image = new NativeImage(NativeImage.Format.RGBA, SIZE, SIZE, true);
        final DynamicTexture texture;
        final Identifier id;
        int shelfY;
        int shelfH;
        int cursorX;
        boolean dirty;

        Page(int index) {
            this.image.fillRect(0, 0, SIZE, SIZE, 0x00FFFFFF);
            this.texture = new DynamicTexture(() -> "ryclient ui atlas " + index, this.image);
            this.id = Identifier.fromNamespaceAndPath("ryclient", "ui_atlas_" + index);
            Minecraft.getInstance().getTextureManager().register(this.id, this.texture);
        }

        /** Shelf packing: fill rows left to right, open a new row when one is full. */
        int[] place(int w, int h) {
            if (w > SIZE || h > SIZE) {
                return null;
            }
            if (this.cursorX + w > SIZE) {
                this.shelfY += this.shelfH;
                this.shelfH = 0;
                this.cursorX = 0;
            }
            if (this.shelfY + h > SIZE) {
                return null;
            }
            int[] at = {this.cursorX, this.shelfY};
            this.cursorX += w;
            this.shelfH = Math.max(this.shelfH, h);
            return at;
        }
    }

    /** Copies an alpha-coverage bitmap (0..255 per pixel, row-major) into the atlas. */
    public static Sprite add(int[] coverage, int w, int h) {
        if (w <= 0 || h <= 0) {
            return null;
        }
        Page page = PAGES.isEmpty() ? newPage() : PAGES.get(PAGES.size() - 1);
        int[] at = page.place(w + PAD * 2, h + PAD * 2);
        if (at == null) {
            page = newPage();
            at = page.place(w + PAD * 2, h + PAD * 2);
            if (at == null) {
                return null;
            }
        }
        int px = at[0] + PAD;
        int py = at[1] + PAD;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int a = coverage[y * w + x] & 0xFF;
                page.image.setPixel(px + x, py + y, a << 24 | 0xFFFFFF);
            }
        }
        page.dirty = true;
        return new Sprite(page.id, px, py, w, h);
    }

    private static Page newPage() {
        Page p = new Page(PAGES.size());
        PAGES.add(p);
        return p;
    }

    /** Sends new sprites to the GPU. Called after each batch of rasterizing. */
    public static void flush() {
        for (Page p : PAGES) {
            if (p.dirty) {
                p.texture.upload();
                p.dirty = false;
            }
        }
    }
}
