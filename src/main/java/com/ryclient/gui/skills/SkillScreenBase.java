package com.ryclient.gui.skills;

import com.ryclient.gui.Theme;
import com.ryclient.fish.AutoFishClient;
import com.ryclient.fish.config.ModConfig;
import com.ryclient.fish.core.AutomationController;
import com.ryclient.gui.BrowserScreen;
import com.ryclient.gui.GuiUtil;
import com.ryclient.gui.Tabs;
import com.ryclient.gui.Ui;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import org.joml.Matrix3x2fStack;

/** Shared state and widgets for the skills screen: folds, toggles, sliders, dropdowns and text rows. */
public abstract class SkillScreenBase extends BrowserScreen {
    SkillScreenBase(Component title, Tabs.Tab tab) {
        super(title, tab);
    }

    final Ui ui = new Ui();
    int left;
    int top;
    int w;
    int h;
    int catW;
    int cx;
    int cw;
    int viewTop;
    int viewBottom;
    int scroll;
    int contentH;
    static final String[] FISH_SECTIONS = new String[]{"Overview", "Fishing", "Combat", "Rotations", "Safety", "HUD", "Sounds"};
    static final String[] FISH_FEATURES = new String[]{null, "fFish", "fCombat", "fRot", "fSafety", "fHud", "fSounds"};
    static final String[] ROT_SECTIONS = new String[]{"Speed", "Feel", "Self-learning", "Blatant", "Walking", "Etherwarp travel", "Travel modes"};
    static final String[] ROT_FEATURES = new String[]{null, "rFeel", "rLearnF", "rBlat", "rWalk", "rEther", "rTravel"};
    static final String[] MINE_SECTIONS = new String[]{
        "Overview", "Nuker", "Rotations", "Movement", "Mining QoL"
    };
    static final String[] MINE_FEATURES = new String[]{null, "mNukeF", "mRot", "mWalk", "mQol"};
    static final String[] FORAGE_SECTIONS = new String[]{"Overview", "Custom route", "Trees", "Selected trees", "Throw axe", "Moving", "Stopping"};
    static final String[] FORAGE_FEATURES = new String[]{null, "foRouteF", "foTreesF", "foListF", "foThrowS", "foMoveS", "foStopS"};
    static final String[] FIGHT_SECTIONS = new String[]{"Overview", "Which mobs", "Fighting", "Rotations"};
    static final String[] FIGHT_FEATURES = new String[]{null, "kWhich", "kHow", "kRot"};
    static final String[] HUNT_SECTIONS = new String[]{"Overview", "Mudworm", "Lushlilac", "Lushlilac route", "Etherwarp", "Rotations", "Auto Catch"};
    static final String[] HUNT_FEATURES = new String[]{null, "hMud", "hLilac", "hRoute", "hEther", "hRot", "hCatch"};
    static final String[] CATCH_SECTIONS = new String[]{"Overview", "Mobs", "Catching", "Rotations", "Helpers"};
    static final String[] CATCH_FEATURES = new String[]{null, "cMobs", "cHow", "cRot", "cHelp"};
    static final String[] SAFE_SECTIONS = new String[]{"When one goes off", "You", "Macro", "Server", "Players", "Chat"};
    static final String[] SAFE_FEATURES = new String[]{null, null, null, null, null, null};
    boolean safe;
    boolean forage;
    boolean mine;
    boolean rot;
    boolean hunt;
    boolean katch;
    boolean fight;
    String[] SECTIONS;
    String[] FEATURES;
    int[] sectionY;
    int pmx;
    int pmy;
    int clipTop;
    int clipBot;
    final Map<String, Integer> foldH = new HashMap<>();
    static final Set<String> OPEN = new HashSet<>();
    /** Mining Mode last drawn, so its settings open when you switch mode. */
    static int lastMineMode = -1;
    static final SkillsScreen.Unit WHOLE = new SkillsScreen.Unit(1.0, "", 0);
    static final SkillsScreen.Unit MS = new SkillsScreen.Unit(50.0, " ms", 0);
    static final SkillsScreen.Unit SEC = new SkillsScreen.Unit(0.05, " s", 0);
    static final SkillsScreen.Unit BL = new SkillsScreen.Unit(1.0, " bl", 2);
    static final SkillsScreen.Unit HEART = new SkillsScreen.Unit(0.5, " ❤", 1);
    static final SkillsScreen.Unit PCT = new SkillsScreen.Unit(1.0, "%", 0);
    static final SkillsScreen.Unit CPS = new SkillsScreen.Unit(1.0, " cps", 1);
    int dragX;
    int dragW;
    double dragMin;
    double dragMax;
    double dragStep;
    DoubleConsumer dragSet;
    String editId;
    final StringBuilder editBuf = new StringBuilder();
    double editMin;
    double editMax;
    double editStep;
    SkillsScreen.Unit editUnit;
    DoubleConsumer editSet;
    Consumer<String> editText;
    double clickX;
    boolean textOn;
    String listening;
    IntConsumer listenSet;
    static final SkillsScreen.Unit TIMES = new SkillsScreen.Unit(0.01, "×", 2);
    static final String[] KILL_MODES = new String[]{"Ability (look at target)", "Wither impact", "Melee"};
    static final String[] KILL_SHORT = new String[]{"Ability", "Wither impact", "Melee"};
    static final String[] BITE_MODES = new String[]{
        "Smart (combine signals)", "\"!\" marker only", "Biting flag only", "Splash sound only", "Bobber motion only"
    };
    static final String[] COLOUR_SHORT = new String[]{"Blue", "Green", "Gray"};
    static final String[] COLOUR_OPTS = new String[]{
        "Blue (light blue wool)", "Green (prismarine, prismarine bricks)", "Gray (gray wool, cyan terracotta)"
    };
    static final SkillsScreen.Unit BLOCKS_U = new SkillsScreen.Unit(1.0, " bl", 0);
    static final SkillsScreen.Unit PX_1 = new SkillsScreen.Unit(1.0, " px", 1);
    static final SkillsScreen.Unit SECS = new SkillsScreen.Unit(1.0, " s", 0);
    static final SkillsScreen.Unit MILLIS = new SkillsScreen.Unit(1.0, " ms", 0);
    static final SkillsScreen.Unit MINS = new SkillsScreen.Unit(1.0, " min", 0);
    static final SkillsScreen.Unit BL1 = new SkillsScreen.Unit(1.0, " bl", 1);
    static final String[] MINE_STYLES = new String[]{"Self-learning (copies how you mine)", "Default"};
    static final String[] MODE_OPTS = new String[]{"Mithril", "Custom blocks", "Commissions", "Route", "Excavator"};
    static List<Block> ALL_BLOCKS;
    static final String SEARCH_ID = "mBlkSearch";
    static final int[] SWATCHES = new int[]{7268264, 6333946, 10980346, 16020150, 16281969, 16486972, 16436245, 16777215};
    static final int DANGER = -46518;
    static final String BLATANT_WARNING = "Blatant rotations snap your camera straight onto each target in a single frame. No real player turns like that: it is about the easiest thing for an anticheat, or staff spectating you, to spot. Expect a much higher chance of a ban. Macros of any kind are against Hypixel's rules, and this makes yours obvious. Don't use it on an account you care about. You've been warned.";
    String openDrop;
    String dragId;
    DoubleConsumer editLo;
    DoubleConsumer editHi;

