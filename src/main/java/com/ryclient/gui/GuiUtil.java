package com.ryclient.gui;

import com.ryclient.RyClient;
import com.ryclient.altar.calc.DragonCalc;
import com.ryclient.core.MacroConfig;
import com.ryclient.render.BigItemState;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.TextInputManager;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.item.TrackingItemStackRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import org.joml.Matrix3x2fStack;
import org.joml.Vector2f;

public final class GuiUtil {
    private static final Map<Integer, Identifier> CIRCLES = new HashMap<>();
    private static final Map<String, Integer> SET_COLORS = Map.of(
        "Young",
        14542064,
        "Old",
        15787690,
        "Strong",
        14717977,
        "Unstable",
        11670243,
        "Wise",
        2748649,
        "Protector",
        10065803,
        "Superior",
        15916817,
        "Holy",
        4706631
    );
    private static final Map<String, ItemStack> CACHE = new HashMap<>();
    public static final ItemStack FRAGMENT = new ItemStack(Items.PRISMARINE_SHARD);
    public static final ItemStack COINS = new ItemStack(Items.GOLD_NUGGET);
    public static final ItemStack ESSENCE = new ItemStack(Items.DRAGON_BREATH);
    public static final ItemStack EYE = new ItemStack(Items.ENDER_EYE);
    public static final ItemStack RESIDUE = new ItemStack(Items.GLOWSTONE_DUST);
    public static final ItemStack HORN = new ItemStack(Items.BONE);
    public static final ItemStack CLAW = new ItemStack(Items.FLINT);
    public static final ItemStack OTHER = new ItemStack(Items.PAPER);
    private static Field renderStateField;
    private static Field scissorField;
    private static Method peekMethod;
    private static boolean bigItemsBroken;

    private GuiUtil() {
    }

    private static int radius(int var0, int var1, int var2) {
        MacroConfig var3 = RyClient.config();
        if (var3 != null && var3.roundness != 100) {
            var0 = Math.round(var0 * Math.max(0, Math.min(200, var3.roundness)) / 100.0F);
        }

        return Math.max(0, Math.min(var0, Math.min(var1, var2) / 2));
    }

    private static double guiScale() {
        return GuiScale.devicePerUnit();
    }

    private static int withAlpha(int var0, float var1) {
        int var2 = Math.round((var0 >>> 24) * var1);
        return var2 << 24 | var0 & 16777215;
    }

    private static Identifier circle(int var0) {
        return CIRCLES.computeIfAbsent(var0, var0x -> {
            int var1 = var0x * 2;
            NativeImage var2 = new NativeImage(var1, var1, true);

            for (int var3 = 0; var3 < var1; var3++) {
                for (int var4 = 0; var4 < var1; var4++) {
                    double var5 = var4 + 0.5 - var0x.intValue();
                    double var7 = var3 + 0.5 - var0x.intValue();
                    double var9 = Math.max(0.0, Math.min(1.0, var0x.intValue() - Math.sqrt(var5 * var5 + var7 * var7) + 0.5));
                    var2.setPixel(var4, var3, (int)Math.round(var9 * 255.0) << 24 | 16777215);
                }
            }

            Identifier var11 = Identifier.fromNamespaceAndPath("ryclient", "circle_" + var0x);
            Minecraft.getInstance().getTextureManager().register(var11, new DynamicTexture(() -> "ryclient circle " + var0x, var2));
            return var11;
        });
    }

    public static void roundedRect(GuiGraphicsExtractor var0, int var1, int var2, int var3, int var4, int var5, int var6) {
        if (var3 > 0 && var4 > 0 && var6 >>> 24 != 0) {
            var5 = radius(var5, var3, var4);
            if (var5 <= 0) {
                var0.fill(var1, var2, var1 + var3, var2 + var4, var6);
            } else {
                shape(var0, var1, var2, var3, var4, var5, var6, var6, false);
            }
        }
    }

    /**
     * A rounded rectangle placed to the screen pixel rather than the GUI pixel, for things that slide (switch knobs,
     * selection pills) so they glide smoothly instead of stepping a whole GUI pixel at a time.
     */
    public static void roundedRectF(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, int color) {
        if (w <= 0.0F || h <= 0.0F || color >>> 24 == 0) {
            return;
        }
        int rr = radius(Math.round(r), Math.max(1, Math.round(w)), Math.max(1, Math.round(h)));
        double s = guiScale();
        int x0 = (int) Math.round(x * s);
        int y0 = (int) Math.round(y * s);
        int x1 = (int) Math.round((x + w) * s);
        int y1 = (int) Math.round((y + h) * s);
        Matrix3x2fStack pose = g.pose();
        pose.pushMatrix();
        pose.scale((float) (1.0 / s), (float) (1.0 / s));
        if (rr <= 0) {
            g.fill(x0, y0, x1, y1, color);
        } else {
            shapePx(g, x0, y0, x1 - x0, y1 - y0, Math.max(1, Math.min((int) Math.round(rr * s), Math.min(x1 - x0, y1 - y0) / 2)), color, color, false);
        }
        pose.popMatrix();
    }

