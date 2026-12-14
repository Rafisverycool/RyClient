package com.ryclient.gui;

import java.util.Locale;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class ColorPicker {
    public static final int W = 150;
    public static final int H = 196;
    private static final int R = 52;
    public final String title;
    private final IntSupplier get;
    private final IntConsumer set;
    public int x;
    public int y;
    private float h;
    private float s;
    private float v;
    private float a;
    private int drag;

    public ColorPicker(String var1, int var2, int var3, IntSupplier var4, IntConsumer var5) {
        this.title = var1;
        this.get = var4;
        this.set = var5;
        this.x = var2;
        this.y = var3;
        int var6 = var4.getAsInt();
        float[] var7 = Theme.rgbToHsv(var6 & 16777215);
        this.h = var7[0];
        this.s = var7[1];
        this.v = var7[2];
        this.a = (var6 >>> 24) / 255.0F;
    }

    private static final net.minecraft.resources.Identifier WHEEL_ID = net.minecraft.resources.Identifier.fromNamespaceAndPath("ryclient", "dynamic/color_wheel");
    private static net.minecraft.client.renderer.texture.DynamicTexture wheelTex;
    private static int wheelV = -1;

    /** The hue/saturation wheel at brightness v, as a 105x105 texture (rebuilt only when v changes by a step). */
    private static net.minecraft.resources.Identifier wheel(float v) {
        int step = Math.round(v * 50.0F);
        if (wheelTex == null) {
            wheelTex = new net.minecraft.client.renderer.texture.DynamicTexture(() -> "ryclient color wheel", 105, 105, false);
            net.minecraft.client.Minecraft.getInstance().getTextureManager().register(WHEEL_ID, wheelTex);
        }
        if (step != wheelV) {
            wheelV = step;
            com.mojang.blaze3d.platform.NativeImage img = wheelTex.getPixels();
            float val = step / 50.0F;
            for (int py = 0; py < 105; py++) {
                for (int px = 0; px < 105; px++) {
                    double dx = px - 52;
                    double dy = py - 52;
                    double d = Math.sqrt(dx * dx + dy * dy);
                    int c = 0;
                    if (d <= 52.5) {
                        float hue = (float) Math.toDegrees(Math.atan2(dy, dx));
                        int alpha = d > 51.5 ? 128 : 255;
                        c = alpha << 24 | Theme.hsv(hue, (float) Math.min(1.0, d / 52.0), val);
                    }
                    img.setPixel(px, py, c);
                }
            }
            wheelTex.upload();
        }
        return WHEEL_ID;
    }

    /** The same cached colour wheel, drawn as one image centred on (cx, cy) with radius r. */
    public static void drawWheel(GuiGraphicsExtractor g, int cx, int cy, int r, float v) {
        int d = r * 2 + 1;
        g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, wheel(v), cx - r, cy - r, 0.0F, 0.0F, d, d, 105, 105, 105, 105);
    }

    private int argb() {
        return Math.round(this.a * 255.0F) << 24 | Theme.hsv(this.h, this.s, this.v);
    }

    private int cx() {
        return this.x + 75;
    }

    private int cy() {
        return this.y + 18 + 52;
    }

    private int barY(int var1) {
        return this.cy() + 52 + 10 + var1 * 16;
    }

    public boolean contains(double var1, double var3) {
        return var1 >= this.x && var1 < this.x + 150 && var3 >= this.y && var3 < this.y + 196;
    }

    public void draw(GuiGraphicsExtractor var1, Font var2) {
        GuiUtil.roundedPanel(var1, this.x - 1, this.y - 1, 152, 198, 9, -267054056, 1090519039);
        var1.text(var2, this.title, this.x + 8, this.y + 6, -724230, false);
        int var3 = this.cx();
        int var4 = this.cy();
        // the wheel is one small image, rebuilt only when brightness changes, then drawn in a single call
        // (drawing it square by square every frame froze the game)
        var1.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, wheel(this.v), var3 - 52, var4 - 52, 0.0F, 0.0F, 105, 105, 105, 105, 105, 105);

        double var18 = Math.toRadians(this.h);
        int var19 = var3 + (int)Math.round(Math.cos(var18) * this.s * 52.0);
        int var10 = var4 + (int)Math.round(Math.sin(var18) * this.s * 52.0);
        GuiUtil.roundedRect(var1, var19 - 4, var10 - 4, 9, 9, 4, -1);
        GuiUtil.roundedRect(var1, var19 - 2, var10 - 2, 5, 5, 2, 0xFF000000 | Theme.hsv(this.h, this.s, this.v));
        int var20 = this.x + 10;
        short var21 = 130;
        int var13 = this.barY(0);

        for (int var14 = 0; var14 < var21; var14 += 5) {
            var1.fill(var20 + var14, var13, var20 + var14 + 5, var13 + 8, 0xFF000000 | Theme.hsv(this.h, this.s, (float)var14 / (var21 - 1)));
        }

        knob(var1, var20 + Math.round(this.v * (var21 - 1)), var13);
        int var22 = this.barY(1);
        Ui.checker(var1, var20, var22, var21, 8);

        for (int var15 = 0; var15 < var21; var15 += 5) {
            var1.fill(
                var20 + var15, var22, var20 + var15 + 5, var22 + 8, Math.round((float)(255 * var15) / (var21 - 1)) << 24 | Theme.hsv(this.h, this.s, this.v)
            );
        }

        knob(var1, var20 + Math.round(this.a * (var21 - 1)), var22);
        int var23 = this.barY(2) + 2;
        Ui.swatch(var1, var20, var23, 22, 12, this.argb());
        String var16 = String.format(Locale.ROOT, "#%08X", this.argb());
        var1.text(var2, var16, var20 + 28, var23 + 2, -724230, false);
        String var17 = Math.round(this.a * 100.0F) + "%";
        var1.text(var2, var17, this.x + 150 - 10 - var2.width(var17), var23 + 2, -6382936, false);
    }

    private static void knob(GuiGraphicsExtractor var0, int var1, int var2) {
        GuiUtil.roundedRect(var0, var1 - 2, var2 - 2, 5, 12, 2, -1);
        var0.fill(var1, var2, var1 + 1, var2 + 8, -14671840);
    }

    public boolean press(double var1, double var3) {
        if (!this.contains(var1, var3)) {
            return false;
        } else {
            double var5 = var1 - this.cx();
            double var7 = var3 - this.cy();
            if (var5 * var5 + var7 * var7 <= 3025.0) {
                this.drag = 1;
            } else if (var3 >= this.barY(0) - 3 && var3 < this.barY(0) + 11) {
                this.drag = 2;
            } else if (var3 >= this.barY(1) - 3 && var3 < this.barY(1) + 11) {
                this.drag = 3;
            } else {
                this.drag = 0;
            }

            this.dragTo(var1, var3);
            return true;
        }
    }

    public void dragTo(double var1, double var3) {
        int var5 = this.x + 10;
        short var6 = 130;
        switch (this.drag) {
            case 1:
                double var7 = var1 - this.cx();
                double var9 = var3 - this.cy();
                this.s = (float)Math.min(1.0, Math.sqrt(var7 * var7 + var9 * var9) / 52.0);
                this.h = ((float)Math.toDegrees(Math.atan2(var9, var7)) + 360.0F) % 360.0F;
                break;
            case 2:
                this.v = (float)Math.max(0.0, Math.min(1.0, (var1 - var5) / (var6 - 1)));
                break;
            case 3:
                this.a = (float)Math.max(0.0, Math.min(1.0, (var1 - var5) / (var6 - 1)));
                break;
            default:
                return;
        }

        this.set.accept(this.argb());
    }

    public boolean dragging() {
        return this.drag != 0;
    }

    public void release() {
        this.drag = 0;
    }
}