    static ModConfig cfg() {
        return ModConfig.get();
    }

    static void save() {
        ModConfig.get().save();
    }

    static AutomationController ctl() {
        return AutoFishClient.controller();
    }

    int maxScroll() {
        return Math.max(0, this.contentH + 10 - (this.viewBottom - this.viewTop));
    }

    List<String> searchList;

    int fold(GuiGraphicsExtractor var1, String var2, String var3, String var4, boolean var5, int var6, SkillsScreen.Body var7) {
        return this.fold(var1, var2, var3, var4, var5, var6, var7, false);
    }

    /** Sections with nothing matching the search (key: section | search), hidden while that search is typed. */
    private static final java.util.Set<String> NO_MATCH = new java.util.HashSet<>();

    int fold(GuiGraphicsExtractor var1, String var2, String var3, String var4, boolean var5, int var6, SkillsScreen.Body var7, boolean var8) {
        boolean srch = BrowserScreen.searching();
        boolean titleHit = srch && BrowserScreen.hit(var3); // the section's own name matches: show all of it
        String nmKey = var2 + "|" + BrowserScreen.query();
        if (srch && !titleHit && NO_MATCH.contains(nmKey)) {
            return var6; // nothing in it has the words: leave the whole section out
        }
        float var9 = this.ui.tween("dd:" + var2, OPEN.contains(var2) || BrowserScreen.searching(), 240);
        int var10 = this.foldH.getOrDefault(var2, 0);
        int var11 = 26 + Math.round((var10 + 4) * var9);
        // Measure once before skipping a fully clipped section. Recheck on reveal.
        if (!srch && (var9==0 || var9==1 && foldH.containsKey(var2)) && (var6>=clipBot || var6+var11<=clipTop))
            return var6+var11;
        if (var8) {
            GuiUtil.roundedPanel(var1, this.cx, var6, this.cw, var11, 7, 1077936128, -1593882038);
        } else {
            Ui.card(var1, this.cx, var6, this.cw, var11);
        }

        boolean var12 = Ui.in(this.pmx, this.pmy, this.cx, var6, this.cw, 26);
        float hov = this.ui.ease("ddh:" + var2, var12 ? 1.0F : 0.0F);
        if (hov > 0.01F) {
            int hc = var8 ? 419383882 : 285212671;
            GuiUtil.roundedRect(var1, this.cx + 2, var6 + 2, this.cw - 4, 22, 6, Math.round((hc >>> 24) * hov) << 24 | hc & 0xFFFFFF);
        }

        com.ryclient.gui.render.Icons.draw(var1, com.ryclient.gui.render.Icons.forSection(var3), this.cx + 10, var6 + 8, 10,
            var8 ? -46518 : Ui.blend(-6382936, Theme.accent(), Math.max(var9, hov)));
        var1.text(this.font, var8 ? "⚠ " + var3 : var3, this.cx + 26, var6 + 9, var8 ? -46518 : -724230, false);
        Ui.chevron(var1, this.cx + this.cw - 18, var6 + 9, 8, Ui.blend(-6382936, -724230, hov), var9, true);
        this.ui.hit(this.cx, var6, this.cw, 26, () -> {
            if (!OPEN.remove(var2)) {
                OPEN.add(var2);
            }
        });
        if (var4 != null) {
            int var13 = this.font.width(var4) + 10;
            int var14 = this.cx + this.cw - 26 - var13;
            GuiUtil.roundedRect(var1, var14, var6 + 6, var13, 14, 7, var8 && var5 ? -1866457056 : (var5 ? Theme.accent(96) : 419430399));
            var1.text(this.font, var4, var14 + 5, var6 + 9, var5 ? -724230 : -6382936, false);
        }

        if (var9 < 0.01F) {
            return var6 + var11;
        } else {
            int var18 = this.clipTop;
            int var19 = this.clipBot;
            this.clipTop = Math.max(var18, var6 + 26);
            this.clipBot = Math.max(this.clipTop, Math.min(var19, var6 + var11));
            var1.enableScissor(this.cx, this.clipTop, this.cx + this.cw, this.clipBot);
            this.ui.clip(this.clipTop, this.clipBot);
            int var15 = this.cx;
            int var16 = this.cw;
            this.cx += 8;
            this.cw -= 16;
            int before = BrowserScreen.matched;
            if (titleHit) {
                BrowserScreen.suspend++;
            }
            int var17;
            try {
                var17 = var7.draw(var6 + 28);
            } finally {
                if (titleHit) {
                    BrowserScreen.suspend--;
                }
            }
            if (srch && !titleHit && BrowserScreen.matched == before) {
                if (NO_MATCH.size() > 500) {
                    NO_MATCH.clear();
                }
                NO_MATCH.add(nmKey);
            }
            this.cx = var15;
            this.cw = var16;
            this.foldH.put(var2, var17 - (var6 + 28));
            var1.disableScissor();
            this.clipTop = var18;
            this.clipBot = var19;
            this.ui.clip(var18, var19);
            return var6 + var11;
        }
    }