    /** A line exactly one screen pixel tall, whatever the GUI scale: crisp dividers. */
    public static void hairline(GuiGraphicsExtractor g, int x0, int x1, int y, int color) {
        double s = guiScale();
        Matrix3x2fStack pose = g.pose();
        pose.pushMatrix();
        pose.scale((float) (1.0 / s), (float) (1.0 / s));
        int py = (int) Math.round(y * s);
        g.fill((int) Math.round(x0 * s), py, (int) Math.round(x1 * s), py + 1, color);
        pose.popMatrix();
    }

    private static void shape(GuiGraphicsExtractor var0, int var1, int var2, int var3, int var4, int var5, int var6, int var7, boolean var8) {
        double var9 = guiScale();
        Matrix3x2fStack var11 = var0.pose();
        var11.pushMatrix();
        var11.scale((float)(1.0 / var9), (float)(1.0 / var9));
        int var12 = (int)Math.round(var1 * var9);
        int var13 = (int)Math.round(var2 * var9);
        int var14 = (int)Math.round(var3 * var9);
        int var15 = (int)Math.round(var4 * var9);
        int var16 = Math.max(1, (int)Math.round(var5 * var9));
        shapePx(var0, var12, var13, var14, var15, var16, var6, var7, var8);
        var11.popMatrix();
    }

    /** The corners and body of a rounded rectangle, in screen pixels (the pose is already 1:1). */
    private static void shapePx(GuiGraphicsExtractor var0, int var12, int var13, int var14, int var15, int var16, int var6, int var7, boolean var8) {
        Identifier var17 = circle(var16);
        RenderPipeline var18 = RenderPipelines.GUI_TEXTURED;
        int var19 = 2 * var16;
        var0.blit(var18, var17, var12, var13, 0.0F, 0.0F, var16, var16, var19, var19, var6);
        var0.blit(var18, var17, var12, var13 + var15 - var16, 0.0F, var16, var16, var16, var19, var19, var6);
        var0.blit(var18, var17, var12 + var14 - var16, var13, var16, 0.0F, var16, var16, var19, var19, var7);
        var0.blit(var18, var17, var12 + var14 - var16, var13 + var15 - var16, var16, var16, var16, var16, var19, var19, var7);
        if (var15 > 2 * var16) {
            var0.fill(var12, var13 + var16, var12 + var16, var13 + var15 - var16, var6);
            var0.fill(var12 + var14 - var16, var13 + var16, var12 + var14, var13 + var15 - var16, var7);
        }

        if (!var8 && var14 > 2 * var16) {
            var0.fill(var12 + var16, var13, var12 + var14 - var16, var13 + var15, var6);
        }
    }

    public static void accentRect(GuiGraphicsExtractor var0, int var1, int var2, int var3, int var4, int var5) {
        accentRect(var0, var1, var2, var3, var4, var5, 255);
    }

    public static void accentRect(GuiGraphicsExtractor var0, int var1, int var2, int var3, int var4, int var5, int var6) {
        if (Theme.gradient() && var3 >= 3) {
            var5 = radius(var5, var3, var4);
            if (var5 <= 0) {
                for (int var9 = 0; var9 < var3; var9++) {
                    var0.fill(var1 + var9, var2, var1 + var9 + 1, var2 + var4, Theme.accentAt((float)var9 / (var3 - 1), var6));
                }
            } else {
                for (int var7 = var5; var7 < var3 - var5; var7 += 2) {
                    var0.fill(var1 + var7, var2, var1 + Math.min(var7 + 2, var3 - var5), var2 + var4, Theme.accentAt((float)var7 / (var3 - 1), var6));
                }

                shape(var0, var1, var2, var3, var4, var5, Theme.accentAt(0.0F, var6), Theme.accentAt(1.0F, var6), true);
            }
        } else {
            roundedRect(var0, var1, var2, var3, var4, var5, Theme.accent(var6));
        }
    }

