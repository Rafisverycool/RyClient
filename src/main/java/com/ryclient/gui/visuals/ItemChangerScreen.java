package com.ryclient.gui.visuals;

import com.ryclient.RyClient;
import com.ryclient.core.MacroConfig;
import com.ryclient.gui.GuiUtil;
import com.ryclient.gui.Theme;
import com.ryclient.gui.Ui;
import com.ryclient.visuals.ItemChanger;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Item changer: a panel on the left, your hand stays visible on the right so you see every change live.
 * Top: what the held item looks like (search any vanilla item). Below: size, offset and turn of held items.
 */
public class ItemChangerScreen extends Screen {
    private static final int W = 250;
    private final Screen back;
    private final Ui ui = new Ui();
    private final StringBuilder search = new StringBuilder();
    private boolean typing;
    /** Typing a custom name for the held item. */
    private boolean naming;
    private final StringBuilder nameBuf = new StringBuilder();
    private final List<float[]> bars = new ArrayList<>();
    private final List<Consumer<Float>> setters = new ArrayList<>();
    private int dragging = -1;
    private int x;
    private int mx;
    private int my;

    public ItemChangerScreen(Screen back) {
        super(Component.literal("Item changer"));
        this.back = back;
    }

    private static MacroConfig.VisualsCfg v() {
        MacroConfig c = RyClient.config();
        if (c.visuals == null) {
            c.visuals = new MacroConfig.VisualsCfg();
        }
        return c.visuals;
    }