    int disclaimer(GuiGraphicsExtractor var1, String var2, String var3, int var4) {
        List<String> var5 = this.wrap(var3, this.cw - 24);
        int var6 = 30 + var5.size() * 10 + 8;
        GuiUtil.roundedPanel(var1, this.cx, var4, this.cw, var6, 7, 1884291072, -46518);
        var1.pose().pushMatrix();
        var1.pose().translate(this.cx + 12, var4 + 8);
        var1.pose().scale(1.5F, 1.5F);
        var1.text(this.font, "⚠ " + var2, 0, 0, -46518, false);
        var1.pose().popMatrix();
        int var7 = var4 + 28;

        for (String var9 : var5) {
            var1.text(this.font, var9, this.cx + 12, var7, -14136, false);
            var7 += 10;
        }

        return var4 + var6 + 6;
    }

    int sub(GuiGraphicsExtractor var1, String var2, int var3) {
        var1.text(this.font, var2.toUpperCase(Locale.ROOT), this.cx + 4, var3 + 4, -8948865, false);
        return var3 + 16;
    }

    int labelCard(GuiGraphicsExtractor var1, String var2, String var3, int var4, int var5) {
        int var6 = this.cw - var5 - 20;
        List<String> var7 = var3 == null ? List.of() : this.wrap(var3, var6);
        int var8 = Math.max(36, 19 + var7.size() * 10 + 6);
        if(var4>=clipBot || var4+var8<=clipTop)return var8;
        Ui.card(var1, this.cx, var4, this.cw, var8);
        var1.text(this.font, this.font.plainSubstrByWidth(var2, var6), this.cx + 10, var4 + 7, -724230, false);
        int var9 = var4 + 19;

        for (String var11 : var7) {
            var1.text(this.font, var11, this.cx + 10, var9, -6382936, false);
            var9 += 10;
        }

        return var8;
    }