    public static void clickSound() {
        MacroConfig var0 = RyClient.config();
        if (var0 == null || var0.clickSounds) {
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }

    /**
     * A filled panel. The old style drew {@code border} as a 1px outline; outlines are gone now, so a strong border
     * colour (used to mark a selected card) only tints the fill instead.
     */
    public static void roundedPanel(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, int fill, int border) {
        int fillA = fill >>> 24;
        int borderA = border >>> 24;
        int color = fill;
        if (borderA >= 0xC0 && (border & 0xFFFFFF) != (fill & 0xFFFFFF)) {
            color = Math.max(fillA, 0x40) << 24 | Ui.blend(fill, border, 0.22F) & 0xFFFFFF;
        }
        roundedRect(g, x, y, w, h, r, color);
    }

    public static ItemStack armorIcon(String var0, String var1) {
        return CACHE.computeIfAbsent(var0 + " " + var1, var2 -> {
            Item var3 = switch (var1) {
                case "Helmet" -> Items.LEATHER_HELMET;
                case "Chestplate" -> Items.LEATHER_CHESTPLATE;
                case "Leggings" -> Items.LEATHER_LEGGINGS;
                default -> Items.LEATHER_BOOTS;
            };
            ItemStack var4 = new ItemStack(var3);
            var4.set(DataComponents.DYED_COLOR, new DyedItemColor(SET_COLORS.getOrDefault(var0, 16777215)));
            return var4;
        });
    }

    public static ItemStack iconFor(String var0) {
        String var1 = var0.toLowerCase(Locale.ROOT);
        if (var1.contains("essence")) {
            return ESSENCE;
        } else if (var1.contains("fragment")) {
            return FRAGMENT;
        } else if (var1.contains("residue")) {
            return RESIDUE;
        } else if (var1.contains("summoning eye")) {
            return EYE;
        } else if (var1.contains("horn")) {
            return HORN;
        } else if (var1.contains("claw")) {
            return CLAW;
        } else {
            for (String var5 : DragonCalc.TYPES) {
                if (var1.contains(var5.toLowerCase(Locale.ROOT))) {
                    for (String var9 : DragonCalc.PIECES) {
                        if (var1.contains(var9.toLowerCase(Locale.ROOT))) {
                            return armorIcon(var5, var9);
                        }
                    }
                }
            }

            return OTHER;
        }
    }

    public static ItemStack boots() {
        return armorIcon("Young", "Boots");
    }

    public static void textInput(Object var0, boolean var1) {
        TextInputManager var2 = Minecraft.getInstance().textInputManager();
        if (var1) {
            var2.startTextInput(var0);
        } else {
            var2.stopTextInput(var0);
        }
    }

    private static GuiRenderState renderState(GuiGraphicsExtractor var0) throws ReflectiveOperationException {
        if (renderStateField == null) {
            renderStateField = GuiGraphicsExtractor.class.getDeclaredField("guiRenderState");
            renderStateField.setAccessible(true);
        }

        return (GuiRenderState)renderStateField.get(var0);
    }

    private static ScreenRectangle scissor(GuiGraphicsExtractor var0) {
        try {
            if (scissorField == null) {
                scissorField = GuiGraphicsExtractor.class.getDeclaredField("scissorStack");
                scissorField.setAccessible(true);
            }

            Object var1 = scissorField.get(var0);
            if (peekMethod == null) {
                peekMethod = var1.getClass().getDeclaredMethod("peek");
                peekMethod.setAccessible(true);
            }

            return (ScreenRectangle)peekMethod.invoke(var1);
        } catch (ReflectiveOperationException var21) {
            return null;
        }
    }

    public static void item(GuiGraphicsExtractor var0, ItemStack var1, int var2, int var3, float var4) {
        if (var1 != null && !var1.isEmpty()) {
            Matrix3x2fStack var5 = var0.pose();
            float var6 = (float)Math.hypot(var5.m00(), var5.m01());
            if (!(var4 * var6 <= 17.0F) && !bigItemsBroken) {
                try {
                    Minecraft var7 = Minecraft.getInstance();
                    TrackingItemStackRenderState var8 = new TrackingItemStackRenderState();
                    var7.getItemModelResolver().updateForTopItem(var8, var1, ItemDisplayContext.GUI, var7.level, var7.player, 0);
                    Vector2f var9 = var5.transformPosition(new Vector2f(var2, var3));
                    float var10 = var4 * var6;
                    int var11 = Math.round(var9.x);
                    int var12 = Math.round(var9.y);
                    int var13 = Math.max(1, Math.round(var10));
                    ScreenRectangle var14 = scissor(var0);
                    ScreenRectangle var15 = PictureInPictureRenderState.getBounds(var11, var12, var11 + var13, var12 + var13, var14);
                    renderState(var0).addPicturesInPictureState(new BigItemState(var8, var11, var12, var11 + var13, var12 + var13, var13, var14, var15));
                } catch (Exception var161) {
                    bigItemsBroken = true;
                    RyClient.LOGGER.warn("Sharp item drawing unavailable, using normal items", var161);
                    item(var0, var1, var2, var3, var4);
                }
            } else {
                var5.pushMatrix();
                var5.translate(var2, var3);
                var5.scale(var4 / 16.0F, var4 / 16.0F);
                var0.item(var1, 0, 0);
                var5.popMatrix();
            }
        }
    }

    public static void entity(GuiGraphicsExtractor var0, int var1, int var2, int var3, int var4, int var5, int var6, int var7, LivingEntity var8) {
        Matrix3x2fStack var9 = var0.pose();
        float var10 = (float)Math.hypot(var9.m00(), var9.m01());
        Vector2f var11 = var9.transformPosition(new Vector2f(var1, var2));
        Vector2f var12 = var9.transformPosition(new Vector2f(var1 + var3, var2 + var4));
        Vector2f var13 = var9.transformPosition(new Vector2f(var6, var7));
        var9.pushMatrix();
        var9.identity();
        InventoryScreen.extractEntityInInventoryFollowsMouse(
            var0,
            Math.round(var11.x),
            Math.round(var11.y),
            Math.round(var12.x),
            Math.round(var12.y),
            Math.max(8, Math.round(var5 * var10)),
            0.0625F,
            Math.round(var13.x),
            Math.round(var13.y),
            var8
        );
        var9.popMatrix();
    }
}