    private static ItemStack held() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player == null ? ItemStack.EMPTY : mc.player.getMainHandItem();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float pt) {
        // no blur/dim: the hand on the right is the preview
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float pt) {
        this.mx = mx;
        this.my = my;
        this.ui.begin();
        this.bars.clear();
        this.setters.clear();
        this.x = 8;
        int w = W;
        MacroConfig.VisualsCfg v = v();
        GuiUtil.roundedPanel(g, this.x - 4, 6, w + 8, this.height - 12, 9, Theme.panel(), 553648127);
        int y = 14;
        g.text(this.font, "Item changer", this.x + 4, y, -724230, false);
        this.ui.toggle(g, "icOn", this.x + w - 32, y - 3, v.itemChanger, () -> {
            v.itemChanger = !v.itemChanger;
            RyClient.config().save();
        });
        y += 14;
        g.text(this.font, "Client side only. Your hand updates live.", this.x + 4, y, -6382936, false);
        y += 16;

        // --- the held item's look
        ItemStack stack = held();
        Ui.card(g, this.x, y, w, 40);
        if (stack.isEmpty()) {
            g.text(this.font, "Hold an item to change its look.", this.x + 8, y + 15, -6382936, false);
        } else {
            g.item(stack, this.x + 6, y + 4);
            String key = ItemChanger.key(stack);
            g.text(this.font, this.font.plainSubstrByWidth(stack.getHoverName().getString(), w - 34), this.x + 28, y + 5, -724230, false);
            String swap = ItemChanger.swapOf(stack);
            String line = swap == null ? key : "looks like " + swap.replace("minecraft:", "");
            g.text(this.font, this.font.plainSubstrByWidth(line, w - 90), this.x + 28, y + 17, swap == null ? -8948865 : Theme.accent(), false);
            if (swap != null) {
                this.ui.button(g, this.font, "icUndo", "Reset", this.x + w - 54, y + 20, 48, 16, mx, my, false, () -> ItemChanger.unswap(held()));
            }
        }
        y += 44;

        // custom name (&&-colour codes)
        if (!stack.isEmpty()) {
            Ui.card(g, this.x, y, w, 46);
            int nx = this.x + 6;
            int nw = w - 12 - 52;
            GuiUtil.roundedRect(g, nx, y + 4, nw, 16, 5, this.naming ? Theme.accent() : 419430399);
            GuiUtil.roundedRect(g, nx + 1, y + 5, nw - 2, 14, 4, Theme.field());
            String cur = this.naming ? this.nameBuf.toString() : ItemChanger.nameOf(stack);
            boolean empty = cur == null || cur.isEmpty();
            String shown = empty && !this.naming ? "Rename (e.g. &&6&&lMy Sword)" : this.font.plainSubstrByWidth(cur == null ? "" : cur, nw - 12, true)
                + (this.naming && System.currentTimeMillis() / 500L % 2L == 0L ? "_" : "");
            g.text(this.font, shown, nx + 5, y + 8, empty && !this.naming ? -8948865 : -724230, false);
            this.ui.hit(nx, y + 4, nw, 16, () -> {
                this.naming = true;
                this.typing = false;
                this.nameBuf.setLength(0);
                String had = ItemChanger.nameOf(held());
                if (had != null) {
                    this.nameBuf.append(had);
                }
            });
            if (ItemChanger.nameOf(stack) != null) {
                this.ui.button(g, this.font, "icUnname", "Reset", this.x + w - 54, y + 4, 48, 16, mx, my, false, () -> {
                    ItemChanger.rename(held(), null);
                    this.naming = false;
                });
            }
            // live preview with the colours applied
            String prev = empty ? stack.getHoverName().getString() : ItemChanger.colorize(cur);
            g.text(this.font, Component.literal("\u00A7r" + prev), nx + 2, y + 25, -1, false);
            g.text(this.font, "&&0-9 / &&a-f colour, &&l bold, &&o italic", nx + 2, y + 36, -8948865, false);
            y += 50;
        }

        // search box
        Ui.card(g, this.x, y, w, 24);
        int fx = this.x + 6;
        GuiUtil.roundedRect(g, fx, y + 4, w - 12, 16, 5, this.typing ? Theme.accent() : 419430399);
        GuiUtil.roundedRect(g, fx + 1, y + 5, w - 14, 14, 4, Theme.field());
        String q = this.search.toString();
        g.text(this.font, q.isEmpty() && !this.typing ? "Look like... (search items)" : this.font.plainSubstrByWidth(q, w - 24, true) + (this.typing && System.currentTimeMillis() / 500L % 2L == 0L ? "_" : ""), fx + 5, y + 8, q.isEmpty() && !this.typing ? -8948865 : -724230, false);
        this.ui.hit(fx, y + 4, w - 12, 16, () -> this.typing = true);
        y += 28;
        if (!q.isBlank()) {
            for (Item it : find(q, 6)) {
                boolean over = Ui.in(mx, my, this.x, y, w, 18);
                GuiUtil.roundedRect(g, this.x, y, w, 18, 5, over ? 553648127 : 218103807);
                g.item(new ItemStack(it), this.x + 3, y + 1);
                g.text(this.font, this.font.plainSubstrByWidth(name(it), w - 30), this.x + 24, y + 5, -724230, false);
                this.ui.hit(this.x, y, w, 18, () -> {
                    if (ItemChanger.swap(held(), BuiltInRegistries.ITEM.getKey(it).toString())) {
                        this.search.setLength(0);
                        this.typing = false;
                    }
                });
                y += 20;
            }
        }
        y += 6;

        // --- held item transform
        g.text(this.font, "HELD ITEM", this.x + 4, y, -8948865, false);
        this.ui.button(g, this.font, "icReset", "Reset all", this.x + w - 62, y - 4, 58, 16, mx, my, false, ItemChanger::resetHand);
        y += 14;
        y = this.slider(g, "Width", v.handWidth, 0.1F, 3.0F, f -> v.handWidth = f, y, "x");
        y = this.slider(g, "Height", v.handHeight, 0.1F, 3.0F, f -> v.handHeight = f, y, "x");
        y = this.slider(g, "Depth", v.handDepth, 0.1F, 3.0F, f -> v.handDepth = f, y, "x");
        y = this.slider(g, "Left / right", v.handX, -1.0F, 1.0F, f -> v.handX = f, y, "");
        y = this.slider(g, "Up / down", v.handY, -1.0F, 1.0F, f -> v.handY = f, y, "");
        y = this.slider(g, "Forward / back", v.handZ, -1.0F, 1.0F, f -> v.handZ = f, y, "");
        y = this.slider(g, "Pitch", v.handPitch, -180.0F, 180.0F, f -> v.handPitch = f, y, "°");
        y = this.slider(g, "Yaw", v.handYaw, -180.0F, 180.0F, f -> v.handYaw = f, y, "°");
        y = this.slider(g, "Roll", v.handRoll, -180.0F, 180.0F, f -> v.handRoll = f, y, "°");

        // --- swing (visual only)
        y += 6;
        g.text(this.font, "SWING", this.x + 4, y, -8948865, false);
        y += 14;
        Ui.card(g, this.x, y, w, 22);
        g.text(this.font, "No swing", this.x + 6, y + 7, -724230, false);
        this.ui.toggle(g, "icNoSwing", this.x + w / 2 - 34, y + 4, v.noSwing, () -> {
            v.noSwing = !v.noSwing;
            RyClient.config().save();
        });
        g.text(this.font, "Swing speed", this.x + w / 2 + 6, y + 7, -724230, false);
        this.ui.toggle(g, "icSwingOn", this.x + w - 32, y + 4, v.customSwing, () -> {
            v.customSwing = !v.customSwing;
            RyClient.config().save();
        });
        y += 24;
        if (v.customSwing && !v.noSwing) {
            this.slider(g, "Swing time", v.swingTicks, 1.0F, 20.0F, f -> v.swingTicks = Math.round(f), y, " ticks");
        }
        super.extractRenderState(g, mx, my, pt);
    }

    private int slider(GuiGraphicsExtractor g, String name, float val, float lo, float hi, Consumer<Float> set, int y, String unit) {
        int w = W;
        Ui.card(g, this.x, y, w, 22);
        g.text(this.font, name, this.x + 6, y + 7, -724230, false);
        String shown = unit.equals("°") || unit.equals(" ticks") ? Math.round(val) + unit : String.format(Locale.ROOT, "%.2f", val) + unit;
        g.text(this.font, shown, this.x + w - 6 - this.font.width(shown), y + 7, -6382936, false);
        int bx = this.x + 88;
        int bw = w - 88 - 46;
        float t = (val - lo) / (hi - lo);
        GuiUtil.roundedRect(g, bx, y + 9, bw, 4, 2, 419430399);
        GuiUtil.roundedRect(g, bx, y + 9, Math.max(4, (int) (bw * t)), 4, 2, Theme.accent());
        int kx = bx + (int) (bw * t) - 3;
        GuiUtil.roundedRect(g, kx, y + 6, 7, 10, 3, -724230);
        this.bars.add(new float[]{bx, y, bw, 22, lo, hi});
        this.setters.add(set);
        return y + 24;
    }

    private void drag(int i, double mouseX) {
        float[] b = this.bars.get(i);
        float t = (float) Math.clamp((mouseX - b[0]) / b[2], 0.0, 1.0);
        float f = b[4] + (b[5] - b[4]) * t;
        float step = b[5] - b[4] > 100.0F ? 1.0F : 0.01F;
        f = Math.round(f / step) * step;
        // snap to the default when close
        float def = b[4] < 0.0F ? 0.0F : 1.0F;
        if (Math.abs(f - def) < (b[5] - b[4]) * 0.015F) {
            f = def;
        }
        this.setters.get(i).accept(f);
    }

    private static final java.util.Map<Item, String> NAMES = new java.util.HashMap<>();

    private static String name(Item it) {
        return NAMES.computeIfAbsent(it, i -> i.getDefaultInstance().getHoverName().getString());
    }

    private static List<Item> find(String q, int max) {
        String s = q.toLowerCase(Locale.ROOT).trim();
        List<Item> starts = new ArrayList<>();
        List<Item> has = new ArrayList<>();
        for (Item it : BuiltInRegistries.ITEM) {
            if (it == Items.AIR) {
                continue;
            }
            String n = name(it).toLowerCase(Locale.ROOT);
            String p = BuiltInRegistries.ITEM.getKey(it).getPath();
            if (n.startsWith(s) || p.startsWith(s.replace(' ', '_'))) {
                starts.add(it);
            } else if (n.contains(s) || p.contains(s.replace(' ', '_'))) {
                has.add(it);
            }
            if (starts.size() >= max) {
                break;
            }
        }
        starts.addAll(has);
        return starts.subList(0, Math.min(max, starts.size()));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean dbl) {
        for (int i = 0; i < this.bars.size(); i++) {
            float[] b = this.bars.get(i);
            if (e.x() >= b[0] - 4 && e.x() <= b[0] + b[2] + 4 && e.y() >= b[1] && e.y() <= b[1] + b[3]) {
                this.dragging = i;
                this.drag(i, e.x());
                return true;
            }
        }
        boolean wasTyping = this.typing || this.naming;
        if (this.naming) {
            ItemChanger.rename(held(), this.nameBuf.toString());
        }
        this.typing = false;
        this.naming = false;
        if (this.ui.click(e.x(), e.y())) {
            return true;
        }
        return wasTyping || super.mouseClicked(e, dbl);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
        if (this.dragging >= 0 && this.dragging < this.bars.size()) {
            this.drag(this.dragging, e.x());
            return true;
        }
        return super.mouseDragged(e, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent e) {
        if (this.dragging >= 0) {
            this.dragging = -1;
            RyClient.config().save();
            return true;
        }
        return super.mouseReleased(e);
    }

    @Override
    public boolean charTyped(CharacterEvent e) {
        if (this.naming) {
            if (this.nameBuf.length() < 64) {
                this.nameBuf.append(e.codepointAsString());
            }
            return true;
        }
        if (this.typing) {
            this.search.append(e.codepointAsString());
            return true;
        }
        return super.charTyped(e);
    }

    @Override
    public boolean keyPressed(KeyEvent e) {
        if (this.naming) {
            int k = e.key();
            if (k == com.mojang.blaze3d.platform.InputConstants.KEY_BACKSPACE && !this.nameBuf.isEmpty()) {
                this.nameBuf.setLength(this.nameBuf.length() - 1);
            } else if (k == com.mojang.blaze3d.platform.InputConstants.KEY_RETURN) {
                ItemChanger.rename(held(), this.nameBuf.toString());
                this.naming = false;
            } else if (k == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE) {
                this.naming = false;
            }
            return true;
        }
        if (this.typing) {
            if (e.key() == com.mojang.blaze3d.platform.InputConstants.KEY_BACKSPACE && !this.search.isEmpty()) {
                this.search.setLength(this.search.length() - 1);
                return true;
            }
            if (e.key() == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE) {
                this.typing = false;
                return true;
            }
            if (e.key() == com.mojang.blaze3d.platform.InputConstants.KEY_RETURN) {
                List<Item> hit = find(this.search.toString(), 1);
                if (!hit.isEmpty() && ItemChanger.swap(held(), BuiltInRegistries.ITEM.getKey(hit.get(0)).toString())) {
                    this.search.setLength(0);
                    this.typing = false;
                }
                return true;
            }
            return true;
        }
        return super.keyPressed(e);
    }

    @Override
    public void onClose() {
        RyClient.config().save();
        Minecraft.getInstance().gui.setScreen(this.back);
    }
}