    int toggleRow(GuiGraphicsExtractor var1, String var2, String var3, String var4, int var5, boolean var6, Runnable var7) {
        if (!BrowserScreen.shows(var3, var4)) {
            return var5; // page search: not a match
        }
        int var8 = this.labelCard(var1, var3, var4, var5, 50);
        if(var5>=clipBot || var5+var8<=clipTop)return var5+var8+4;
        this.ui.toggle(var1, var2, this.cx + this.cw - 36, var5 + (var8 - 13) / 2, var6, () -> {
            var7.run();
            save();
        });
        return var5 + var8 + 4;
    }

    /** A card with a row of buttons on the right, each filled in with colour when on; several can be on at once. */
    int checkRow(GuiGraphicsExtractor g, String key, String title, String desc, int y, String[] names, boolean[] on, java.util.function.IntConsumer flip) {
        int bw = 84;
        int h = this.labelCard(g, title, desc, y, names.length * (bw + 6) + 14);
        int x = this.cx + this.cw - 10 - names.length * (bw + 6) + 6;
        for (int i = 0; i < names.length; i++) {
            int k = i;
            this.ui.button(g, this.font, key + i, names[i], x + i * (bw + 6), y + (h - 16) / 2, bw, 16, this.pmx, this.pmy, on[i], () -> {
                flip.accept(k);
                save();
            });
        }
        return y + h + 4;
    }

    int keyRow(GuiGraphicsExtractor var1, String var2, String var3, String var4, int var5, int var6, IntConsumer var7) {
        int var8 = this.labelCard(var1, var3, var4, var5, 100);
        int var9 = this.cx + this.cw - 90;
        int var10 = var5 + (var8 - 16) / 2;
        boolean var11 = var2.equals(this.listening);
        String var12 = var11 ? "Press a key..." : Ui.keyName(var6);
        if (var11) {
            GuiUtil.roundedPanel(var1, var9, var10, 80, 16, 5, 805306368, Theme.accent());
        }

        this.ui.button(var1, this.font, "key" + var2, var11 ? "" : var12, var9, var10, 80, 16, this.pmx, this.pmy, false, () -> {
            this.listening = var2;
            this.listenSet = var7;
        });
        if (var11) {
            var1.text(this.font, var12, var9 + (80 - this.font.width(var12)) / 2, var10 + 4, Theme.accent(), false);
        }

        return var5 + var8 + 4;
    }

    int dropdown(GuiGraphicsExtractor var1, String var2, String var3, String var4, int var5, String[] var6, int var7, IntConsumer var8) {
        if (!BrowserScreen.shows(var3, var4)) {
            return var5; // page search: not a match
        }
        int var9 = Math.min(170, this.cw / 2);
        boolean var10 = var2.equals(this.openDrop);
        float var11 = this.ui.tween("drop:" + var2, var10, 200);
        int var12 = Math.round((var6.length * 17 + 4) * var11);
        int var13 = this.cw - var9 - 40;
        List<String> var14 = this.wrap(var4, var13);
        int var15 = Math.max(36, 19 + var14.size() * 10 + 6);
        int height=var15+(var12>0?var12+4:0);
        if(var5>=clipBot || var5+height<=clipTop)return var5+height+4;
        Ui.card(var1, this.cx, var5, this.cw, height);
        var1.text(this.font, this.font.plainSubstrByWidth(var3, var13), this.cx + 10, var5 + 7, -724230, false);
        int var16 = var5 + 19;

        for (String var18 : var14) {
            var1.text(this.font, var18, this.cx + 10, var16, -6382936, false);
            var16 += 10;
        }

        int var25 = this.cx + this.cw - 10 - var9;
        int var26 = var5 + (var15 - 18) / 2;
        boolean var19 = Ui.in(this.pmx, this.pmy, var25, var26, var9, 18);
        float bh = this.ui.ease("droph:" + var2, var19 ? 1.0F : 0.0F);
        GuiUtil.roundedRect(var1, var25, var26, var9, 18, 6, Ui.blend(Ui.blend(419430399, 822083583, bh), Theme.accent(), var11));
        GuiUtil.roundedRect(var1, var25 + 1, var26 + 1, var9 - 2, 16, 5, Theme.field());
        var1.text(this.font, this.font.plainSubstrByWidth(var6[Math.clamp((long)var7, 0, var6.length - 1)], var9 - 22), var25 + 7, var26 + 5, -724230, false);
        Ui.chevron(var1, var25 + var9 - 14, var26 + 5, 8, Ui.blend(-6382936, -724230, Math.max(bh, var11)), var11, false);
        this.ui.hit(var25, var26, var9, 18, () -> this.openDrop = var10 ? null : var2);
        if (var12 > 0) {
            int var20 = var5 + var15;
            // the list unrolls: everything is drawn, clipped to the part that has opened so far, sliding and fading in
            int lt = this.clipTop;
            int lb = this.clipBot;
            int ct = Math.max(lt, var20);
            int cb = Math.max(ct, Math.min(lb, var20 + var12 + 2));
            var1.enableScissor(this.cx, ct, this.cx + this.cw, cb);
            this.ui.clip(ct, cb);
            int slide = Math.round((1.0F - var11) * -8.0F);
            int fade = Math.round(255 * var11);

            for (int var21 = 0; var21 < var6.length; var21++) {
                int var22 = var20 + var21 * 17 + slide;
                boolean var23 = Ui.in(this.pmx, this.pmy, this.cx + 6, var22, this.cw - 12, 16);
                float ih = this.ui.ease("dropi:" + var2 + var21, var23 && var10 ? 1.0F : 0.0F);
                if (var21 == var7) {
                    GuiUtil.roundedRect(var1, this.cx + 6, var22, this.cw - 12, 16, 5, Theme.accent(Math.round(112 * var11)));
                } else if (ih > 0.01F) {
                    GuiUtil.roundedRect(var1, this.cx + 6, var22, this.cw - 12, 16, 5, Math.round(0x15 * ih * var11) << 24 | 0xFFFFFF);
                }

                int tc = var21 == var7 ? -724230 : Ui.blend(-6382936, -724230, ih);
                var1.text(this.font, var6[var21], this.cx + 14, var22 + 4, Math.max(4, fade) << 24 | tc & 0xFFFFFF, false);
                int var24 = var21;
                if (var10) {
                    this.ui.hit(this.cx + 6, var22, this.cw - 12, 16, () -> {
                        var8.accept(var24);
                        this.openDrop = null;
                        save();
                    });
                }
            }
            var1.disableScissor();
            this.ui.clip(lt, lb);
        }

        return var5 + var15 + 4 + (var12 > 0 ? var12 + 4 : 0);
    }

    int rangeSlider(
        GuiGraphicsExtractor var1,
        String var2,
        String var3,
        String var4,
        int var5,
        DoubleSupplier var6,
        DoubleSupplier var7,
        DoubleConsumer var8,
        DoubleConsumer var9,
        double var10,
        double var12,
        double var14,
        SkillsScreen.Unit var16
    ) {
        int var17 = Math.min(this.cw - 140, Math.max(170, this.cw / 2));
        int var18 = this.labelCard(var1, var3, var4, var5, var17);
        double var19 = var6.getAsDouble();
        double var21 = var7.getAsDouble();
        int var23 = var5 + (var18 - 15) / 2;
        byte var24 = 78;
        int var25 = this.cx + this.cw - 10 - var24;
        int var26 = this.cx + this.cw - var17 + 4;
        int var27 = var25 - 12 - var26;
        int var28 = var26 + (int)Math.round(Math.clamp((var19 - var10) / (var12 - var10), 0.0, 1.0) * var27);
        int var29 = var26 + (int)Math.round(Math.clamp((var21 - var10) / (var12 - var10), 0.0, 1.0) * var27);
        DoubleConsumer var30 = var2x -> var8.accept(Math.min(var2x, var7.getAsDouble()));
        DoubleConsumer var31 = var2x -> var9.accept(Math.max(var2x, var6.getAsDouble()));
        GuiUtil.roundedRect(var1, var26, var23 + 6, var27, 4, 2, 687865855);
        GuiUtil.roundedRect(var1, var28, var23 + 6, Math.max(2, var29 - var28), 4, 2, Theme.accent());
        boolean var32 = Ui.in(this.pmx, this.pmy, var26 - 4, var23, var27 + 8, 15);
        boolean var33 = this.dragSet != null && (var2 + "lo").equals(this.dragId);
        boolean var34 = this.dragSet != null && (var2 + "hi").equals(this.dragId);

        for (int var35 = 0; var35 < 2; var35++) {
            int var36 = var35 == 0 ? var28 : var29;
            boolean var37 = var32 && Math.abs(this.pmx - var36) <= 6;
            float var38 = this.ui.ease(var2 + "h" + var35, var37 || (var35 == 0 ? var33 : var34) ? 1.0F : 0.0F);
            int var39 = 4 + Math.round(var38);
            GuiUtil.roundedRect(var1, var36 - var39, var23 + 8 - var39, var39 * 2, var39 * 2, var39, -724488);
        }

        this.ui.hit(var26 - 4, var23, var27 + 8, 15, () -> {
            boolean var14x = var28 == var29 ? this.clickX < var28 : Math.abs(this.clickX - var28) < Math.abs(this.clickX - var29);
            this.dragX = var26;
            this.dragW = var27;
            this.dragMin = var10;
            this.dragMax = var12;
            this.dragStep = var14;
            this.dragSet = var14x ? var30 : var31;
            this.dragId = var2 + (var14x ? "lo" : "hi");
            this.dragTo(this.clickX);
        });
        boolean var40 = var2.equals(this.editId);
        boolean var41 = Ui.in(this.pmx, this.pmy, var25, var23, var24, 15);
        GuiUtil.roundedRect(var1, var25, var23, var24, 15, 5, var40 ? Theme.accent() : (var41 ? 822083583 : 419430399));
        GuiUtil.roundedRect(var1, var25 + 1, var23 + 1, var24 - 2, 13, 4, Theme.field());
        String var42 = var40 ? this.editBuf.toString() : var16.plain(var19) + "-" + var16.fmt(var21);
        var42 = this.font.plainSubstrByWidth(var42, var24 - 6);
        int var44 = this.font.width(var42);
        int var45 = var25 + (var24 - var44) / 2;
        var1.text(this.font, var42, var45, var23 + 4, -724230, false);
        if (var40 && System.currentTimeMillis() / 500L % 2L == 0L) {
            var1.fill(var45 + var44 + 1, var23 + 3, var45 + var44 + 2, var23 + 12, -724230);
        }

        this.ui.hit(var25, var23, var24, 15, () -> {
            this.editId = var2;
            this.editBuf.setLength(0);
            this.editBuf.append(var16.plain(var19)).append('-').append(var16.plain(var21));
            this.editMin = var10;
            this.editMax = var12;
            this.editStep = var14;
            this.editUnit = var16;
            this.editSet = null;
            this.editText = null;
            this.editLo = var8;
            this.editHi = var9;
        });
        return var5 + var18 + 4;
    }

    static double snap(double var0, double var2, double var4, double var6) {
        var0 = var2 + Math.round((var0 - var2) / var6) * var6;
        return Math.max(var2, Math.min(var4, var0));
    }

    int slider(
        GuiGraphicsExtractor var1,
        String var2,
        String var3,
        String var4,
        int var5,
        DoubleSupplier var6,
        DoubleConsumer var7,
        double var8,
        double var10,
        double var12,
        SkillsScreen.Unit var14
    ) {
        if (!BrowserScreen.shows(var3, var4)) {
            return var5; // page search: not a match
        }
        int var15 = Math.min(this.cw - 140, Math.max(150, this.cw / 2));
        int var16 = this.labelCard(var1, var3, var4, var5, var15);
        if(var5>=clipBot || var5+var16<=clipTop)return var5+var16+4;
        double var17 = var6.getAsDouble();
        int var19 = var5 + (var16 - 15) / 2;
        byte var20 = 58;
        int var21 = this.cx + this.cw - 10 - var20;
        int var22 = this.cx + this.cw - var15 + 4;
        int var23 = var21 - 12 - var22;
        float var24 = (float)((var17 - var8) / Math.max(1.0E-9, var10 - var8));
        boolean var25 = this.dragSet == var7;
        boolean var26 = Ui.in(this.pmx, this.pmy, var22 - 4, var19, var23 + 8, 15) || var25;
        float var27 = this.ui.ease(var2 + "h", var26 ? 1.0F : 0.0F);
        GuiUtil.roundedRect(var1, var22, var19 + 6, var23, 4, 2, 687865855);
        int var28 = var22 + Math.round(Math.max(0.0F, Math.min(1.0F, var24)) * var23);
        if (var28 > var22) {
            GuiUtil.roundedRect(var1, var22, var19 + 6, var28 - var22, 4, 2, Theme.accent());
        }

        int var29 = 4 + Math.round(var27);
        GuiUtil.roundedRect(var1, var28 - var29, var19 + 8 - var29, var29 * 2, var29 * 2, var29, -724488);
        this.ui.hit(var22 - 4, var19, var23 + 8, 15, () -> {
            this.dragX = var22;
            this.dragW = var23;
            this.dragMin = var8;
            this.dragMax = var10;
            this.dragStep = var12;
            this.dragSet = var7;
            this.dragId = null;
            this.dragTo(this.clickX);
        });
        boolean var30 = var2.equals(this.editId);
        boolean var31 = Ui.in(this.pmx, this.pmy, var21, var19, var20, 15);
        GuiUtil.roundedRect(var1, var21, var19, var20, 15, 5, var30 ? Theme.accent() : (var31 ? 822083583 : 419430399));
        GuiUtil.roundedRect(var1, var21 + 1, var19 + 1, var20 - 2, 13, 4, Theme.field());
        String var32 = var30 ? this.editBuf.toString() : var14.fmt(var17);
        var32 = this.font.plainSubstrByWidth(var32, var20 - 6);
        int var33 = this.font.width(var32);
        int var34 = var21 + (var20 - var33) / 2;
        var1.text(this.font, var32, var34, var19 + 4, -724230, false);
        if (var30 && System.currentTimeMillis() / 500L % 2L == 0L) {
            var1.fill(var34 + var33 + 1, var19 + 3, var34 + var33 + 2, var19 + 12, -724230);
        }

        this.ui.hit(var21, var19, var20, 15, () -> {
            this.editId = var2;
            this.editBuf.setLength(0);
            this.editBuf.append(var14.plain(var17));
            this.editMin = var8;
            this.editMax = var10;
            this.editStep = var12;
            this.editUnit = var14;
            this.editSet = var7;
            this.editText = null;
        });
        return var5 + var16 + 4;
    }

    int textRow(GuiGraphicsExtractor var1, String var2, String var3, String var4, int var5, String var6, String var7, int var8, Consumer<String> var9) {
        if (!BrowserScreen.shows(var3, var4)) {
            return var5; // page search: not a match
        }
        int var10 = Math.min(150, this.cw / 2 - 20);
        int var11 = this.labelCard(var1, var3, var4, var5, var10 + 20);
        int var12 = this.cx + this.cw - 10 - var10;
        int var13 = var5 + (var11 - 16) / 2;
        boolean var14 = var2.equals(this.editId);
        boolean var15 = Ui.in(this.pmx, this.pmy, var12, var13, var10, 16);
        GuiUtil.roundedRect(var1, var12, var13, var10, 16, 5, var14 ? Theme.accent() : (var15 ? 822083583 : 419430399));
        GuiUtil.roundedRect(var1, var12 + 1, var13 + 1, var10 - 2, 14, 4, Theme.field());
        String var16 = var14 ? this.editBuf.toString() : var6;
        boolean var17 = var16.isEmpty() && !var14;
        String var18 = var17 ? var7 : this.font.plainSubstrByWidth(var16, var10 - 10, true);
        var1.text(this.font, var18, var12 + 5, var13 + 4, var17 ? -8948865 : -724230, false);
        if (var14 && System.currentTimeMillis() / 500L % 2L == 0L) {
            int var19 = var12 + 5 + this.font.width(var18) + 1;
            var1.fill(var19, var13 + 3, var19 + 1, var13 + 13, -724230);
        }

        this.ui.hit(var12, var13, var10, 16, () -> {
            this.editId = var2;
            this.editBuf.setLength(0);
            this.editBuf.append(var6);
            this.editText = var2xx -> var9.accept(var2xx.length() > var8 ? var2xx.substring(0, var8) : var2xx);
            this.editSet = null;
        });
        return var5 + var11 + 4;
    }

    void dragTo(double var1) {
        if (this.dragSet != null) {
            double var3 = Math.max(0.0, Math.min(1.0, (var1 - this.dragX) / Math.max(1, this.dragW)));
            this.dragSet.accept(snap(this.dragMin + var3 * (this.dragMax - this.dragMin), this.dragMin, this.dragMax, this.dragStep));
        }
    }

    void commitEdit() {
        if (this.editId != null) {
            if (this.editText != null) {
                this.editText.accept(this.editBuf.toString().trim());
                save();
            } else if (this.editLo == null) {
                if (this.editSet != null) {
                    try {
                        double var8 = Double.parseDouble(this.editBuf.toString().trim());
                        this.editSet.accept(snap(var8 / this.editUnit.mult(), this.editMin, this.editMax, this.editStep));
                        save();
                    } catch (NumberFormatException var6) {
                    }
                }
            } else {
                try {
                    String[] var1 = this.editBuf.toString().trim().split("-");
                    double var2 = Double.parseDouble(var1[0].trim()) / this.editUnit.mult();
                    double var4 = var1.length > 1 && !var1[1].isBlank() ? Double.parseDouble(var1[1].trim()) / this.editUnit.mult() : var2;
                    this.editLo.accept(snap(Math.min(var2, var4), this.editMin, this.editMax, this.editStep));
                    this.editHi.accept(snap(Math.max(var2, var4), this.editMin, this.editMax, this.editStep));
                    save();
                } catch (NumberFormatException var7) {
                }
            }

            this.editId = null;
            this.editText = null;
            this.editSet = null;
            this.editLo = this.editHi = null;
        }
    }

    private record WrapKey(String text,int width,float size) {}
    private final Map<WrapKey,List<String>> wrapped=new HashMap<>();
    private Object lastFont;
    List<String> wrap(String var1, int var2) {
        Object currentFont=com.ryclient.gui.render.UiFonts.current();
        if(lastFont!=currentFont || wrapped.size()>=256){wrapped.clear();lastFont=currentFont;}
        var key=new WrapKey(var1,var2,com.ryclient.gui.render.UiFonts.size());
        var cached=wrapped.get(key);
        if(cached!=null)return cached;
        var lines=measureLines(var1,var2);
        wrapped.put(key,lines);
        return lines;
    }

    private List<String> measureLines(String var1,int var2) {
        ArrayList var3 = new ArrayList();
        StringBuilder var4 = new StringBuilder();

        for (String var8 : var1.split(" ")) {
            if (!var4.isEmpty() && this.font.width(var4 + " " + var8) > var2) {
                var3.add(var4.toString());
                var4.setLength(0);
            }

            if (!var4.isEmpty()) {
                var4.append(' ');
            }

            var4.append(var8);
        }

        if (!var4.isEmpty()) {
            var3.add(var4.toString());
        }

        return var3;
    }

    interface Body {
        int draw(int var1);
    }

    record Unit(double mult, String suffix, int dec) {
        String fmt(double var1) {
            double var3 = var1 * this.mult;
            return (this.dec == 0 ? String.valueOf(Math.round(var3)) : String.format(Locale.US, "%." + this.dec + "f", var3)) + this.suffix;
        }

        String plain(double var1) {
            double var3 = var1 * this.mult;
            return this.dec == 0 ? String.valueOf(Math.round(var3)) : String.format(Locale.US, "%." + this.dec + "f", var3);
        }
    }

    net.minecraft.client.gui.Font font() {
        return this.font;
    }

    net.minecraft.client.Minecraft minecraft() {
        return this.minecraft;
    }}
