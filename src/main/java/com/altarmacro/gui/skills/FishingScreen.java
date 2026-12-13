package com.altarmacro.gui.skills;

import com.altarmacro.altar.calc.*;
import com.altarmacro.altar.macro.*;
import com.altarmacro.bazaar.craft.*;
import com.altarmacro.bazaar.data.*;
import com.altarmacro.bazaar.finder.*;
import com.altarmacro.bazaar.flipper.*;
import com.altarmacro.combat.*;
import com.altarmacro.core.*;
import com.altarmacro.core.inventory.*;
import com.altarmacro.core.travel.*;
import com.altarmacro.dungeons.*;
import com.altarmacro.foraging.*;
import com.altarmacro.gui.*;
import com.altarmacro.gui.altar.*;
import com.altarmacro.gui.bazaar.*;
import com.altarmacro.gui.dungeons.*;
import com.altarmacro.gui.keys.*;
import com.altarmacro.gui.misc.*;
import com.altarmacro.gui.npc.*;
import com.altarmacro.gui.recorder.*;
import com.altarmacro.gui.rift.*;
import com.altarmacro.gui.scheduler.*;
import com.altarmacro.hunting.*;
import com.altarmacro.keys.*;
import com.altarmacro.mining.*;
import com.altarmacro.misc.*;
import com.altarmacro.npc.*;
import com.altarmacro.recorder.*;
import com.altarmacro.scheduler.*;
import com.altarmacro.*;


import com.altarmacro.fish.AutoFishClient;
import com.altarmacro.fish.config.ModConfig;
import com.altarmacro.fish.core.AutomationController;
import com.altarmacro.fish.core.AutomationState;
import com.altarmacro.fish.player.HotbarResolver;
import com.altarmacro.fish.player.Rotator;
import com.altarmacro.fish.sound.SoundFx;
import com.altarmacro.fish.stats.EventLog;
import com.altarmacro.fish.stats.SessionStats;
import com.altarmacro.fish.ui.HudEditScreen;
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

public class FishingScreen extends BrowserScreen {
    private final Ui ui = new Ui();
    private int left;
    private int top;
    private int w;
    private int h;
    private int catW;
    private int cx;
    private int cw;
    private int viewTop;
    private int viewBottom;
    private int scroll;
    private int contentH;
    private static final String[] FISH_SECTIONS = new String[]{"Overview", "Fishing", "Combat", "Rotations", "Safety", "HUD", "Sounds"};
    private static final String[] FISH_FEATURES = new String[]{null, "fFish", "fCombat", "fRot", "fSafety", "fHud", "fSounds"};
    private static final String[] ROT_SECTIONS = new String[]{"Speed", "Feel", "Self-learning", "Blatant", "Walking", "Etherwarp travel"};
    private static final String[] ROT_FEATURES = new String[]{null, "rFeel", "rLearnF", "rBlat", "rWalk", "rEther"};
    private static final String[] MINE_SECTIONS = new String[]{
        "Overview", "Mithril", "Custom blocks", "Commissions", "Routes", "Tick gliding", "Rotations", "Walking", "Mining QoL"
    };
    private static final String[] MINE_FEATURES = new String[]{null, "mBlocks", "mCustom", "mComm", "mRoute", "mGlide", "mRot", "mWalk", "mQol"};
    private static final String[] FORAGE_SECTIONS = new String[]{"Overview", "Custom route", "Trees", "Selected trees", "Throw axe", "Moving", "Stopping"};
    private static final String[] FORAGE_FEATURES = new String[]{null, "foRouteF", "foTreesF", "foListF", "foThrowS", "foMoveS", "foStopS"};
    private static final String[] FIGHT_SECTIONS = new String[]{"Overview", "Which mobs", "Fighting", "Rotations"};
    private static final String[] FIGHT_FEATURES = new String[]{null, "kWhich", "kHow", "kRot"};
    private static final String[] HUNT_SECTIONS = new String[]{"Overview", "Mudworm", "Lushlilac", "Lushlilac route", "Etherwarp", "Rotations", "Auto Catch"};
    private static final String[] HUNT_FEATURES = new String[]{null, "hMud", "hLilac", "hRoute", "hEther", "hRot", "hCatch"};
    private static final String[] CATCH_SECTIONS = new String[]{"Overview", "Mobs", "Catching", "Rotations", "Helpers"};
    private static final String[] CATCH_FEATURES = new String[]{null, "cMobs", "cHow", "cRot", "cHelp"};
    private static final String[] SAFE_SECTIONS = new String[]{"When one goes off", "You", "Macro", "Server", "Players", "Chat"};
    private static final String[] SAFE_FEATURES = new String[]{null, null, null, null, null, null};
    private final boolean safe;
    private final boolean forage;
    private final boolean mine;
    private final boolean rot;
    private final boolean hunt;
    private final boolean katch;
    private final boolean fight;
    private final String[] SECTIONS;
    private final String[] FEATURES;
    private final int[] sectionY;
    private int pmx;
    private int pmy;
    private int clipTop;
    private int clipBot;
    private final Map<String, Integer> foldH = new HashMap<>();
    private static final Set<String> OPEN = new HashSet<>();
    private static final FishingScreen.Unit WHOLE = new FishingScreen.Unit(1.0, "", 0);
    private static final FishingScreen.Unit MS = new FishingScreen.Unit(50.0, " ms", 0);
    private static final FishingScreen.Unit SEC = new FishingScreen.Unit(0.05, " s", 0);
    private static final FishingScreen.Unit BL = new FishingScreen.Unit(1.0, " bl", 2);
    private static final FishingScreen.Unit HEART = new FishingScreen.Unit(0.5, " ❤", 1);
    private static final FishingScreen.Unit PCT = new FishingScreen.Unit(1.0, "%", 0);
    private static final FishingScreen.Unit CPS = new FishingScreen.Unit(1.0, " cps", 1);
    private int dragX;
    private int dragW;
    private double dragMin;
    private double dragMax;
    private double dragStep;
    private DoubleConsumer dragSet;
    private String editId;
    private final StringBuilder editBuf = new StringBuilder();
    private double editMin;
    private double editMax;
    private double editStep;
    private FishingScreen.Unit editUnit;
    private DoubleConsumer editSet;
    private Consumer<String> editText;
    private double clickX;
    private boolean textOn;
    private String listening;
    private IntConsumer listenSet;
    private static final FishingScreen.Unit TIMES = new FishingScreen.Unit(0.01, "×", 2);
    private static final String[] KILL_MODES = new String[]{"Ability (look at target)", "Wither impact", "Melee"};
    private static final String[] KILL_SHORT = new String[]{"Ability", "Wither impact", "Melee"};
    private static final String[] BITE_MODES = new String[]{
        "Smart (combine signals)", "\"!\" marker only", "Biting flag only", "Splash sound only", "Bobber motion only"
    };
    private static final String[] COLOUR_SHORT = new String[]{"Blue", "Green", "Gray"};
    private static final String[] COLOUR_OPTS = new String[]{
        "Blue (light blue wool)", "Green (prismarine, prismarine bricks)", "Gray (gray wool, cyan terracotta)"
    };
    private static final FishingScreen.Unit BLOCKS_U = new FishingScreen.Unit(1.0, " bl", 0);
    private static final FishingScreen.Unit PX_1 = new FishingScreen.Unit(1.0, " px", 1);
    private static final FishingScreen.Unit SECS = new FishingScreen.Unit(1.0, " s", 0);
    private static final FishingScreen.Unit MILLIS = new FishingScreen.Unit(1.0, " ms", 0);
    private static final FishingScreen.Unit MINS = new FishingScreen.Unit(1.0, " min", 0);
    private static final FishingScreen.Unit BL1 = new FishingScreen.Unit(1.0, " bl", 1);
    private static final String[] MINE_STYLES = new String[]{"Self-learning (copies how you mine)", "Default"};
    private static final String[] MODE_OPTS = new String[]{"Mithril", "Custom blocks", "Commissions", "Route"};
    private static List<Block> ALL_BLOCKS;
    private static final String SEARCH_ID = "mBlkSearch";
    private static final int[] SWATCHES = new int[]{7268264, 6333946, 10980346, 16020150, 16281969, 16486972, 16436245, 16777215};
    private static final int DANGER = -46518;
    private static final String BLATANT_WARNING = "Blatant rotations snap your camera straight onto each target in a single frame. No real player turns like that: it is about the easiest thing for an anticheat, or staff spectating you, to spot. Expect a much higher chance of a ban. Macros of any kind are against Hypixel's rules, and this makes yours obvious. Don't use it on an account you care about. You've been warned.";
    private String openDrop;
    private String dragId;
    private DoubleConsumer editLo;
    private DoubleConsumer editHi;

    public FishingScreen() {
        this(false);
    }

    public FishingScreen(boolean var1) {
        this(var1 ? 1 : 0);
    }

    public FishingScreen(int var1) {
        super(
            Component.literal(
                var1 == 7
                    ? "Combat"
                    : (
                        var1 == 5
                            ? "Hunting"
                            : (
                                var1 == 6
                                    ? "Auto Catch"
                                    : (var1 == 1 ? "Rotations" : (var1 == 2 ? "Mining" : (var1 == 3 ? "Foraging" : (var1 == 4 ? "Failsafes" : "Fishing"))))
                            )
                    )
            ),
            var1 == 7
                ? Tabs.Tab.COMBAT
                : (
                    var1 == 5
                        ? Tabs.Tab.HUNTING
                        : (
                            var1 == 6
                                ? Tabs.Tab.CATCH
                                : (
                                    var1 == 1
                                        ? Tabs.Tab.ROTATIONS
                                        : (var1 == 2 ? Tabs.Tab.MINING : (var1 == 3 ? Tabs.Tab.FORAGING : (var1 == 4 ? Tabs.Tab.FAILSAFES : Tabs.Tab.FISHING)))
                                )
                        )
                )
        );
        this.rot = var1 == 1;
        this.mine = var1 == 2;
        this.forage = var1 == 3;
        this.safe = var1 == 4;
        this.hunt = var1 == 5;
        this.katch = var1 == 6;
        this.fight = var1 == 7;
        this.SECTIONS = this.fight
            ? FIGHT_SECTIONS
            : (
                this.hunt
                    ? HUNT_SECTIONS
                    : (
                        this.katch
                            ? CATCH_SECTIONS
                            : (
                                this.safe
                                    ? SAFE_SECTIONS
                                    : (this.rot ? ROT_SECTIONS : (this.mine ? MINE_SECTIONS : (this.forage ? FORAGE_SECTIONS : FISH_SECTIONS)))
                            )
                    )
            );
        this.FEATURES = this.fight
            ? FIGHT_FEATURES
            : (
                this.hunt
                    ? HUNT_FEATURES
                    : (
                        this.katch
                            ? CATCH_FEATURES
                            : (
                                this.safe
                                    ? SAFE_FEATURES
                                    : (this.rot ? ROT_FEATURES : (this.mine ? MINE_FEATURES : (this.forage ? FORAGE_FEATURES : FISH_FEATURES)))
                            )
                    )
            );
        this.sectionY = new int[this.SECTIONS.length];
    }

    private static ModConfig cfg() {
        return ModConfig.get();
    }

    private static void save() {
        ModConfig.get().save();
    }

    private static AutomationController ctl() {
        return AutoFishClient.controller();
    }

    @Override
    protected void init() {
        this.left = Tabs.CONTENT_X;
        this.top = 36;
        this.w = Tabs.contentW(this.width);
        this.h = this.height - this.top - 10;
        this.catW = Math.min(150, this.w / 4);
        this.cx = this.left + this.catW + 16;
        this.cw = this.w - this.catW - 30;
        this.viewTop = this.top + 40;
        this.viewBottom = this.top + this.h - 6;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
        Tabs.drawBackground(var1, this.width, this.height);
    }

    @Override
    protected void extractPage(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
        this.ui.begin();
        GuiUtil.roundedPanel(var1, this.left, this.top, this.w, 30, 9, Theme.panel(), 553648127);
        Matrix3x2fStack var5 = var1.pose();
        var5.pushMatrix();
        var5.translate(this.left + 12, this.top + 9);
        var5.scale(1.4F, 1.4F);
        String var6 = this.fight
            ? "Combat"
            : (
                this.hunt
                    ? "Hunting"
                    : (
                        this.katch
                            ? "Auto Catch"
                            : (this.safe ? "Failsafes" : (this.rot ? "Rotations" : (this.mine ? "Mining" : (this.forage ? "Foraging" : "Fishing"))))
                    )
            );
        var1.text(this.font, var6, 0, 0, -724230, false);
        var5.popMatrix();
        int var7 = this.left + 12 + Math.round(this.font.width(var6) * 1.4F) + 8;
        var1.fill(var7, this.top + 9, var7 + 1, this.top + 21, 822083583);
        var1.text(
            this.font,
            this.fight
                ? "Kills the mobs around you"
                : (
                    this.hunt
                        ? "Etherwarp macros on Galatea"
                        : (
                            this.katch
                                ? "Catches the mobs on your list"
                                : (
                                    this.safe
                                        ? "Stops your macros when something goes wrong"
                                        : (
                                            this.rot
                                                ? "How Hearth turns and walks, for every feature"
                                                : (
                                                    this.mine
                                                        ? "Mithril miner"
                                                        : (this.forage ? "Chops Galatea trees" : "Auto fishing & sea creature auto-kill")
                                                )
                                        )
                                )
                        )
                ),
            var7 + 8,
            this.top + 11,
            -6382936,
            false
        );
        AutomationController var8 = ctl();
        boolean var9 = var8 != null && var8.isEnabled();
        String var10 = this.fight
            ? (Fighter.running() ? "FIGHTING" : "OFF")
            : (
                this.hunt
                    ? (Hunter.running() ? "HUNTING" : "OFF")
                    : (
                        this.katch
                            ? (Catcher.running() ? "CATCHING" : "OFF")
                            : (
                                this.safe
                                    ? (Failsafes.watching() ? "WATCHING" : "IDLE")
                                    : (
                                        this.rot
                                            ? (cfg().rotation.learn ? "LEARNING" : "DEFAULT BASE")
                                            : (
                                                this.forage
                                                    ? (Forager.running() ? "FORAGING" : "OFF")
                                                    : (
                                                        this.mine
                                                            ? (Miner.running() ? (Miner.msbActive() ? "MSB" : "MINING") : "OFF")
                                                            : (!var9 ? "OFF" : (var8.state() == AutomationState.PAUSED ? "PAUSED" : "ACTIVE"))
                                                    )
                                            )
                                    )
                            )
                    )
            );
        int var11 = this.font.width(var10) + 12;
        int var12 = this.left + this.w - 12 - var11;
        GuiUtil.roundedRect(var1, var12, this.top + 8, var11, 14, 7, this.stateColor() & 16777215 | 1610612736);
        var1.text(this.font, var10, var12 + 6, this.top + 11, -724230, false);
        if (!ModConfig.canSave()) {
            var1.text(
                this.font,
                "Config file error: settings won't save",
                var12 - 8 - this.font.width("Config file error: settings won't save"),
                this.top + 11,
                -495247,
                false
            );
        }

        GuiUtil.roundedPanel(var1, this.left, this.top + 34, this.w, this.h - 34, 9, Theme.panel(), 553648127);
        var1.fill(this.left + this.catW, this.top + 40, this.left + this.catW + 1, this.top + this.h - 6, 419430399);
        var1.text(
            this.font,
            this.fight
                ? "Combat"
                : (
                    this.hunt
                        ? "Hunting"
                        : (
                            this.katch
                                ? "Auto Catch"
                                : (this.safe ? "Failsafes" : (this.rot ? "Rotations" : (this.mine ? "Mining" : (this.forage ? "Foraging" : "Fishing"))))
                        )
                ),
            this.left + 12,
            this.top + 46,
            -724230,
            false
        );
        int var13 = this.top + 60;

        for (String var15 : this.wrap(
            this.fight
                ? "Looks for mobs around you and kills them, closest first, staying near where you started. Pick which mobs: hostile ones, or only names you list."
                : (
                    this.hunt
                        ? "Etherwarps to mudworms and clicks them, or between Lushlilac bushes and breaks them. Out of mana: back to the hub and again."
                        : (
                            this.katch
                                ? "Walks up to the mobs on your list and kills them or catches them with the Lasso, each the way you set."
                                : (
                                    this.safe
                                        ? "For every macro, recordings and the scheduler. When one goes off, everything stops."
                                        : (
                                            this.mine
                                                ? "Mines mithril in your order of colours, titanium first if you want, and walks to more when nothing is in reach."
                                                : (
                                                    this.forage
                                                        ? "Chops the nearest tree log by log, reaches high branches by throwing, jumping or climbing, then goes to the next."
                                                        : (
                                                            this.rot
                                                                ? "One rotation engine for fishing, melee, recordings and /h lookAt. Set its speed as a multiplier of your own pace."
                                                                : "Casts, reels in on a bite, clears sea creatures with your weapon, and pauses when something looks off."
                                                        )
                                                )
                                        )
                                )
                        )
                ),
            this.catW - 24
        )) {
            var1.text(this.font, var15, this.left + 12, var13, -6382936, false);
            var13 += 10;
        }

        var13 += 8;
        var1.fill(this.left + 12, var13, this.left + this.catW - 12, var13 + 1, 419430399);
        var13 += 8;
        var1.text(this.font, "CATEGORIES", this.left + 12, var13, -8948865, false);
        var13 += 14;
        int var24 = 0;

        for (int var25 = 1; var25 < this.SECTIONS.length; var25++) {
            if (this.scroll + 20 >= this.sectionY[var25] - this.viewTop) {
                var24 = var25;
            }
        }

        for (int var26 = 0; var26 < this.SECTIONS.length; var26++) {
            boolean var16 = var26 == var24;
            boolean var17 = Ui.in(var2, var3, this.left + 6, var13 - 4, this.catW - 12, 16);
            float var18 = this.ui.ease("cat" + var26, var16 ? 1.0F : (var17 ? 0.5F : 0.0F));
            if (var18 > 0.01F) {
                GuiUtil.roundedRect(var1, this.left + 6, var13 - 4, this.catW - 12, 16, 5, Ui.blend(16777215, 352321535, var18));
            }

            if (var16) {
                var1.fill(this.left + 6, var13 - 3, this.left + 8, var13 + 11, Theme.accent());
            }

            var1.text(this.font, this.SECTIONS[var26], this.left + 14, var13, var16 ? Theme.accent() : -724230, false);
            final int fi = var26;
            this.ui.hit(this.left + 6, var13 - 4, this.catW - 12, 16, () -> {
                if (this.FEATURES[fi] != null) {
                    OPEN.add(this.FEATURES[fi]);
                }

                this.scroll = Math.max(0, Math.min(this.maxScroll(), this.sectionY[fi] - this.viewTop - 2));
            });
            var13 += 18;
        }

        var1.enableScissor(this.cx - 4, this.viewTop, this.cx + this.cw + 6, this.viewBottom);
        this.ui.clip(this.viewTop, this.viewBottom);
        this.scroll = Math.max(0, Math.min(this.scroll, this.maxScroll()));
        int var27 = this.viewTop + 4 - this.scroll;
        this.pmx = var2;
        this.pmy = var3;
        if (this.editId != null != this.textOn) {
            this.textOn = this.editId != null;
            GuiUtil.textInput(this, this.textOn);
        }

        this.clipTop = this.viewTop;
        this.clipBot = this.viewBottom;
        ModConfig var66 = cfg();
        if (this.fight) {
            ModConfig.Fighting var67 = var66.fight;
            this.sectionY[0] = var27 + this.scroll;
            var27 = this.fightOverview(var1, var27, var66) + 6;
            this.sectionY[1] = var27 + this.scroll;
            var27 = this.fold(
                    var1,
                    "kWhich",
                    "Which mobs",
                    var67.names.isBlank() ? (var67.hostileOnly ? "Hostile" : "Anything") : "Your list",
                    true,
                    var27,
                    var3x -> this.fightWhich(var1, var3x, var67)
                )
                + 6;
            this.sectionY[2] = var27 + this.scroll;
            var27 = this.fold(
                    var1, "kHow", "Fighting", var67.walk ? (var67.useLeash ? var67.leash + " bl leash" : "No leash") : "Stands still", false, var27, var3x -> this.fightHow(var1, var3x, var67)
                )
                + 6;
            this.sectionY[3] = var27 + this.scroll;
            var27 = this.fold(
                    var1,
                    "kRot",
                    "Rotations",
                    var67.blatant ? "Blatant" : String.format(Locale.ROOT, "%.2f×", var67.turnSpeed / 100.0),
                    var67.blatant,
                    var27,
                    var3x -> this.turning(
                        var1, "kRot", var3x, () -> var67.turnSpeed, var1xx -> var67.turnSpeed = var1xx, var67.blatant, () -> var67.blatant = !var67.blatant
                    ),
                    var67.blatant
                )
                + 6;
        } else if (this.hunt) {
            ModConfig.Hunting var68 = var66.hunt;
            this.sectionY[0] = var27 + this.scroll;
            var27 = this.huntOverview(var1, var27, var66) + 6;
            this.sectionY[1] = var27 + this.scroll;
            var27 = this.fold(var1, "hMud", "Mudworm", var68.mode == 0 ? "Selected" : null, var68.mode == 0, var27, var3x -> this.huntMud(var1, var3x, var68))
                + 6;
            this.sectionY[2] = var27 + this.scroll;
            var27 = this.fold(
                    var1, "hLilac", "Lushlilac", var68.mode == 1 ? "Selected" : null, var68.mode == 1, var27, var3x -> this.huntLilac(var1, var3x, var68)
                )
                + 6;
            this.sectionY[3] = var27 + this.scroll;
            var27 = this.fold(
                    var1,
                    "hRoute",
                    "Lushlilac route",
                    var68.useRoute ? (var68.route.isEmpty() ? "On, none loaded" : var68.route) : "Off",
                    var68.useRoute,
                    var27,
                    var3x -> this.huntRoute(var1, var3x, var68)
                )
                + 6;
            this.sectionY[4] = var27 + this.scroll;
            var27 = this.fold(var1, "hEther", "Etherwarp", var68.etherRange + " blocks", false, var27, var3x -> this.huntEther(var1, var3x, var68)) + 6;
            this.sectionY[5] = var27 + this.scroll;
            var27 = this.fold(
                    var1,
                    "hRot",
                    "Rotations",
                    var68.noRotate ? "No rotate" : (var68.blatant ? "Blatant" : String.format(Locale.ROOT, "%.2f×", var68.turnSpeed / 100.0)),
                    var68.blatant,
                    var27,
                    var3x -> this.turning(
                        var1,
                        "hRot",
                        this.noRotateRow(var1, var3x, var68),
                        () -> var68.turnSpeed,
                        var1xx -> var68.turnSpeed = var1xx,
                        var68.blatant,
                        () -> var68.blatant = !var68.blatant
                    ),
                    var68.blatant
                )
                + 6;
            this.sectionY[6] = var27 + this.scroll;
            ModConfig.Catching var72 = var66.katch;
            long var19 = var72.targets.stream().filter(var0 -> var0.on).count();
            var27 = this.fold(
                    var1,
                    "hCatch",
                    "Auto Catch",
                    Catcher.running() ? "Catching" : var19 + " mobs on",
                    Catcher.running(),
                    var27,
                    var4x -> {
                        var4x = this.catchOverview(var1, var4x, var66) + 6;
                        var4x = this.sub(var1, "Mobs", var4x);
                        var4x = this.catchMobs(var1, var4x, var72);
                        var4x = this.sub(var1, "Catching", var4x);
                        var4x = this.catchHow(var1, var4x, var72);
                        var4x = this.sub(var1, "Rotations", var4x);
                        var4x = this.turning(
                            var1, "cRot", var4x, () -> var72.turnSpeed, var1xx -> var72.turnSpeed = var1xx, var72.blatant, () -> var72.blatant = !var72.blatant
                        );
                        var4x = this.sub(var1, "Helpers", var4x);
                        return this.catchHelp(var1, var4x, var72);
                    }
                )
                + 6;
        } else if (this.katch) {
            ModConfig.Catching var69 = var66.katch;
            this.sectionY[0] = var27 + this.scroll;
            var27 = this.catchOverview(var1, var27, var66) + 6;
            this.sectionY[1] = var27 + this.scroll;
            long var73 = var69.targets.stream().filter(var0 -> var0.on).count();
            var27 = this.fold(var1, "cMobs", "Mobs", var73 + " on", var73 > 0L, var27, var3x -> this.catchMobs(var1, var3x, var69)) + 6;
            this.sectionY[2] = var27 + this.scroll;
            var27 = this.fold(var1, "cHow", "Catching", null, false, var27, var3x -> this.catchHow(var1, var3x, var69)) + 6;
            this.sectionY[3] = var27 + this.scroll;
            var27 = this.fold(
                    var1,
                    "cRot",
                    "Rotations",
                    var69.blatant ? "Blatant" : String.format(Locale.ROOT, "%.2f×", var69.turnSpeed / 100.0),
                    var69.blatant,
                    var27,
                    var3x -> this.turning(
                        var1, "cRot", var3x, () -> var69.turnSpeed, var1xx -> var69.turnSpeed = var1xx, var69.blatant, () -> var69.blatant = !var69.blatant
                    ),
                    var69.blatant
                )
                + 6;
            this.sectionY[4] = var27 + this.scroll;
            var27 = this.fold(var1, "cHelp", "Helpers", var69.autoReel ? "Auto reel" : null, var69.autoReel, var27, var3x -> this.catchHelp(var1, var3x, var69))
                + 6;
        } else if (this.safe) {
            var27 = this.failsafes(var1, var27, var66);
        } else if (this.mine) {
            this.sectionY[0] = var27 + this.scroll;
            var27 = this.mineOverview(var1, var27, var66) + 6;
            this.sectionY[1] = var27 + this.scroll;
            var27 = this.fold(
                    var1,
                    "mBlocks",
                    "Mithril",
                    COLOUR_SHORT[var66.mining.priority] + (var66.mining.titanium ? " + Ti" : ""),
                    var66.mining.mode == 0,
                    var27,
                    var3x -> this.mineBlocks(var1, var3x, var66)
                )
                + 6;
            this.sectionY[2] = var27 + this.scroll;
            var27 = this.fold(
                    var1,
                    "mCustom",
                    "Custom blocks",
                    var66.mining.customBlocks.size() + " block" + (var66.mining.customBlocks.size() == 1 ? "" : "s"),
                    var66.mining.mode == 1,
                    var27,
                    var3x -> this.mineCustom(var1, var3x, var66)
                )
                + 6;
            this.sectionY[3] = var27 + this.scroll;
            var27 = this.fold(
                    var1,
                    "mComm",
                    "Commissions",
                    Commissions.running() ? "Running" : (var66.mining.mode == 2 ? "Selected" : "Off"),
                    var66.mining.mode == 2,
                    var27,
                    var3x -> this.mineComm(var1, var3x, var66)
                )
                + 6;
            this.sectionY[4] = var27 + this.scroll;
            var27 = this.fold(
                    var1,
                    "mRoute",
                    "Routes",
                    var66.mining.route.isEmpty() ? "None loaded" : var66.mining.route,
                    var66.mining.mode == 3,
                    var27,
                    var3x -> this.mineRoutes(var1, var3x, var66)
                )
                + 6;
            this.sectionY[5] = var27 + this.scroll;
            var27 = this.fold(
                    var1,
                    "mGlide",
                    "Tick gliding",
                    var66.mining.tickGlide ? "On, " + Miner.glideTicks() + " ticks" : "Off",
                    var66.mining.tickGlide,
                    var27,
                    var3x -> this.mineGlide(var1, var3x, var66)
                )
                + 6;
            this.sectionY[6] = var27 + this.scroll;
            var27 = this.fold(
                    var1,
                    "mRot",
                    "Rotations",
                    (var66.mining.learn ? "Learning, " : "") + TIMES.fmt(var66.mining.speed),
                    var66.mining.learn,
                    var27,
                    var3x -> this.mineRot(var1, var3x, var66)
                )
                + 6;
            this.sectionY[7] = var27 + this.scroll;
            var27 = this.fold(
                    var1,
                    "mWalk",
                    "Walking",
                    var66.mining.moveCloser ? "Closer " + BL.fmt(var66.mining.closerRadius) : (var66.mining.walk ? "On" : "Off"),
                    var66.mining.walk || var66.mining.moveCloser,
                    var27,
                    var3x -> this.mineWalk(var1, var3x, var66)
                )
                + 6;
            this.sectionY[8] = var27 + this.scroll;
            var27 = this.fold(
                    var1,
                    "mQol",
                    "Mining QoL",
                    (var66.mining.qolAutoMine ? "Auto mine" : "") + (var66.mining.qolAutoMine && var66.mining.qolAutoAbility ? " + " : "") + (var66.mining.qolAutoAbility ? "Auto ability" : "") + (!var66.mining.qolAutoMine && !var66.mining.qolAutoAbility ? "Off" : ""),
                    var66.mining.qolAutoMine || var66.mining.qolAutoAbility,
                    var27,
                    var3x -> this.mineQol(var1, var3x, var66)
                )
                + 6;
        } else if (this.forage) {
            ModConfig.Foraging var70 = var66.forage;
            this.sectionY[0] = var27 + this.scroll;
            var27 = this.forageOverview(var1, var27, var66) + 6;
            this.sectionY[1] = var27 + this.scroll;
            var27 = this.fold(
                    var1,
                    "foRouteF",
                    "Custom route",
                    var70.route.isEmpty() ? "None" : var70.route,
                    !var70.route.isEmpty(),
                    var27,
                    var3x -> this.forageRoute(var1, var3x, var70)
                )
                + 6;
            this.sectionY[2] = var27 + this.scroll;
            var27 = this.fold(var1, "foTreesF", "Trees", Forager.TREES[var70.trees], true, var27, var3x -> this.forageTrees(var1, var3x, var70)) + 6;
            this.sectionY[3] = var27 + this.scroll;
            boolean var74 = var70.treeMode != 0 && !var70.treeMarks.isEmpty();
            var27 = this.fold(
                    var1,
                    "foListF",
                    "Selected trees",
                    var70.treeMode == 0
                        ? "Off"
                        : Forager.TREE_MODES[var70.treeMode] + ", " + var70.treeMarks.size() + " tree" + (var70.treeMarks.size() == 1 ? "" : "s"),
                    var74,
                    var27,
                    var3x -> this.forageLists(var1, var3x, var70)
                )
                + 6;
            this.sectionY[4] = var27 + this.scroll;
            var27 = this.fold(
                    var1,
                    "foThrowS",
                    "Throw axe",
                    !var70.throwAxe ? "Off" : (var70.throwLeft > 0 ? "On, if < " + var70.throwLeft + " logs" : "On"),
                    var70.throwAxe,
                    var27,
                    var3x -> this.forageThrow(var1, var3x, var70)
                )
                + 6;
            this.sectionY[5] = var27 + this.scroll;
            var27 = this.fold(var1, "foMoveS", "Moving", var70.jump ? "Jumps" : "No jumping", var70.jump, var27, var3x -> this.forageMove(var1, var3x, var70))
                + 6;
            this.sectionY[6] = var27 + this.scroll;
            var27 = this.fold(
                    var1,
                    "foStopS",
                    "Stopping",
                    var70.stopAfterMin > 0 ? "After " + var70.stopAfterMin + " min" : "When no trees are left",
                    var70.stopAfterMin > 0,
                    var27,
                    var3x -> this.forageStop(var1, var3x, var70)
                )
                + 6;
        } else if (this.rot) {
            this.sectionY[0] = var27 + this.scroll;
            var27 = this.rotSpeed(var1, var27, var66) + 6;
            this.sectionY[1] = var27 + this.scroll;
            var27 = this.fold(var1, "rFeel", "Feel", null, false, var27, var3x -> this.rotFeel(var1, var3x, var66)) + 6;
            this.sectionY[2] = var27 + this.scroll;
            var27 = this.fold(
                    var1,
                    "rLearnF",
                    "Self-learning",
                    var66.rotation.learn ? "On" : "Off",
                    var66.rotation.learn,
                    var27,
                    var3x -> this.rotLearn(var1, var3x, var66)
                )
                + 6;
            this.sectionY[3] = var27 + this.scroll;
            var27 = this.fold(
                    var1,
                    "rBlat",
                    "Blatant",
                    var66.rotation.blatant ? "On for everything" : "Off",
                    var66.rotation.blatant,
                    var27,
                    var3x -> this.rotBlatant(var1, var3x, var66),
                    true
                )
                + 6;
            this.sectionY[4] = var27 + this.scroll;
            var27 = this.fold(
                    var1,
                    "rWalk",
                    "Walking",
                    var66.rotation.walkSprint ? "Sprints" : "Walks",
                    var66.rotation.walkSprint,
                    var27,
                    var3x -> this.rotWalk(var1, var3x, var66)
                )
                + 6;
            this.sectionY[5] = var27 + this.scroll;
            var27 = this.fold(
                    var1,
                    "rEther",
                    "Etherwarp travel",
                    var66.rotation.etherTravel ? "On" : "Off",
                    var66.rotation.etherTravel,
                    var27,
                    var3x -> this.rotEther(var1, var3x, var66)
                )
                + 6;
        } else {
            this.sectionY[0] = var27 + this.scroll;
            var27 = this.overview(var1, var27) + 6;
            this.sectionY[1] = var27 + this.scroll;
            var27 = this.fold(var1, "fFish", "Fishing", null, false, var27, var3x -> this.fishingBody(var1, var3x, var66)) + 6;
            this.sectionY[2] = var27 + this.scroll;
            var27 = this.fold(
                    var1,
                    "fCombat",
                    "Combat",
                    var66.combat.enabled ? KILL_SHORT[var66.combat.killMode] : "Auto-kill off",
                    var66.combat.enabled,
                    var27,
                    var3x -> this.combatBody(var1, var3x, var66)
                )
                + 6;
            this.sectionY[3] = var27 + this.scroll;
            var27 = this.fold(var1, "fRot", "Rotations", TIMES.fmt(var66.rotation.fishSpeed), false, var27, var3x -> this.rotationBody(var1, var3x, var66)) + 6;
            this.sectionY[4] = var27 + this.scroll;
            var27 = this.fold(var1, "fSafety", "Safety", null, false, var27, var3x -> this.safetyBody(var1, var3x, var66)) + 6;
            this.sectionY[5] = var27 + this.scroll;
            var27 = this.fold(var1, "fHud", "HUD", var66.showHud ? "Shown" : "Hidden", var66.showHud, var27, var3x -> this.hudBody(var1, var3x, var66)) + 6;
            this.sectionY[6] = var27 + this.scroll;
            var27 = this.fold(var1, "fSounds", "Sounds", null, false, var27, var3x -> this.soundsBody(var1, var3x, var66)) + 6;
        }

        this.contentH = var27 + this.scroll - this.viewTop;
        this.ui.unclip();
        var1.disableScissor();
        if (this.maxScroll() > 0) {
            int var71 = this.viewBottom - this.viewTop;
            int var75 = Math.max(20, var71 * var71 / (this.contentH + 10));
            int var76 = this.viewTop + (var71 - var75) * this.scroll / this.maxScroll();
            GuiUtil.roundedRect(var1, this.cx + this.cw + 3, var76, 3, var75, 1, 1358954495);
        }
    }

    private int maxScroll() {
        return Math.max(0, this.contentH + 10 - (this.viewBottom - this.viewTop));
    }

    private int stateColor() {
        if (this.fight) {
            return Fighter.running() ? -11870592 : -7699308;
        } else if (this.hunt) {
            return Hunter.running() ? -11870592 : -7699308;
        } else if (this.katch) {
            return Catcher.running() ? -11870592 : -7699308;
        } else if (this.safe) {
            return Failsafes.watching() ? -11870592 : -7699308;
        } else if (this.forage) {
            return Forager.running() ? -11870592 : -7699308;
        } else if (this.mine) {
            return !Miner.running() ? -7699308 : (Miner.msbActive() ? -290244 : -11870592);
        } else if (this.rot) {
            return Theme.accent();
        } else {
            AutomationController var1 = ctl();
            if (var1 != null && var1.isEnabled()) {
                return switch (var1.state()) {
                    case PAUSED -> var1.pauseResumesAutomatically() ? -340971 : -495247;
                    case COMBAT_SWEEP -> -290244;
                    case WAITING_FOR_BITE -> Theme.accent();
                    default -> -11870592;
                };
            } else {
                return -7699308;
            }
        }
    }

    private int overview(GuiGraphicsExtractor var1, int var2) {
        int var3 = this.pmx;
        int var4 = this.pmy;
        AutomationController var5 = ctl();
        Minecraft var6 = Minecraft.getInstance();
        boolean var7 = var5 != null && var5.isEnabled();
        boolean var8 = var7 && var5.state() == AutomationState.PAUSED && !var5.pauseResumesAutomatically();
        Ui.card(var1, this.cx, var2, this.cw, 44);
        String var9 = !var7
            ? "Ready when you are"
            : (
                var5.state() != AutomationState.PAUSED
                    ? var5.state().label()
                    : (var5.pauseResumesAutomatically() ? "Paused while a menu is open" : "Paused: " + var5.pauseReason())
            );
        int var10 = this.stateColor();
        GuiUtil.roundedRect(var1, this.cx + 10, var2 + 10, 7, 7, 3, var10);
        int var11 = var8 ? 128 : 96;
        var1.text(this.font, this.font.plainSubstrByWidth(var9, this.cw - var11 - 40), this.cx + 23, var2 + 9, var10, false);
        AutomationController.Progress var12 = var7 ? var5.progress() : null;
        if (var12 != null) {
            int var13 = this.cw - var11 - 42;
            var1.text(this.font, this.font.plainSubstrByWidth(var12.label(), var13), this.cx + 23, var2 + 22, -6382936, false);
            GuiUtil.roundedRect(var1, this.cx + 23, var2 + 33, var13, 3, 1, 687865855);
            int var14 = Math.round(var13 * var12.fraction());
            if (var14 > 0) {
                GuiUtil.roundedRect(var1, this.cx + 23, var2 + 33, var14, 3, 1, var10);
            }
        } else if (!var7) {
            var1.text(this.font, "Hold your rod in the hotbar, face the water, then start.", this.cx + 23, var2 + 23, -6382936, false);
        }

        int var33 = this.cx + this.cw - 10 - var11;
        if (var8) {
            this.ui.button(var1, this.font, "fRestart", "Restart", var33, var2 + 13, 62, 18, var3, var4, true, () -> {
                var5.stop(var6, "restart");
                var5.toggle(var6);
                if (var5.isEnabled()) {
                    this.onClose();
                }
            });
            this.ui.button(var1, this.font, "fStop", "Stop", var33 + 66, var2 + 13, 62, 18, var3, var4, false, () -> var5.toggle(var6));
        } else if (var5 != null) {
            this.ui.button(var1, this.font, "fToggle", var7 ? "Stop" : "Start", var33, var2 + 13, var11, 18, var3, var4, !var7, () -> {
                var5.toggle(var6);
                if (var5.isEnabled()) {
                    this.onClose();
                }
            });
        }

        var2 += 48;
        SessionStats var34 = AutoFishClient.stats();
        String[] var15 = new String[]{"Catches", "Per hour", "Defeated (est.)", "Active time"};
        String[] var16 = var34 == null
            ? new String[]{"0", "0", "0", "0:00"}
            : new String[]{String.valueOf(var34.bites()), var34.bitesPerHour(), String.valueOf(var34.kills()), var34.activeTime()};
        int[] var17 = new int[]{-11870592, Theme.accent(), -495247, -340971};
        int var18 = this.cw >= 360 ? 4 : 2;
        byte var19 = 4;
        int var20 = (this.cw - var19 * (var18 - 1)) / var18;

        for (int var21 = 0; var21 < 4; var21++) {
            int var22 = this.cx + var21 % var18 * (var20 + var19);
            int var23 = var2 + var21 / var18 * 36;
            Ui.card(var1, var22, var23, var20, 32);
            var1.fill(var22 + 6, var23 + 8, var22 + 8, var23 + 24, var17[var21]);
            var1.text(this.font, this.font.plainSubstrByWidth(var15[var21], var20 - 18), var22 + 13, var23 + 7, -6382936, false);
            var1.text(this.font, this.font.plainSubstrByWidth(var16[var21], var20 - 18), var22 + 13, var23 + 18, -724230, false);
        }

        var2 += 4 / var18 * 36;
        List var35 = AutoFishClient.events() == null ? List.of() : AutoFishClient.events().latest(5);
        int var36 = 26 + Math.max(1, var35.size()) * 11 + 6;
        Ui.card(var1, this.cx, var2, this.cw, var36);
        var1.text(this.font, "Recent activity", this.cx + 10, var2 + 9, -724230, false);
        if (var34 != null) {
            this.ui.button(var1, this.font, "fReset", "Reset stats", this.cx + this.cw - 82, var2 + 5, 74, 16, var3, var4, false, var34::reset);
        }

        if (var35.isEmpty()) {
            var1.text(this.font, "Nothing yet.", this.cx + 10, var2 + 26, -6382936, false);
        }

        for (int var37 = 0; var37 < var35.size(); var37++) {
            EventLog.Entry var24 = (EventLog.Entry)var35.get(var35.size() - 1 - var37);
            int var25 = var2 + 26 + var37 * 11;
            var1.text(this.font, var24.time(), this.cx + 10, var25, -8948865, false);
            int var26 = this.cx + 16 + this.font.width(var24.time());
            var1.text(
                this.font, this.font.plainSubstrByWidth(var24.text(), this.cx + this.cw - 10 - var26), var26, var25, var37 == 0 ? -724230 : -6382936, false
            );
        }

        var2 += var36 + 4;
        ModConfig var38 = cfg();
        var2 = this.keyRow(
            var1, "kToggle", "Start / stop key", "Turns auto fishing on or off. Press it twice to restart after a pause.", var2, var38.toggleKey, var1x -> {
                var38.toggleKey = var1x;
                save();
            }
        );
        var2 = this.keyRow(var1, "kLook", "90° look down key", "Flips the 90° look down setting.", var2, var38.lookDownKey, var1x -> {
            var38.lookDownKey = var1x;
            save();
        });
        var2 = this.keyRow(var1, "kHud", "Show / hide HUD key", "Shows or hides the fishing status panel.", var2, var38.hudKey, var1x -> {
            var38.hudKey = var1x;
            save();
        });
        return var2 - 4;
    }

    private int fishingBody(GuiGraphicsExtractor var1, int var2, ModConfig var3) {
        ModConfig.Timing var4 = var3.timing;
        ModConfig.Bite var5 = var3.bite;
        var2 = this.sub(var1, "Timing", var2);
        var2 = this.rodCard(var1, var2);
        var2 = this.rangeSlider(
            var1,
            "recast",
            "Recast",
            "Pause before the next cast, picked at random between the two dots every time.",
            var2,
            () -> var4.castDelayTicks,
            () -> var4.castDelayMaxTicks,
            var1x -> var4.castDelayTicks = (int)var1x,
            var1x -> var4.castDelayMaxTicks = (int)var1x,
            5.0,
            100.0,
            1.0,
            MS
        );
        var2 = this.rangeSlider(
            var1,
            "reel",
            "Reel delay",
            "Time from a bite until the rod is reeled in, random between the two dots.",
            var2,
            () -> var4.reelDelayTicks,
            () -> var4.reelDelayMaxTicks,
            var1x -> var4.reelDelayTicks = (int)var1x,
            var1x -> var4.reelDelayMaxTicks = (int)var1x,
            0.0,
            40.0,
            1.0,
            MS
        );
        var2 = this.slider(
            var1,
            "pickup",
            "Pickup",
            "Wait for items and XP before moving on.",
            var2,
            () -> var4.pickupDelayTicks,
            var1x -> var4.pickupDelayTicks = (int)var1x,
            5.0,
            100.0,
            1.0,
            MS
        );
        var2 = this.slider(
            var1,
            "castDelay",
            "Cast delay",
            "Wait between switching to a hotbar slot and right-clicking. Raise this if you lag.",
            var2,
            () -> var4.slotSwitchDelayTicks,
            var1x -> var4.slotSwitchDelayTicks = (int)var1x,
            1.0,
            20.0,
            1.0,
            MS
        );
        var2 = this.slider(
            var1,
            "biteTimeout",
            "Bite timeout",
            "Reel in and cast again if nothing bites.",
            var2,
            () -> var4.biteTimeoutTicks,
            var1x -> var4.biteTimeoutTicks = (int)var1x,
            100.0,
            2400.0,
            20.0,
            SEC
        );
        var2 = this.sub(var1, "Bite detection", var2);
        var2 = this.dropdown(
            var1,
            "biteMode",
            "Detection type",
            "How a bite is noticed. Smart combines the signals you pick below.",
            var2,
            BITE_MODES,
            var5.mode,
            var1x -> var5.mode = var1x
        );
        if (var5.mode != 0) {
            if (var5.mode != 1) {
                var2 = this.slider(
                    var1,
                    "landing",
                    "Landing",
                    "Ignore bites this long after casting, while the bobber lands.",
                    var2,
                    () -> var5.settleTicks,
                    var1x -> var5.settleTicks = (int)var1x,
                    0.0,
                    100.0,
                    1.0,
                    MS
                );
            }

            return var2;
        } else {
            var2 = this.toggleRow(
                var1,
                "marker",
                "\"!\" marker",
                "A \"!\" near the bobber or as a title reels in at once, even while the bobber is still landing.",
                var2,
                var5.useMarker,
                () -> var5.useMarker = !var5.useMarker
            );
            var2 = this.slider(
                var1,
                "agree",
                "Must agree",
                "Without a \"!\", this many of flag, sound, and motion must fire together. Lower it if catches are missed.",
                var2,
                () -> var5.signalsNeeded,
                var1x -> var5.signalsNeeded = (int)var1x,
                1.0,
                3.0,
                1.0,
                WHOLE
            );
            var2 = this.toggleRow(
                var1,
                "flag",
                "Biting flag",
                "Use the game's own bite flag on the bobber.",
                var2,
                var5.useBitingFlag,
                () -> var5.useBitingFlag = !var5.useBitingFlag
            );
            var2 = this.toggleRow(
                var1,
                "splash",
                "Splash sound",
                "Sound-based detection: the splash sound near your bobber.",
                var2,
                var5.useSound,
                () -> var5.useSound = !var5.useSound
            );
            var2 = this.toggleRow(
                var1,
                "motion",
                "Bobber motion",
                "Velocity-based detection: the bobber jerking down in water or lava. May cause false bites.",
                var2,
                var5.useMotion,
                () -> var5.useMotion = !var5.useMotion
            );
            return this.slider(
                var1,
                "landing",
                "Landing",
                "While landing, only the \"!\" counts.",
                var2,
                () -> var5.settleTicks,
                var1x -> var5.settleTicks = (int)var1x,
                0.0,
                100.0,
                1.0,
                MS
            );
        }
    }

    private int combatBody(GuiGraphicsExtractor var1, int var2, ModConfig var3) {
        ModConfig.Combat var4 = var3.combat;
        var2 = this.toggleRow(
            var1, "autoKill", "Auto-kill", "Kill sea creatures that show up near you.", var2, var4.enabled, () -> var4.enabled = !var4.enabled
        );

        var2 = this.dropdown(var1, "killMode", "Killing mode", switch (var4.killMode) {
            case 0 -> "Turns to the mob (using Rotations), then uses the weapon's ability.";
            case 1 -> "Uses the ability without aiming (Hyperion / wither impact hits all around you).";
            default -> "Walks up to the mob (pathfinding), looks at it and hits it, then walks back to your spot.";
        }, var2, KILL_MODES, var4.killMode, var1x -> var4.killMode = var1x);
        boolean var5 = var4.killMode == 2;
        var2 = this.sub(var1, "Behavior", var2);
        var2 = this.toggleRow(
            var1,
            "interrupt",
            "Interrupt wait",
            "Reel in and clear mobs that show up while you wait for a bite.",
            var2,
            var4.sweepWhileWaiting,
            () -> var4.sweepWhileWaiting = !var4.sweepWhileWaiting
        );
        var2 = this.slider(
            var1,
            "radius",
            var5 ? "Chase range" : "Radius",
            var5 ? "How far from you a mob can be and still get chased." : "Do not set this larger than your weapon's reach.",
            var2,
            () -> var4.radius,
            var1x -> var4.radius = var1x,
            1.0,
            16.0,
            0.5,
            BL
        );
        if (var5) {
            var2 = this.slider(
                var1,
                "reach",
                "Hit reach",
                "Stops walking and starts hitting at this distance.",
                var2,
                () -> var4.meleeReach,
                var1x -> var4.meleeReach = var1x,
                1.5,
                3.0,
                0.1,
                BL
            );
        }

        var2 = this.slider(
            var1,
            "cps",
            var5 ? "CPS" : "Uses per second",
            "Clicks per second. Every gap between clicks is randomised a little, like a real finger.",
            var2,
            () -> var4.cps,
            var1x -> var4.cps = var1x,
            0.5,
            20.0,
            0.5,
            CPS
        );
        if (!var5) {
            var2 = this.slider(
                var1,
                "maxUses",
                "Max uses",
                "Pause if mobs remain after this many uses.",
                var2,
                () -> var4.maxActivations,
                var1x -> var4.maxActivations = (int)var1x,
                1.0,
                30.0,
                1.0,
                WHOLE
            );
        }

        var2 = this.slider(
            var1,
            "clear",
            "Clear check",
            "How long the area must be empty before switching back.",
            var2,
            () -> var4.clearConfirmTicks,
            var1x -> var4.clearConfirmTicks = (int)var1x,
            1.0,
            60.0,
            1.0,
            MS
        );
        var2 = this.toggleRow(
            var1,
            "own",
            "Only attack own mob",
            "Only attack sea creatures that came from your own bobber, never other players' mobs.",
            var2,
            var4.onlyOwnCatches,
            () -> var4.onlyOwnCatches = !var4.onlyOwnCatches
        );
        var2 = this.sub(var1, "Weapon", var2);
        var2 = this.slider(
            var1,
            "weaponSlot",
            "Weapon slot",
            "Used when no weapon name is set.",
            var2,
            () -> var3.weapon.slot,
            var1x -> var3.weapon.slot = (int)var1x,
            1.0,
            9.0,
            1.0,
            WHOLE
        );
        return this.textRow(
            var1,
            "weaponName",
            "Weapon name",
            "Part of the weapon's name. Leave empty to use the slot.",
            var2,
            var3.weapon.nameContains,
            "Use slot",
            64,
            var1x -> var3.weapon.nameContains = var1x
        );
    }

    private int rotationBody(GuiGraphicsExtractor var1, int var2, ModConfig var3) {
        var2 = this.toggleRow(
            var1,
            "lookDown",
            "90° look down",
            "Hold the camera straight down while fishing. Your old angle comes back on pause or stop.",
            var2,
            var3.combat.lookStraightDown,
            () -> {
                var3.combat.lookStraightDown = !var3.combat.lookStraightDown;
                SoundFx.toggled(var3.combat.lookStraightDown);
            }
        );
        ModConfig.Rotation var4 = var3.rotation;
        ModConfig.Profile var5 = Rotator.learned();
        double var6 = var5 != null ? var5.b : 115.0;
        var2 = this.slider(
            var1,
            "rFishSpeed",
            "Fishing rotation multiplier",
            "How fast fishing turns (looking down, aiming at mobs, melee), on top of the base pace"
                + (var5 != null ? " learned from you" : "")
                + ". Now: 90° in about "
                + turn90(var6, var4.fishSpeed / 100.0)
                + " ms.",
            var2,
            () -> var4.fishSpeed,
            var1x -> var4.fishSpeed = (int)var1x,
            20.0,
            300.0,
            5.0,
            TIMES
        );
        int var8 = this.labelCard(
            var1,
            "Feel and self-learning",
            "Same rotation engine as everything else: curve, tremor, smoothing and learning live in the Rotations tab.",
            var2,
            90
        );
        this.ui
            .button(
                var1,
                this.font,
                "rOpen",
                "Open",
                this.cx + this.cw - 80,
                var2 + (var8 - 16) / 2,
                70,
                16,
                this.pmx,
                this.pmy,
                true,
                () -> Tabs.open(Tabs.Tab.ROTATIONS, AltarMacroClient.macro())
            );
        return var2 + var8 + 4;
    }

    private int mineOverview(GuiGraphicsExtractor var1, int var2, ModConfig var3) {
        Minecraft var4 = Minecraft.getInstance();
        boolean var5 = Miner.keepFocus() && !Forager.running();
        Ui.card(var1, this.cx, var2, this.cw, 44);
        int var6 = this.stateColor();
        GuiUtil.roundedRect(var1, this.cx + 10, var2 + 10, 7, 7, 3, var6);
        String var7 = Commissions.running() ? Commissions.status() : (Routes.running() ? Routes.status() : Miner.status());
        var1.text(this.font, this.font.plainSubstrByWidth(var7 + (Miner.msbActive() ? " (MSB on)" : ""), this.cw - 140), this.cx + 23, var2 + 9, var6, false);
        var1.text(
            this.font,
            this.font
                .plainSubstrByWidth(
                    var5
                        ? "Keeps going until you press "
                            + (var3.mining.toggleKey >= 0 ? Ui.keyName(var3.mining.toggleKey) : "/h mine")
                            + " again, even with the mouse ungrabbed or the game in the background."
                        : "Hold your pickaxe, stand by some mithril, then start.",
                    this.cw - 140
                ),
            this.cx + 23,
            var2 + 23,
            -6382936,
            false
        );
        this.ui.button(var1, this.font, "mToggle", var5 ? "Stop" : "Start", this.cx + this.cw - 106, var2 + 13, 96, 18, this.pmx, this.pmy, !var5, () -> {
            Forager.stop(var4, "Stopped.");
            boolean var2x = Miner.keepFocus();
            Miner.toggle(var4);
            if (!var2x && Miner.keepFocus()) {
                this.onClose();
            }
        });
        var2 += 48;
        String[] var8 = new String[]{"Mined", "Per hour", "Titanium", "Active time"};
        long var9 = Miner.activeMs() / 1000L;
        String[] var11 = new String[]{
            String.valueOf(Miner.mined()), Miner.perHour(), String.valueOf(Miner.titanium()), String.format(Locale.US, "%d:%02d", var9 / 60L, var9 % 60L)
        };
        int[] var12 = new int[]{-11870592, Theme.accent(), -1710101, -340971};
        int var13 = this.cw >= 360 ? 4 : 2;
        byte var14 = 4;
        int var15 = (this.cw - var14 * (var13 - 1)) / var13;

        for (int var16 = 0; var16 < 4; var16++) {
            int var17 = this.cx + var16 % var13 * (var15 + var14);
            int var18 = var2 + var16 / var13 * 36;
            Ui.card(var1, var17, var18, var15, 32);
            var1.fill(var17 + 6, var18 + 8, var17 + 8, var18 + 24, var12[var16]);
            var1.text(this.font, this.font.plainSubstrByWidth(var8[var16], var15 - 18), var17 + 13, var18 + 7, -6382936, false);
            var1.text(this.font, this.font.plainSubstrByWidth(var11[var16], var15 - 18), var17 + 13, var18 + 18, -724230, false);
        }

        var2 += 4 / var13 * 36;
        int var24 = this.labelCard(
            var1,
            "By colour",
            "Blue " + Miner.minedKind(0) + ", green " + Miner.minedKind(1) + ", gray " + Miner.minedKind(2) + ", titanium " + Miner.titanium() + ".",
            var2,
            90
        );
        this.ui
            .button(
                var1, this.font, "mReset", "Reset stats", this.cx + this.cw - 88, var2 + (var24 - 16) / 2, 80, 16, this.pmx, this.pmy, false, Miner::resetStats
            );
        var2 += var24 + 4;
        var2 = this.dropdown(
            var1,
            "mMode",
            "Mode",
            "What Start and the key run. Mithril: the mithril miner below. Custom blocks: mines the blocks you pick. Commissions: claims and does Dwarven Mines commissions. Route: runs the loaded route.",
            var2,
            MODE_OPTS,
            var3.mining.mode,
            var2x -> {
                if (Miner.keepFocus()) {
                    Miner.toggle(var4);
                }

                var3.mining.mode = var2x;
            }
        );
        var2 = this.keyRow(
            var1,
            "mKey",
            "Start / stop key",
            "Starts or stops whatever Mode is set to (and stops anything else mining-related). /h mine does the same.",
            var2,
            var3.mining.toggleKey,
            var1x -> {
                var3.mining.toggleKey = var1x;
                save();
            }
        );
        return var2 - 4;
    }

    private int mineBlocks(GuiGraphicsExtractor var1, int var2, ModConfig var3) {
        ModConfig.Mining var4 = var3.mining;
        var2 = this.dropdown(
            var1,
            "mPrio",
            "Priority",
            "Mined first. The other colours come after it, best first (blue, green, gray).",
            var2,
            COLOUR_OPTS,
            var4.priority,
            var1x -> var4.priority = var1x
        );
        var2 = this.dropdown(
            var1,
            "mMsb",
            "On MSB",
            "Mined first while Mining Speed Boost is active (it reads the MSB chat messages).",
            var2,
            COLOUR_OPTS,
            var4.msbPriority,
            var1x -> var4.msbPriority = var1x
        );
        var2 = this.toggleRow(
            var1,
            "mTi",
            "Prioritize titanium",
            "Titanium (polished diorite) before any mithril. It still finishes the block it's on first.",
            var2,
            var4.titanium,
            () -> var4.titanium = !var4.titanium
        );
        var2 = this.slider(
            var1,
            "mPrioTurn",
            "Priority vs turning",
            "How much bigger a turn it accepts to reach a better block. A green right in front of you beats a blue that's this many degrees further round. 0 = always the closest.",
            var2,
            () -> var4.priorityTurn,
            var1x -> var4.priorityTurn = (int)var1x,
            0.0,
            180.0,
            5.0,
            new FishingScreen.Unit(1.0, "°", 0)
        );
        var2 = this.toggleRow(
            var1, "mSneak", "Sneak while mining", "Holds sneak the whole time it mines; stands up to walk.", var2, var4.sneak, () -> var4.sneak = !var4.sneak
        );
        var2 = this.toggleRow(
            var1,
            "mPrecision",
            "Use precision miner",
            "Once it's mining a block, turns to the little crit particle that shows up on it (Precision Mining) and keeps mining there.",
            var2,
            var4.precision,
            () -> var4.precision = !var4.precision
        );
        var2 = this.toggleRow(
            var1,
            "mAutoMsb",
            "Auto Mining Speed Boost",
            "Uses it as soon as you start (which also tells it the cooldown), then whenever chat says it's ready: lets go of left click, right-clicks, then mines on.",
            var2,
            var4.autoMsb,
            () -> var4.autoMsb = !var4.autoMsb
        );
        var2 = this.toggleRow(
            var1,
            "mReclick",
            "Click again if stuck",
            "Lets go of left click for a second when a block takes much longer than usual, then holds it again.",
            var2,
            var4.reclick,
            () -> var4.reclick = !var4.reclick
        );
        return this.slider(
            var1,
            "mGiveUp",
            "Give up after",
            "Only a safety net: skips a block it still hasn't broken after this long (something in the way, wrong tool).",
            var2,
            () -> var4.giveUpSec,
            var1x -> var4.giveUpSec = (int)var1x,
            3.0,
            60.0,
            1.0,
            new FishingScreen.Unit(1.0, " s", 0)
        );
    }

    private int forageOverview(GuiGraphicsExtractor var1, int var2, ModConfig var3) {
        Minecraft var4 = Minecraft.getInstance();
        boolean var5 = Forager.running();
        Ui.card(var1, this.cx, var2, this.cw, 44);
        GuiUtil.roundedRect(var1, this.cx + 10, var2 + 10, 7, 7, 3, this.stateColor());
        var1.text(this.font, this.font.plainSubstrByWidth(Forager.status(), this.cw - 140), this.cx + 23, var2 + 9, this.stateColor(), false);
        var1.text(
            this.font,
            this.font.plainSubstrByWidth("This run: " + Forager.logsCut() + " logs, " + Forager.treesDone() + " trees", this.cw - 140),
            this.cx + 23,
            var2 + 23,
            -6382936,
            false
        );
        this.ui.button(var1, this.font, "foGo", var5 ? "Stop" : "Start", this.cx + this.cw - 106, var2 + 13, 96, 18, this.pmx, this.pmy, !var5, () -> {
            if (Forager.running()) {
                Forager.stop(var4, "Stopped.");
            } else {
                Forager.start(var4);
                this.onClose();
            }
        });
        var2 += 48;
        return this.keyRow(var1, "foKey", "Start / stop key", "Starts or stops foraging. /h forage does the same.", var2, var3.forageKey, var1x -> {
            var3.forageKey = var1x;
            save();
        }) - 4;
    }

    private int forageRoute(GuiGraphicsExtractor var1, int var2, ModConfig.Foraging var3) {
        Minecraft var4 = Minecraft.getInstance();
        ArrayList<String> var5 = new ArrayList<>(var3.routes.keySet());
        ArrayList<String> var6 = new ArrayList<>(var5);
        var6.add(0, "None");
        var2 = this.dropdown(
            var1,
            "foRouteSel",
            "Custom route",
            var3.route.isEmpty()
                ? "None: chops whatever trees are nearby. Pick a saved route to load it."
                : "Start runs this route in a loop. Its waypoints are drawn in the world.",
            var2,
            var6.toArray(new String[0]),
            var5.indexOf(var3.route) + 1,
            var3xx -> {
                Routes.FORAGING.halt(var4);
                var3.route = var3xx == 0 ? "" : var5.get(var3xx - 1);
                if (var3xx > 0) {
                    var3.showRoute = true;
                }
            }
        );
        ModConfig.Route var7 = Routes.FORAGING.current();
        if (var7 != null) {
            int var8 = this.labelCard(
                var1,
                var3.route + ": " + var7.steps.size() + " step" + (var7.steps.size() == 1 ? "" : "s"),
                "Runs the steps in order and loops. Warps need an Aspect of the Void in your hotbar.",
                var2,
                150
            );
            int var9 = var2 + (var8 - 16) / 2;
            this.ui
                .button(var1, this.font, "foRtShow", var3.showRoute ? "Hide" : "Show", this.cx + this.cw - 70, var9, 60, 16, this.pmx, this.pmy, false, () -> {
                    var3.showRoute = !var3.showRoute;
                    save();
                });
            this.ui
                .button(
                    var1,
                    this.font,
                    "foRtDel",
                    "Delete",
                    this.cx + this.cw - 136,
                    var9,
                    60,
                    16,
                    this.pmx,
                    this.pmy,
                    false,
                    () -> Routes.delete(var4, Routes.FORAGING, var3.route)
                );
            var2 = this.routeSteps(var1, var2 + var8 + 4, "foRtX", Routes.FORAGING, var7, Forager.routeIndex());
        }

        var2 = this.textRow(
            var1, "foRtNew", "New route", "Type a name and press Enter: it becomes the loaded route, then add steps in game.", var2, "", "name", 24, var1x -> {
                String var2x = var1x.trim().replaceAll("\\s+", "_");
                if (!var2x.isEmpty()) {
                    Routes.create(var4, Routes.FORAGING, var2x);
                }
            }
        );
        var2 = this.toggleRow(
            var1,
            "foRtEdit",
            "Allow route editing",
            "Right-click a waypoint in game with an empty hand to change its place in the route or delete it.",
            var2,
            var3.routeEdit,
            () -> var3.routeEdit = !var3.routeEdit
        );
        var2 = this.toggleRow(
            var1,
            "foRtIgn",
            "Ignore route if no trees",
            "After a whole loop without a log. On: leaves the route and looks for other trees nearby. Off: stops.",
            var2,
            var3.ignoreRoute,
            () -> var3.ignoreRoute = !var3.ignoreRoute
        );
        var2 = this.slider(
            var1,
            "foRtRange",
            "Range around steps",
            "At every step it chops the closest trees within this far. None, or it can't get to them: on to the next step.",
            var2,
            () -> var3.routeRange,
            var1x -> var3.routeRange = (int)var1x,
            4.0,
            32.0,
            1.0,
            BLOCKS_U
        );
        int var15 = this.labelCard(
            var1,
            "Commands",
            "/h foraging add walk | warp   /h foraging route new | load | unload | delete <name>   /h foraging route start | stop | list | remove [n|last] | clear | show | hide",
            var2,
            10
        );
        return var2 + var15 + 4;
    }

    private int forageLists(GuiGraphicsExtractor var1, int var2, ModConfig.Foraging var3) {
        var2 = this.dropdown(
            var1,
            "foLists",
            "Selected trees",
            "Whitelist: only chops the selected trees. Blacklist: never chops them.",
            var2,
            Forager.TREE_MODES,
            var3.treeMode,
            var1x -> var3.treeMode = var1x
        );
        var2 = this.toggleRow(
            var1,
            "foOutl",
            "Outline selected trees",
            "Green = whitelist, red = blacklist, grey = off. /h foraging tree outline does the same.",
            var2,
            var3.treeOutline,
            () -> var3.treeOutline = !var3.treeOutline
        );

        for (int var4 = 0; var4 < var3.treeMarks.size(); var4++) {
            ModConfig.TreeMark var5 = var3.treeMarks.get(var4);
            Ui.card(var1, this.cx, var2, this.cw, 18);
            var1.text(this.font, "Tree " + (var4 + 1) + ", " + Forager.away(Minecraft.getInstance(), var5), this.cx + 8, var2 + 5, Forager.treeColor(), false);
            this.ui.button(var1, this.font, "foMkX" + var4, "✕", this.cx + this.cw - 26, var2 + 1, 20, 16, this.pmx, this.pmy, false, () -> {
                var3.treeMarks.remove(var5);
                save();
            });
            var2 += 20;
        }

        int var8 = this.labelCard(
            var1,
            "Select a tree",
            "Look at any part of it in game, leaves count too, and use /h foraging add tree. Unselect it with /h foraging tree remove.",
            var2,
            10
        );
        return var2 + var8 + 4;
    }

    private int forageTrees(GuiGraphicsExtractor var1, int var2, ModConfig.Foraging var3) {
        Minecraft var4 = Minecraft.getInstance();
        var2 = this.dropdown(var1, "foTrees", "Trees", "Which logs it chops.", var2, Forager.TREES, var3.trees, var2x -> {
            Forager.stop(var4, "Trees changed.");
            var3.trees = var2x;
        });
        if (var3.trees == 3) {
            var2 = this.blockList(var1, var2, var3.blocks, "Your own list", "Search and click to add the logs to chop.");
        }

        if (var3.trees == 4) {
            var2 = this.sub(var1, "Trees to chop", var2);

            for (String var6 : Forager.KINDS.keySet()) {
                boolean var7 = var3.kinds.contains(var6);
                var2 = this.toggleRow(var1, "foKind" + var6, var6, String.join(", ", Forager.KINDS.get(var6)).replace("minecraft:", ""), var2, var7, () -> {
                    if (!var3.kinds.remove(var6)) {
                        var3.kinds.add(var6);
                    }

                    Forager.stop(var4, "Trees changed.");
                });
            }
        }

        var2 = this.slider(
            var1,
            "foOpen",
            "Prefer open logs",
            "Picks a log with fewer leaves round it (and in the way) over a buried one close by, so the crosshair doesn't slip onto leaves. 0% = off.",
            var2,
            () -> var3.preferOpen,
            var1x -> var3.preferOpen = (int)var1x,
            0.0,
            200.0,
            10.0,
            PCT
        );
        var2 = this.toggleRow(
            var1,
            "foBranch",
            "Etherwarp onto branches",
            "Big trees: logs no spot on the ground reaches get chopped from on top of a branch next to them (etherwarps there with your AOTV). Off: it throws the axe or leaves them.",
            var2,
            var3.branchWarp,
            () -> var3.branchWarp = !var3.branchWarp
        );
        var2 = this.dropdown(
            var1,
            "foOrder",
            "Chop order",
            "On Galatea the wrong order costs half your Sweep. Fig wants the trunk first, then the branches.",
            var2,
            Forager.ORDERS,
            var3.order,
            var1x -> var3.order = var1x
        );
        var2 = this.toggleRow(
            var1,
            "foEasy",
            "Easiest way up",
            "One log per layer up the trunk, then the closest branch logs, then the bottom. If nothing breaks for 6 seconds the bottom goes first. Off: every log, layer by layer.",
            var2,
            var3.easyWay,
            () -> var3.easyWay = !var3.easyWay
        );
        var2 = this.toggleRow(
            var1,
            "foGift",
            "Stay until Tree Gift",
            "Goes back over logs it missed until the Tree Gift message, also the ones above the height limit. Moves on if it really can't reach them.",
            var2,
            var3.untilGift,
            () -> var3.untilGift = !var3.untilGift
        );
        var2 = this.slider(
            var1,
            "foRange",
            "Search range",
            "How far it looks for the next tree.",
            var2,
            () -> var3.range,
            var1x -> var3.range = (int)var1x,
            8.0,
            48.0,
            1.0,
            BLOCKS_U
        );
        var2 = this.slider(
            var1,
            "foMin",
            "Smallest tree",
            "Fewer connected logs than this is left alone.",
            var2,
            () -> var3.minLogs,
            var1x -> var3.minLogs = (int)var1x,
            1.0,
            50.0,
            1.0,
            WHOLE
        );
        var2 = this.sub(var1, "Tree sizes", var2);
        int var25 = this.labelCard(
            var1,
            "Small, medium, large",
            "By connected logs (/h forage tree size tells you for the tree you look at). Honey trees (honeycomb or bee nests on them) are protected and never chopped, whatever you pick: cutting one only gets you fined.",
            var2,
            10
        );
        var2 += var25 + 4;
        var2 = this.toggleRow(var1, "foSzS", "Small trees", "Up to " + var3.smallMax + " logs.", var2, var3.chopSmall, () -> var3.chopSmall = !var3.chopSmall);
        var2 = this.toggleRow(
            var1,
            "foSzM",
            "Medium trees",
            var3.smallMax + 1 + " to " + (var3.largeMin - 1) + " logs.",
            var2,
            var3.chopMedium,
            () -> var3.chopMedium = !var3.chopMedium
        );
        var2 = this.toggleRow(var1, "foSzL", "Large trees", var3.largeMin + " logs and up.", var2, var3.chopLarge, () -> var3.chopLarge = !var3.chopLarge);
        var2 = this.slider(var1, "foSzSm", "Small up to", "Trees with this many logs or fewer count as small.", var2, () -> var3.smallMax, var1x -> {
            var3.smallMax = (int)var1x;
            var3.largeMin = Math.max(var3.largeMin, var3.smallMax + 1);
        }, 5.0, 300.0, 5.0, WHOLE);
        var2 = this.slider(
            var1,
            "foSzLg",
            "Large from",
            "Trees with this many logs or more count as large.",
            var2,
            () -> var3.largeMin,
            var1x -> var3.largeMin = Math.max((int)var1x, var3.smallMax + 1),
            20.0,
            600.0,
            10.0,
            WHOLE
        );
        var2 = this.slider(
            var1,
            "foHigh",
            "Height limit",
            var3.untilGift
                ? "Logs higher than this above the bottom come later. 0 = no limit."
                : "Leaves logs higher than this above the bottom of the tree. 0 = the whole tree.",
            var2,
            () -> var3.maxHeight,
            var1x -> var3.maxHeight = (int)var1x,
            0.0,
            40.0,
            1.0,
            BLOCKS_U
        );
        var2 = this.toggleRow(
            var1,
            "foReclick",
            "Click again if stuck",
            "Lets go of left click for a second when a log won't break, then holds it again. Each time counts as a failed try.",
            var2,
            var3.reclick,
            () -> var3.reclick = !var3.reclick
        );
        return this.slider(
            var1,
            "foGive",
            "Time per try",
            "Chopping a log this long without breaking it is a failed try. When jumping, every jump is a try.",
            var2,
            () -> var3.giveUpSec,
            var1x -> var3.giveUpSec = (int)var1x,
            3.0,
            60.0,
            1.0,
            SECS
        );
    }

    private int forageThrow(GuiGraphicsExtractor var1, int var2, ModConfig.Foraging var3) {
        var2 = this.toggleRow(
            var1,
            "foThrow",
            "Throw axe",
            "Right-clicks to throw your axe at logs out of reach. A throw has half the Sweep of a chop.",
            var2,
            var3.throwAxe,
            () -> var3.throwAxe = !var3.throwAxe
        );
        if (var3.throwAxe) {
            var2 = this.slider(
                var1,
                "foThrowL",
                "Throw if < logs left",
                "With fewer logs than this left of the tree, throws at the ones out of reach instead of jumping or walking to them. Only wood counts. 0 = off.",
                var2,
                () -> var3.throwLeft,
                var1x -> var3.throwLeft = (int)var1x,
                0.0,
                50.0,
                1.0,
                WHOLE
            );
        }

        var2 = this.slider(
            var1,
            "foTries",
            "Tries before throwing",
            "Throws at a log after failing to chop it this many times. With throwing off it leaves the log.",
            var2,
            () -> var3.tries,
            var1x -> var3.tries = (int)var1x,
            1.0,
            20.0,
            1.0,
            WHOLE
        );
        if (!var3.throwAxe) {
            return var2;
        } else {
            var2 = this.toggleRow(
                var1,
                "foThrowF",
                "Throw before jumping",
                "Off: jumps or walks to the log first, and only throws if that didn't get it.",
                var2,
                var3.throwEarly,
                () -> var3.throwEarly = !var3.throwEarly
            );
            var2 = this.slider(
                var1,
                "foThrowT",
                "Throw turn time",
                "About how long the camera takes to turn to a log for a throw, and away again. Higher = smoother.",
                var2,
                () -> var3.throwTurnMs,
                var1x -> var3.throwTurnMs = (int)var1x,
                100.0,
                1500.0,
                50.0,
                MILLIS
            );
            var2 = this.slider(
                var1,
                "foThrowR",
                "Throw range",
                "Furthest log it throws at.",
                var2,
                () -> var3.throwRange,
                var1x -> var3.throwRange = (int)var1x,
                5.0,
                30.0,
                1.0,
                BLOCKS_U
            );
            var2 = this.slider(
                var1,
                "foThrowC",
                "Throw cooldown",
                "Shortest time between throws.",
                var2,
                () -> var3.throwCooldownMs,
                var1x -> var3.throwCooldownMs = (int)var1x,
                250.0,
                5000.0,
                50.0,
                MILLIS
            );
            return this.slider(
                var1,
                "foThrowN",
                "Throws per log",
                "Leaves the log alone after this many misses.",
                var2,
                () -> var3.throwTries,
                var1x -> var3.throwTries = (int)var1x,
                1.0,
                10.0,
                1.0,
                WHOLE
            );
        }
    }

    private int forageMove(GuiGraphicsExtractor var1, int var2, ModConfig.Foraging var3) {
        var2 = this.toggleRow(
            var1,
            "foMove",
            "Chop while walking",
            "Looks at the next log and chops what's in reach while still walking. Near edges and in tight spots it faces the path.",
            var2,
            var3.chopMoving,
            () -> var3.chopMoving = !var3.chopMoving
        );
        var2 = this.toggleRow(
            var1,
            "foLean",
            "Lean to the next log",
            "Near the end of a log it aims at the side closest to the next one, so the turn after it breaks is shorter.",
            var2,
            var3.lean,
            () -> var3.lean = !var3.lean
        );
        var2 = this.toggleRow(
            var1,
            "foJump",
            "Jump for high branches",
            "Jumps and chops near the top of the jump when a log is too high to hit standing.",
            var2,
            var3.jump,
            () -> var3.jump = !var3.jump
        );
        var2 = this.slider(
            var1,
            "foTurn",
            "Turn speed",
            "Of the top turning speed in the Rotations tab.",
            var2,
            () -> var3.turnSpeed,
            var1x -> var3.turnSpeed = (int)var1x,
            20.0,
            300.0,
            5.0,
            TIMES
        );
        return this.toggleRow(
            var1, "foAxe", "Take out axe", "Switches to the axe in your hotbar by itself.", var2, var3.autoAxe, () -> var3.autoAxe = !var3.autoAxe
        );
    }

    private int forageStop(GuiGraphicsExtractor var1, int var2, ModConfig.Foraging var3) {
        int var4 = this.labelCard(var1, "No trees left", "Looks around up to 48 blocks away, then stops if there are none.", var2, 10);
        var2 += var4 + 4;
        return this.slider(
            var1, "foTime", "Stop after", "0 = keeps going.", var2, () -> var3.stopAfterMin, var1x -> var3.stopAfterMin = (int)var1x, 0.0, 600.0, 5.0, MINS
        );
    }

    private int mineGlide(GuiGraphicsExtractor var1, int var2, ModConfig var3) {
        ModConfig.Mining var4 = var3.mining;
        var2 = this.toggleRow(
            var1,
            "mGlideOn",
            "Tick gliding (experimental)",
            "Moves on to the next block a few ticks before this one breaks: the server breaks it about your ping earlier than you see it (1 tick per 50 ms ping, scaled by TPS). It first times a couple of blocks of each kind, and stays a tick longer if one it left didn't break.",
            var2,
            var4.tickGlide,
            () -> var4.tickGlide = !var4.tickGlide
        );
        var2 = this.toggleRow(
            var1,
            "mInsta",
            "Fast sweeps on insta-minable blocks",
            "Blocks it has timed at 1-2 ticks get insta-mined like a player does: left click stays down and it flicks to the next block fast (about 17 degrees a tick, peaking mid-flick) with no pause in between.",
            var2,
            var4.instaFast,
            () -> var4.instaFast = !var4.instaFast
        );
        int var5 = this.labelCard(
            var1,
            "Now",
            (Ping.measured() ? "Ping " + Miner.pingMs() + " ms (measured)" : "Ping: measuring (mine a block)")
                + ", TPS "
                + String.format(Locale.US, "%.1f", Miner.tps())
                + ": leaves "
                + Miner.glideTicks()
                + " tick"
                + (Miner.glideTicks() == 1 ? "" : "s")
                + " early. A block that turns into titanium is skipped for one block, then mined after.",
            var2,
            10
        );
        var2 += var5 + 4;
        return this.slider(
            var1,
            "mGlideOff",
            "Adjust",
            "Extra ticks on top of the ping-based amount (negative = leave later).",
            var2,
            () -> var4.glideOffset,
            var1x -> var4.glideOffset = (int)var1x,
            -3.0,
            3.0,
            1.0,
            new FishingScreen.Unit(1.0, " ticks", 0)
        );
    }

    private int huntOverview(GuiGraphicsExtractor var1, int var2, ModConfig var3) {
        Minecraft var4 = Minecraft.getInstance();
        ModConfig.Hunting var5 = var3.hunt;
        boolean var6 = Hunter.running();
        Ui.card(var1, this.cx, var2, this.cw, 60);
        GuiUtil.roundedRect(var1, this.cx + 10, var2 + 10, 7, 7, 3, this.stateColor());
        var1.text(
            this.font,
            this.font.plainSubstrByWidth(var6 ? Hunter.status() : "Off: " + Hunter.MODES[var5.mode] + " selected", this.cw - 140),
            this.cx + 23,
            var2 + 9,
            this.stateColor(),
            false
        );
        String var7 = var5.mode == 0 ? Hunter.clicks() + " clicks, " + Hunter.shards() + " shards" : Hunter.forestWhisperStats();
        var1.text(this.font, this.font.plainSubstrByWidth("This run: " + var7, this.cw - 30), this.cx + 23, var2 + 31, -6382936, false);
        this.ui.button(var1, this.font, "hGo", var6 ? "Stop" : "Start", this.cx + this.cw - 106, var2 + 6, 96, 18, this.pmx, this.pmy, !var6, () -> {
            if (Hunter.running()) {
                Hunter.stop(var4, "Stopped.");
            } else {
                Hunter.start(var4);
                this.onClose();
            }
        });
        var1.text(this.font, this.font.plainSubstrByWidth("Warps: " + Hunter.warpStats(), this.cw - 30), this.cx + 23, var2 + 45, -6382936, false);
        var2 += 64;
        var2 = this.dropdown(
            var1,
            "hMode",
            "Mode",
            "Mudworm: etherwarps to each mudworm and clicks it. Lushlilac: etherwarps between the bushes and breaks them.",
            var2,
            Hunter.MODES,
            var5.mode,
            var2x -> {
                Hunter.stop(var4, null);
                var5.mode = var2x;
            }
        );
        var2 = this.dropdown(
            var1,
            "hRewarp",
            "Auto rewarp",
            "Out of mana (or no mudworms left): /warp hub, waits 5 s, then warps back here and carries on.",
            var2,
            Hunter.REWARP,
            var5.rewarp,
            var1x -> var5.rewarp = var1x
        );
        return this.keyRow(var1, "hKey", "Start / stop key", "Starts or stops the selected mode. /h hunting does the same.", var2, var5.key, var1x -> {
            var5.key = var1x;
            save();
        }) - 4;
    }

    private int huntMud(GuiGraphicsExtractor var1, int var2, ModConfig.Hunting var3) {
        int var4 = this.labelCard(
            var1,
            "How it works",
            "Finds the mudworm spots (the floating items at y 80 and up), closest first, etherwarps onto the block under one, looks straight down and left-clicks once. Counts shards from the Mudworm Shard messages.",
            var2,
            10
        );
        var2 += var4 + 4;
        var2 = this.slider(
            var1,
            "hMudR",
            "Range",
            "Mudworms further away than this are left alone.",
            var2,
            () -> var3.range,
            var1x -> var3.range = (int)var1x,
            16.0,
            160.0,
            4.0,
            BLOCKS_U
        );
        return this.slider(
            var1,
            "hMudT",
            "Time per mudworm",
            "Not there in this long: it's left for 10 s and it goes for the next.",
            var2,
            () -> var3.timeoutSec,
            var1x -> var3.timeoutSec = (int)var1x,
            2.0,
            20.0,
            1.0,
            SECS
        );
    }

    private int huntLilac(GuiGraphicsExtractor var1, int var2, ModConfig.Hunting var3) {
        int var4 = this.labelCard(
            var1,
            "How it works",
            "Finds the flowering azaleas around Galatea's Lushlilac area, breaks every one in reach with left click (looking at each), then etherwarps next to the closest one left. A bush it couldn't break is left for 5 s. Out of mana (below 100): rewarps.",
            var2,
            10
        );
        var2 += var4 + 4;
        return this.lushEsp(var1, var2, var3);
    }

    private int credit(GuiGraphicsExtractor g, String s, int y) {
        g.text(this.font, s, this.cx + this.cw - 8 - this.font.width(s), y, 0xFFF5A9C8, false);
        return y + 12;
    }

    private int noRotateRow(GuiGraphicsExtractor var1, int var2, ModConfig.Hunting var3) {
        return this.credit(var1, "special thanks to ym3i <3", this.toggleRow(
            var1,
            "hNoRot",
            "No rotate",
            "Your camera never moves: the macro aims server-side only, hits along that aim and warps along it. The turning settings below are then unused while hunting. Other players and the anticheat still see your head snap to each target.",
            var2,
            var3.noRotate,
            () -> var3.noRotate = !var3.noRotate
        ));
    }

    private int lushEsp(GuiGraphicsExtractor var1, int var2, ModConfig.Hunting var3) {
        var2 = this.sub(var1, "ESP", var2);
        var2 = this.toggleRow(
            var1,
            "hEspOn",
            "Lushlilac ESP",
            "Draws a box around every flowering azalea in range" + (var3.espOn ? " (" + LushEsp.count() + " seen)." : "."),
            var2,
            var3.espOn,
            () -> var3.espOn = !var3.espOn
        );
        if (!var3.espOn) {
            return var2;
        } else {
            var2 = this.toggleRow(
                var1,
                "hEspHunt",
                "Only while hunting",
                "Hide the boxes unless the Lushlilac macro is running.",
                var2,
                var3.espOnlyHunting,
                () -> var3.espOnlyHunting = !var3.espOnlyHunting
            );
            var2 = this.toggleRow(
                var1,
                "hEspWalls",
                "See through walls",
                "Draw the boxes on top of everything, even behind blocks.",
                var2,
                var3.espThroughWalls,
                () -> var3.espThroughWalls = !var3.espThroughWalls
            );
            var2 = this.toggleRow(
                var1,
                "hEspLabel",
                "Labels",
                "Show \"Lushlilac\" and the distance above each bush.",
                var2,
                var3.espLabels,
                () -> var3.espLabels = !var3.espLabels
            );
            var2 = this.toggleRow(
                var1, "hEspTrace", "Tracers", "Draw a line from your crosshair to each bush.", var2, var3.espTracers, () -> var3.espTracers = !var3.espTracers
            );
            int card = this.labelCard(var1, "Colour", "Fill, border, label and tracer colour.", var2, 154);

            for (int i = 0; i < SWATCHES.length; i++) {
                int x = this.cx + this.cw - 10 - (SWATCHES.length - i) * 18;
                int y = var2 + (card - 14) / 2;
                boolean picked = (var3.espColor & 16777215) == SWATCHES[i];
                GuiUtil.roundedRect(var1, x - 1, y - 1, 16, 16, 4, picked ? -1 : 822083583);
                GuiUtil.roundedRect(var1, x, y, 14, 14, 3, 0xFF000000 | SWATCHES[i]);
                int swatch = SWATCHES[i];
                this.ui.hit(x, y, 14, 14, () -> {
                    var3.espColor = swatch;
                    save();
                });
            }

            var2 += card + 4;
            var2 = this.textRow(
                var1, "hEspHex", "Custom colour", "Any hex colour, like ED88FA.", var2, String.format("%06X", var3.espColor & 16777215), "RRGGBB", 7, text -> {
                    try {
                        var3.espColor = Integer.parseInt(text.replace("#", "").trim(), 16) & 16777215;
                    } catch (NumberFormatException var31) {
                    }
                }
            );
            var2 = this.slider(
                var1,
                "hEspFill",
                "Fill opacity",
                "How see-through the coloured box is.",
                var2,
                () -> var3.espFill,
                v -> var3.espFill = (int)v,
                0.0,
                100.0,
                1.0,
                PCT
            );
            var2 = this.slider(
                var1,
                "hEspBorder",
                "Border opacity",
                "The outline around each bush.",
                var2,
                () -> var3.espBorder,
                v -> var3.espBorder = (int)v,
                0.0,
                100.0,
                1.0,
                PCT
            );
            var2 = this.slider(
                var1,
                "hEspWidth",
                "Line width",
                "Thickness of the outline and tracers.",
                var2,
                () -> var3.espWidth,
                v -> var3.espWidth = (float)v,
                0.5,
                6.0,
                0.5,
                PX_1
            );
            return this.slider(
                var1,
                "hEspRange",
                "Range",
                "How far away bushes are shown.",
                var2,
                () -> var3.espRange,
                v -> var3.espRange = (int)v,
                16.0,
                160.0,
                4.0,
                BLOCKS_U
            );
        }
    }

    private int huntRoute(GuiGraphicsExtractor var1, int var2, ModConfig.Hunting var3) {
        Minecraft var4 = Minecraft.getInstance();
        var2 = this.toggleRow(
            var1,
            "hRtOn",
            "Custom Lushlilac route",
            "Off: finds bushes all over the area. On: etherwarps along your own route and breaks the bushes around each step.",
            var2,
            var3.useRoute,
            () -> {
                Hunter.stop(var4, null);
                var3.useRoute = !var3.useRoute;
            }
        );
        if (!var3.useRoute) {
            return var2;
        } else {
            ArrayList<String> var5 = new ArrayList<>(var3.routes.keySet());
            ArrayList<String> var6 = new ArrayList<>(var5);
            var6.add(0, "None");
            var2 = this.dropdown(
                var1,
                "hRtSel",
                "Route",
                "The route it runs in a loop. Its steps are drawn in the world.",
                var2,
                var6.toArray(new String[0]),
                var5.indexOf(var3.route) + 1,
                var3xx -> {
                    Routes.HUNTING.halt(var4);
                    var3.route = var3xx == 0 ? "" : var5.get(var3xx - 1);
                    if (var3xx > 0) {
                        var3.showRoute = true;
                    }
                }
            );
            ModConfig.Route var7 = Routes.HUNTING.current();
            if (var7 != null) {
                int var8 = this.labelCard(
                    var1,
                    var3.route + ": " + var7.steps.size() + " step" + (var7.steps.size() == 1 ? "" : "s"),
                    "Each step is a block to etherwarp onto. Add one: look at a block and type /h hunting add warp.",
                    var2,
                    150
                );
                int var9 = var2 + (var8 - 16) / 2;
                this.ui
                    .button(
                        var1, this.font, "hRtShow", var3.showRoute ? "Hide" : "Show", this.cx + this.cw - 70, var9, 60, 16, this.pmx, this.pmy, false, () -> {
                            var3.showRoute = !var3.showRoute;
                            save();
                        }
                    );
                this.ui
                    .button(
                        var1,
                        this.font,
                        "hRtDel",
                        "Delete",
                        this.cx + this.cw - 136,
                        var9,
                        60,
                        16,
                        this.pmx,
                        this.pmy,
                        false,
                        () -> Routes.delete(var4, Routes.HUNTING, var3.route)
                    );
                var2 = this.routeSteps(var1, var2 + var8 + 4, "hRtX", Routes.HUNTING, var7, -1);
            }

            var2 = this.textRow(
                var1,
                "hRtNew",
                "New route",
                "Type a name and press Enter: it becomes the loaded route, then add steps in game.",
                var2,
                "",
                "name",
                24,
                var1x -> {
                    String var2x = var1x.trim().replaceAll("\\s+", "_");
                    if (!var2x.isEmpty()) {
                        Routes.create(var4, Routes.HUNTING, var2x);
                    }
                }
            );
            var2 = this.toggleRow(
                var1,
                "hRtEdit",
                "Allow route editing",
                "Right-click a step in game with an empty hand to move it in the route or delete it.",
                var2,
                var3.routeEdit,
                () -> var3.routeEdit = !var3.routeEdit
            );
            var2 = this.slider(
                var1,
                "hRtRange",
                "Range around steps",
                "Bushes this far around each step are broken before it moves on.",
                var2,
                () -> var3.routeRange,
                var1x -> var3.routeRange = (int)var1x,
                3.0,
                16.0,
                1.0,
                BLOCKS_U
            );
            int var15 = this.labelCard(
                var1,
                "Commands",
                "/h hunting add warp   /h hunting route new | load | unload | delete <name>   /h hunting route list | remove [n|last] | clear | show | hide",
                var2,
                10
            );
            return var2 + var15 + 4;
        }
    }

    private int huntEther(GuiGraphicsExtractor var1, int var2, ModConfig.Hunting var3) {
        int var4 = this.labelCard(
            var1,
            "Etherwarp",
            "Uses the Aspect of the Void in your hotbar (or the Aspect of the End): holds sneak, turns to the block and right-clicks, all with your own keys. Too far or out of sight: hops over blocks it can see.",
            var2,
            10
        );
        var2 += var4 + 4;
        var2 = this.toggleRow(
            var1,
            "hAlwaysCrouched",
            "Always crouched",
            "Stay crouched between etherwarps and while gathering Mudworms or Lushlilac.",
            var2,
            var3.alwaysCrouched,
            () -> {
                var3.alwaysCrouched = !var3.alwaysCrouched;
                save();
            }
        );
        return this.slider(
            var1,
            "hEthR",
            "Etherwarp range",
            "57 blocks, plus 1 for each Transmission Tuner (up to 61).",
            var2,
            () -> var3.etherRange,
            var1x -> var3.etherRange = (int)var1x,
            57.0,
            61.0,
            1.0,
            BLOCKS_U
        );
    }

    private int turning(GuiGraphicsExtractor var1, String var2, int var3, IntSupplier var4, IntConsumer var5, boolean var6, Runnable var7) {
        var3 = this.toggleRow(
            var1,
            var2 + "Bl",
            "⚠ Blatant rotations",
            "Off: turns like the Rotations tab says (curves, speed, your learned pace). On: instant, straight onto each target in one frame. High ban risk.",
            var3,
            var6,
            var7
        );
        var3 = this.credit(var1, "special thanks to ym3i <3", var3);
        return var6
            ? this.disclaimer(
                var1,
                "HIGH BAN RISK",
                "Blatant rotations snap your camera straight onto each target in a single frame. No real player turns like that: it is about the easiest thing for an anticheat, or staff spectating you, to spot. Expect a much higher chance of a ban. Macros of any kind are against Hypixel's rules, and this makes yours obvious. Don't use it on an account you care about. You've been warned.",
                var3
            )
            : this.slider(
                var1,
                var2 + "Sp",
                "Turn speed",
                "Of the top turning speed in the Rotations tab.",
                var3,
                () -> var4.getAsInt(),
                var1x -> var5.accept((int)var1x),
                20.0,
                300.0,
                5.0,
                TIMES
            );
    }

    private int fightOverview(GuiGraphicsExtractor var1, int var2, ModConfig var3) {
        Minecraft var4 = Minecraft.getInstance();
        ModConfig.Fighting var5 = var3.fight;
        boolean var6 = Fighter.running();
        Ui.card(var1, this.cx, var2, this.cw, 44);
        GuiUtil.roundedRect(var1, this.cx + 10, var2 + 10, 7, 7, 3, this.stateColor());
        var1.text(this.font, this.font.plainSubstrByWidth(var6 ? Fighter.status() : "Off", this.cw - 140), this.cx + 23, var2 + 9, this.stateColor(), false);
        var1.text(this.font, "This run: " + Fighter.kills() + " killed", this.cx + 23, var2 + 23, -6382936, false);
        this.ui.button(var1, this.font, "kGo", var6 ? "Stop" : "Start", this.cx + this.cw - 106, var2 + 13, 96, 18, this.pmx, this.pmy, !var6, () -> {
            if (Fighter.running()) {
                Fighter.stop(var4, "Stopped.");
            } else {
                Fighter.start(var4);
                this.onClose();
            }
        });
        var2 += 48;
        return this.keyRow(var1, "kKey", "Start / stop key", "Starts or stops Combat where you stand. /h combat does the same.", var2, var5.key, var1x -> {
            var5.key = var1x;
            save();
        }) - 4;
    }

    private int fightWhich(GuiGraphicsExtractor var1, int var2, ModConfig.Fighting var3) {
        var2 = this.toggleRow(
            var1,
            "kHostile",
            "Hostile mobs only",
            "On: zombies, spiders, skeletons and the like. Off: anything alive that isn't a player.",
            var2,
            var3.hostileOnly,
            () -> var3.hostileOnly = !var3.hostileOnly
        );
        var2 = this.toggleRow(
            var1,
            "kPlayers",
            "Player-shaped mobs too",
            "Some SkyBlock mobs look like players. So do NPCs and real players, so only turn this on with a name list below.",
            var2,
            var3.players,
            () -> var3.players = !var3.players
        );
        var2 = this.textRow(
            var1,
            "kNames",
            "Only these names",
            "Comma separated parts of names (like: Zombie, Crypt Ghoul). Empty: any mob that fits the rules above.",
            var2,
            var3.names,
            "any",
            120,
            var1x -> var3.names = var1x.trim()
        );
        var2 = this.textRow(
            var1,
            "kIgnore",
            "Never these",
            "Comma separated parts of names it leaves alone.",
            var2,
            var3.ignore,
            "none",
            120,
            var1x -> var3.ignore = var1x.trim()
        );
        List var4 = Fighter.around(Minecraft.getInstance());
        int var5 = this.labelCard(var1, "It would fight now", var4.isEmpty() ? "Nothing around you that fits." : String.join(", ", var4), var2, 10);
        return var2 + var5 + 4;
    }

    private int fightHow(GuiGraphicsExtractor var1, int var2, ModConfig.Fighting var3) {
        var2 = this.toggleRow(
            var1, "kWalk", "Walk to mobs", "Off: stands still and only hits what comes into reach.", var2, var3.walk, () -> var3.walk = !var3.walk
        );
        var2 = this.slider(
            var1,
            "kRange",
            "Search range",
            "Looks for mobs this far around you.",
            var2,
            () -> var3.range,
            var1x -> var3.range = (int)var1x,
            4.0,
            96.0,
            1.0,
            BLOCKS_U
        );
        var2 = this.toggleRow(
            var1,
            "kUseLeash",
            "Stay near the start",
            "On: never goes further than the leash from where you started it, and walks back there when nothing is left. Off: follows the mobs anywhere.",
            var2,
            var3.useLeash,
            () -> var3.useLeash = !var3.useLeash
        );
        if (var3.useLeash) {
            var2 = this.slider(
                var1,
                "kLeash",
                "Leash",
                "Never goes further than this from where you started it, and walks back there when nothing is left.",
                var2,
                () -> var3.leash,
                var1x -> var3.leash = (int)var1x,
                4.0,
                250.0,
                2.0,
                BLOCKS_U
            );
        }
        var2 = this.slider(
            var1,
            "kSlot",
            "Weapon slot",
            "Hotbar slot to hit with (0 = whatever you hold).",
            var2,
            () -> var3.weaponSlot,
            var1x -> var3.weaponSlot = (int)var1x,
            0.0,
            9.0,
            1.0,
            WHOLE
        );
        var2 = this.slider(
            var1, "kReach", "Hit reach", "How close it gets before hitting.", var2, () -> var3.reach, var1x -> var3.reach = var1x, 2.0, 4.5, 0.1, BL1
        );
        return this.slider(var1, "kCps", "Clicks per second", "How fast it hits.", var2, () -> var3.cps, var1x -> var3.cps = (int)var1x, 2.0, 15.0, 1.0, WHOLE);
    }

    private int rotBlatant(GuiGraphicsExtractor var1, int var2, ModConfig var3) {
        ModConfig.Rotation var4 = var3.rotation;
        var2 = this.disclaimer(
            var1,
            "HIGH BAN RISK",
            "Blatant rotations snap your camera straight onto each target in a single frame. No real player turns like that: it is about the easiest thing for an anticheat, or staff spectating you, to spot. Expect a much higher chance of a ban. Macros of any kind are against Hypixel's rules, and this makes yours obvious. Don't use it on an account you care about. You've been warned.",
            var2
        );
        return this.credit(var1, "special thanks to ym3i <3", this.toggleRow(
            var1,
            "rBlatOn",
            "Blatant rotations everywhere",
            "Off: turns the normal way (speed, feel and self-learning above). On: every macro turns instantly, straight onto its target in one frame. Hunting, Auto Catch and Combat also have their own switch.",
            var2,
            var4.blatant,
            () -> var4.blatant = !var4.blatant
        ));
    }

    private int rotEther(GuiGraphicsExtractor var1, int var2, ModConfig var3) {
        ModConfig.Rotation var4 = var3.rotation;
        var2 = this.toggleRow(
            var1,
            "rEthOn",
            "Use etherwarp",
            "/h goto etherwarps there (fewest warps it can find) instead of walking, when you have an Aspect of the Void in your hotbar.",
            var2,
            var4.etherTravel,
            () -> var4.etherTravel = !var4.etherTravel
        );
        var2 = this.toggleRow(
            var1,
            "rEthDyn",
            "Dynamic travel",
            "/h goto walks (sprinting and jumping like the Walking section says) and etherwarps across a stretch of the route whenever that saves enough walking: long empty strips, gaps, climbs. No walking route at all: it etherwarps the whole way. Off with Use etherwarp off: walks only.",
            var2,
            var4.dynamicTravel,
            () -> var4.dynamicTravel = !var4.dynamicTravel
        );
        if (var4.dynamicTravel && !var4.etherTravel) {
            var2 = this.slider(
                var1,
                "rEthDynMin",
                "Warp when it saves",
                "Only etherwarps when the warp skips at least this much of the walking route.",
                var2,
                () -> var4.dynamicMin,
                var1x -> var4.dynamicMin = (int)var1x,
                6.0,
                40.0,
                1.0,
                BLOCKS_U
            );
        }

        var2 = this.keyRow(
            var1,
            "rEthKey",
            "Warp to target key",
            "Etherwarps to the block or mob under your crosshair (up to 200 blocks away). A mob: lands next to it, and follows if it walks off. Press again to stop.",
            var2,
            var4.warpKey,
            var1x -> {
                var4.warpKey = var1x;
                save();
            }
        );
        var2 = this.slider(
            var1,
            "rEthWait",
            "Wait after sneaking",
            "How long it holds sneak before the right-click. Too short and the server may not know you're sneaking yet, so you teleport straight ahead instead of etherwarping.",
            var2,
            () -> var4.sneakTicks * 50,
            var1x -> var4.sneakTicks = (int)Math.round(var1x / 50.0),
            50.0,
            1000.0,
            50.0,
            MILLIS
        );
        var2 = this.toggleRow(
            var1,
            "rEthSwap",
            "Lobby swap when out of mana",
            "NOT ENOUGH MANA while warping (warp key, /h goto, route warp steps): /warp hub, waits, warps back to this island and carries on.",
            var2,
            var4.lobbySwap,
            () -> var4.lobbySwap = !var4.lobbySwap
        );
        int var5 = this.labelCard(var1, "Commands", "/h warp (what you look at)   /h warp <x> <y> <z>   /h warp stop", var2, 10);
        var2 += var5 + 4;
        return this.slider(
            var1,
            "rEthR",
            "Etherwarp range",
            "57 blocks, plus 1 for each Transmission Tuner (up to 61). Shared with the Hunting tab.",
            var2,
            () -> var3.hunt.etherRange,
            var1x -> var3.hunt.etherRange = (int)var1x,
            57.0,
            61.0,
            1.0,
            BLOCKS_U
        );
    }

    private int catchOverview(GuiGraphicsExtractor var1, int var2, ModConfig var3) {
        Minecraft var4 = Minecraft.getInstance();
        ModConfig.Catching var5 = var3.katch;
        boolean var6 = Catcher.running();
        Ui.card(var1, this.cx, var2, this.cw, 44);
        GuiUtil.roundedRect(var1, this.cx + 10, var2 + 10, 7, 7, 3, this.stateColor());
        var1.text(this.font, this.font.plainSubstrByWidth(var6 ? Catcher.status() : "Off", this.cw - 140), this.cx + 23, var2 + 9, this.stateColor(), false);
        var1.text(this.font, "This run: " + Catcher.caught() + " caught", this.cx + 23, var2 + 23, -6382936, false);
        this.ui.button(var1, this.font, "cGo", var6 ? "Stop" : "Start", this.cx + this.cw - 106, var2 + 13, 96, 18, this.pmx, this.pmy, !var6, () -> {
            if (Catcher.running()) {
                Catcher.stop(var4, "Stopped.");
            } else {
                Catcher.start(var4);
                this.onClose();
            }
        });
        var2 += 48;
        return this.keyRow(var1, "cKey", "Start / stop key", "Starts or stops Auto Catch. /h catch does the same.", var2, var5.key, var1x -> {
            var5.key = var1x;
            save();
        }) - 4;
    }

    private int catchMobs(GuiGraphicsExtractor var1, int var2, ModConfig.Catching var3) {
        int var4 = this.labelCard(
            var1,
            "Your list",
            "A mob counts when the name over its head contains the name here. Kill: hits it until it dies. Lasso: right-click to hook it, right-click again when REEL shows.",
            var2,
            10
        );
        var2 += var4 + 4;

        for (int var5 = 0; var5 < var3.targets.size(); var5++) {
            ModConfig.CatchTarget var6 = var3.targets.get(var5);
            byte var7 = 26;
            Ui.card(var1, this.cx, var2, this.cw, var7);
            var1.text(this.font, this.font.plainSubstrByWidth(var6.name, this.cw - 200), this.cx + 10, var2 + 9, var6.on ? -724230 : -6382936, false);
            int var8 = var5;
            this.ui
                .button(
                    var1, this.font, "cM" + var5, Catcher.METHODS[var6.method], this.cx + this.cw - 150, var2 + 5, 60, 16, this.pmx, this.pmy, false, () -> {
                        var6.method = (var6.method + 1) % Catcher.METHODS.length;
                        save();
                    }
                );
            this.ui.toggle(var1, "cOn" + var5, this.cx + this.cw - 80, var2 + 7, var6.on, () -> {
                var6.on = !var6.on;
                save();
            });
            this.ui.button(var1, this.font, "cDel" + var5, "✕", this.cx + this.cw - 30, var2 + 5, 20, 16, this.pmx, this.pmy, false, () -> {
                var3.targets.remove(var8);
                save();
            });
            var2 += var7 + 3;
        }

        var2 = this.textRow(var1, "cAdd", "Add a mob", "Type part of its name (as shown over its head) and press Enter.", var2 + 1, "", "name", 32, var1x -> {
            String var2x = var1x.trim();
            if (!var2x.isEmpty()) {
                var3.targets.add(new ModConfig.CatchTarget(var2x, 0));
            }
        });
        List var12 = Catcher.nearby(Minecraft.getInstance());
        var2 = this.sub(var1, "Around you now", var2);
        if (var12.isEmpty()) {
            int var14 = this.labelCard(
                var1, "No named mobs nearby", "Go where they are and open this again: the ones around you show up here to add with one click.", var2, 10
            );
            return var2 + var14 + 4;
        } else {
            for (int var13 = 0; var13 < var12.size(); var13++) {
                String var15 = (String)var12.get(var13);
                boolean var16 = var3.targets.stream().anyMatch(var1x -> var15.toLowerCase(Locale.ROOT).contains(var1x.name.toLowerCase(Locale.ROOT)));
                Ui.card(var1, this.cx, var2, this.cw, 22);
                var1.text(this.font, this.font.plainSubstrByWidth(var15, this.cw - 90), this.cx + 10, var2 + 7, var16 ? -6382936 : -724230, false);
                if (!var16) {
                    this.ui.button(var1, this.font, "cNear" + var13, "+ Add", this.cx + this.cw - 60, var2 + 3, 50, 16, this.pmx, this.pmy, false, () -> {
                        var3.targets.add(new ModConfig.CatchTarget(var15, 0));
                        save();
                    });
                } else {
                    var1.text(this.font, "on the list", this.cx + this.cw - 10 - this.font.width("on the list"), var2 + 7, -6382936, false);
                }

                var2 += 25;
            }

            return var2;
        }
    }

    private int catchHow(GuiGraphicsExtractor var1, int var2, ModConfig.Catching var3) {
        var2 = this.slider(
            var1,
            "cRange",
            "Search range",
            "Looks for mobs on your list this far around you.",
            var2,
            () -> var3.range,
            var1x -> var3.range = (int)var1x,
            8.0,
            64.0,
            2.0,
            BLOCKS_U
        );
        var2 = this.slider(
            var1,
            "cSlot",
            "Weapon slot",
            "Hotbar slot to hit with for Kill (0 = whatever you hold).",
            var2,
            () -> var3.weaponSlot,
            var1x -> var3.weaponSlot = (int)var1x,
            0.0,
            9.0,
            1.0,
            WHOLE
        );
        var2 = this.slider(
            var1, "cReach", "Hit reach", "How close it walks before hitting.", var2, () -> var3.reach, var1x -> var3.reach = var1x, 2.0, 4.5, 0.1, BL1
        );
        var2 = this.slider(var1, "cCps", "Clicks per second", "How fast it hits.", var2, () -> var3.cps, var1x -> var3.cps = (int)var1x, 2.0, 15.0, 1.0, WHOLE);
        var2 = this.slider(
            var1,
            "cLasso",
            "Lasso range",
            "How close it walks before throwing the Lasso.",
            var2,
            () -> var3.lassoRange,
            var1x -> var3.lassoRange = var1x,
            3.0,
            16.0,
            0.5,
            BL1
        );
        return this.slider(
            var1,
            "cReel",
            "Wait for REEL",
            "No REEL in this long: throws the Lasso again.",
            var2,
            () -> var3.reelWait,
            var1x -> var3.reelWait = (int)var1x,
            3.0,
            20.0,
            1.0,
            SECS
        );
    }

    private int catchHelp(GuiGraphicsExtractor var1, int var2, ModConfig.Catching var3) {
        return this.toggleRow(
            var1,
            "cAutoReel",
            "Auto Lasso Reel",
            "When you hunt yourself: holding a Lasso, it right-clicks once as soon as REEL shows.",
            var2,
            var3.autoReel,
            () -> var3.autoReel = !var3.autoReel
        );
    }

    private int failsafes(GuiGraphicsExtractor var1, int var2, ModConfig var3) {
        ModConfig.Failsafe var4 = var3.failsafe;
        this.sectionY[0] = var2 + this.scroll;
        var2 = this.sub(var1, "When one goes off", var2);
        var2 = this.dropdown(
            var1,
            "fsThen",
            "After stopping",
            "Failsafes always stop everything first." + (Failsafes.last().isEmpty() ? "" : " Last one: " + Failsafes.last() + "."),
            var2,
            Failsafes.THEN,
            var4.then,
            var1x -> var4.then = var1x
        );
        var2 = this.toggleRow(
            var1,
            "fsFlash",
            "Flash the window",
            "Blinks the Minecraft window in the taskbar until you click it, when a failsafe goes off.",
            var2,
            var4.flash,
            () -> var4.flash = !var4.flash
        );
        var2 = this.toggleRow(
            var1, "fsSound", "Alert sound", "Plays a sound when a failsafe stops something.", var2, var4.sound, () -> var4.sound = !var4.sound
        );
        this.sectionY[1] = var2 + this.scroll;
        var2 = this.sub(var1, "You", var2);
        var2 = this.toggleRow(var1, "fsDeath", "Death", "Stops when you die or fall into the void.", var2, var4.death, () -> var4.death = !var4.death);
        var2 = this.slider(
            var1,
            "fsHealth",
            "Low health",
            "Stops at this much of your health. 0 = off. Fishing also has its own in its Safety section.",
            var2,
            () -> var4.health,
            var1x -> var4.health = (int)var1x,
            0.0,
            90.0,
            5.0,
            new FishingScreen.Unit(1.0, "%", 0)
        );
        var2 = this.toggleRow(
            var1,
            "fsInv",
            "Full inventory",
            "Stops after 10 seconds without an empty slot. Leave it off if your drops go to sacks. Not for Altar and Craft, they fill it on purpose.",
            var2,
            var4.inventory,
            () -> var4.inventory = !var4.inventory
        );
        var2 = this.toggleRow(
            var1,
            "fsHand",
            "Empty hand",
            "Stops mining, foraging or fishing after 10 seconds with nothing in your hand.",
            var2,
            var4.emptyHand,
            () -> var4.emptyHand = !var4.emptyHand
        );
        this.sectionY[2] = var2 + this.scroll;
        var2 = this.sub(var1, "Macro", var2);
        var2 = this.slider(
            var1,
            "fsStuck",
            "Stuck",
            "Stops after this long without anything happening. 0 = off. Not for Altar and Craft, they wait for orders.",
            var2,
            () -> var4.stuckSec,
            var1x -> var4.stuckSec = (int)var1x,
            0.0,
            600.0,
            5.0,
            SECS
        );
        var2 = this.slider(
            var1,
            "fsHours",
            "Longest session",
            "Stops after this many hours. A minute without a macro starts a new session. 0 = off.",
            var2,
            () -> var4.hours,
            var1x -> var4.hours = (int)var1x,
            0.0,
            24.0,
            1.0,
            new FishingScreen.Unit(1.0, " h", 0)
        );
        this.sectionY[3] = var2 + this.scroll;
        var2 = this.sub(var1, "Server", var2);
        var2 = this.toggleRow(
            var1, "fsRestart", "Server restart", "Stops when the server says it will restart soon.", var2, var4.restart, () -> var4.restart = !var4.restart
        );
        var2 = this.toggleRow(
            var1,
            "fsRot",
            "Rotation check",
            "Stops everything if the server turns your camera (more than 2°). It only stops, whatever is set above.",
            var2,
            var4.rotation,
            () -> var4.rotation = !var4.rotation
        );
        var2 = this.toggleRow(
            var1,
            "fsTp",
            "Teleport check",
            "Stops everything if the server moves you more than a block. Your own warps and lag don't count. It only stops, whatever is set above.",
            var2,
            var4.teleport,
            () -> var4.teleport = !var4.teleport
        );
        var2 = this.toggleRow(
            var1,
            "fsVel",
            "Push check",
            "Stops everything if the server pushes you and it wasn't a hit (knockback right after damage, slime blocks and grappling hooks don't count).",
            var2,
            var4.velocity,
            () -> var4.velocity = !var4.velocity
        );
        if (var4.velocity) {
            var2 = this.slider(
                var1,
                "fsVelMin",
                "Push strength",
                "How hard a push has to be (blocks per tick). Walking is about 0.2, sprinting 0.28.",
                var2,
                () -> var4.velocityMin,
                var1x -> var4.velocityMin = var1x,
                0.1,
                3.0,
                0.05,
                new FishingScreen.Unit(1.0, "", 2)
            );
        }

        var2 = this.toggleRow(
            var1, "fsSlot", "Slot check", "Stops everything if the server changes which hotbar slot you hold.", var2, var4.slot, () -> var4.slot = !var4.slot
        );
        this.sectionY[4] = var2 + this.scroll;
        var2 = this.sub(var1, "Players", var2);
        var2 = this.toggleRow(
            var1,
            "fsInside",
            "Player inside you",
            "Stops everything when a player stands on the same block as you. NPCs don't count.",
            var2,
            var4.inside,
            () -> var4.inside = !var4.inside
        );
        var2 = this.toggleRow(
            var1,
            "fsNear",
            "Player nearby",
            "Stops everything when a player comes closer than the distance below. Off by default: hubs are busy.",
            var2,
            var4.players,
            () -> var4.players = !var4.players
        );
        if (var4.players) {
            var2 = this.slider(
                var1,
                "fsNearD",
                "Distance",
                "How close counts as nearby.",
                var2,
                () -> var4.playerDist,
                var1x -> var4.playerDist = (int)var1x,
                1.0,
                10.0,
                1.0,
                BLOCKS_U
            );
        }

        var2 = this.textRow(
            var1,
            "fsWl",
            "Player whitelist",
            "Comma separated names that never count (your friends, your co-op).",
            var2,
            var4.playerWhitelist,
            "names",
            200,
            var1x -> var4.playerWhitelist = var1x.trim()
        );
        this.sectionY[5] = var2 + this.scroll;
        var2 = this.sub(var1, "Chat", var2);
        var2 = this.toggleRow(
            var1,
            "fsWords",
            "Chat keywords",
            "Stops everything when someone else's chat line has one of the words below (as a whole word).",
            var2,
            var4.words,
            () -> var4.words = !var4.words
        );
        if (var4.words) {
            var2 = this.textRow(var1, "fsWordList", "Words", "Comma separated.", var2, var4.wordList, "words", 300, var1x -> var4.wordList = var1x.trim());
        }

        return this.toggleRow(
            var1,
            "fsMsg",
            "Message sound",
            "Plays a sound when someone messages you or says your name while a macro runs. Doesn't stop anything.",
            var2,
            var4.messages,
            () -> var4.messages = !var4.messages
        );
    }

    private int mineRot(GuiGraphicsExtractor var1, int var2, ModConfig var3) {
        ModConfig.Mining var4 = var3.mining;
        ModConfig.Profile var5 = Rotator.learned();
        double var6 = var5 != null ? var5.b : 115.0;
        var2 = this.slider(
            var1,
            "mSpeed",
            "Mining rotation multiplier",
            "How fast it turns from block to block, on top of the base pace (Rotations tab). Now: 90° in about " + turn90(var6, var4.speed / 100.0) + " ms.",
            var2,
            () -> var4.speed,
            var1x -> var4.speed = (int)var1x,
            20.0,
            300.0,
            5.0,
            TIMES
        );
        var2 = this.dropdown(
            var1,
            "mStyle",
            "Mining mode",
            var4.learn
                ? "Watches you mine by hand (macro off): the pause after a block breaks, how fast you turn to the next, where on a face you aim and how your hand drifts while holding. Turns still use the rotation engine's curve, tremor and smoothing."
                : "Fixed human-like defaults for the pause, turn pace, aim spread and drift.",
            var2,
            MINE_STYLES,
            var4.learn ? 0 : 1,
            var1x -> var4.learn = var1x == 0
        );
        if (var4.learn) {
            ModConfig.MineProfile var8 = Miner.profile(false);
            String var9 = Rotator.profileName();
            int var10 = var8 == null ? 0 : var8.samples;
            String var11 = var10 < 10
                ? "Learning " + var9 + ": " + var10 + "/10 block switches so far. Mine some mithril yourself; until then it uses the defaults."
                : var9
                    + " ("
                    + var10
                    + " switches): waits ~"
                    + Math.round(var8.switchMs)
                    + " ms (±"
                    + Math.round(var8.switchSd)
                    + ") after a break, turns 30° in ~"
                    + Math.round(70.0 + var8.b * (Math.log(8.5) / Math.log(2.0)))
                    + " ms, aims ~"
                    + Math.round(var8.spread * 100.0)
                    + "% off centre, drifts "
                    + String.format(Locale.US, "%.2f", var8.drift)
                    + "°/tick while holding.";
            int var12 = this.labelCard(var1, "What it learned", var11, var2, 90);
            this.ui.button(var1, this.font, "mForget", "Forget", this.cx + this.cw - 80, var2 + (var12 - 16) / 2, 70, 16, this.pmx, this.pmy, false, () -> {
                var4.profiles.remove(var9);
                save();
            });
            var2 += var12 + 4;
        }

        int var15 = this.labelCard(var1, "Feel", "Curve, tremor, overshoot and smoothing are shared with everything else in the Rotations tab.", var2, 90);
        this.ui
            .button(
                var1,
                this.font,
                "mRotOpen",
                "Open",
                this.cx + this.cw - 80,
                var2 + (var15 - 16) / 2,
                70,
                16,
                this.pmx,
                this.pmy,
                true,
                () -> Tabs.open(Tabs.Tab.ROTATIONS, AltarMacroClient.macro())
            );
        return var2 + var15 + 4;
    }

    private int mineWalk(GuiGraphicsExtractor var1, int var2, ModConfig var3) {
        ModConfig.Mining var4 = var3.mining;
        var2 = this.toggleRow(
            var1,
            "mWalkOn",
            "Walk to more mithril",
            "When nothing is in reach, walks (pathfinder, sprint and jumps from the Rotations tab) to the nearest mithril, preferring your priority.",
            var2,
            var4.walk,
            () -> var4.walk = !var4.walk
        );
        var2 = this.toggleRow(
            var1,
            "mCloser",
            "Move closer",
            "Only mines blocks within the radius below and walks closer to anything further away (even with Walk to more mithril off).",
            var2,
            var4.moveCloser,
            () -> var4.moveCloser = !var4.moveCloser
        );
        var2 = this.toggleRow(
            var1,
            "mChase",
            "Step to priority",
            "If only lesser mithril is in reach but your priority colour (or titanium) is a few blocks away, walks over to it instead of mining the edge of the vein.",
            var2,
            var4.chasePriority,
            () -> var4.chasePriority = !var4.chasePriority
        );
        if (var4.moveCloser) {
            var2 = this.slider(
                var1,
                "mCloserR",
                "Move closer radius",
                "Mines what's within this distance of your eyes; 4.5 = your full reach.",
                var2,
                () -> var4.closerRadius,
                var1x -> var4.closerRadius = var1x,
                1.5,
                4.5,
                0.1,
                BL
            );
        }

        if (var4.walk) {
            var2 = this.slider(
                var1,
                "mRange",
                "Search range",
                "How far it looks for mithril to walk to.",
                var2,
                () -> var4.scanRange,
                var1x -> var4.scanRange = (int)var1x,
                8.0,
                48.0,
                1.0,
                new FishingScreen.Unit(1.0, " bl", 0)
            );
        }

        return var2;
    }

    private static List<Block> searchBlocks(String var0, int var1) {
        if (ALL_BLOCKS == null) {
            ALL_BLOCKS = new ArrayList<>();

            for (Block var3 : BuiltInRegistries.BLOCK) {
                if (var3.asItem() != Items.AIR) {
                    ALL_BLOCKS.add(var3);
                }
            }
        }

        String var9 = var0.toLowerCase(Locale.ROOT).trim();
        ArrayList var10 = new ArrayList();
        ArrayList var4 = new ArrayList();
        if (var9.isEmpty()) {
            return var10;
        } else {
            for (Block var6 : ALL_BLOCKS) {
                String var7 = var6.getName().getString().toLowerCase(Locale.ROOT);
                String var8 = BuiltInRegistries.BLOCK.getKey(var6).getPath();
                if (var7.startsWith(var9) || var8.startsWith(var9.replace(' ', '_'))) {
                    var10.add(var6);
                } else if (var7.contains(var9) || var8.contains(var9.replace(' ', '_'))) {
                    var4.add(var6);
                }
            }

            var10.addAll(var4);
            return (List<Block>)(var10.size() > var1 ? var10.subList(0, var1) : var10);
        }
    }

    private static String blockId(Block var0) {
        return BuiltInRegistries.BLOCK.getKey(var0).toString();
    }

    private void openSearch() {
        this.editId = "mBlkSearch";
        this.editText = var0 -> {};
        this.editSet = null;
        this.editLo = this.editHi = null;
    }

    private int mineQol(GuiGraphicsExtractor g, int y, ModConfig f) {
        ModConfig.Mining m = f.mining;
        y = this.toggleRow(
            g, "mQolMine", "Auto mine whitelisted blocks",
            "Holds left click while your crosshair is on a block from the whitelist below, lets go when it isn't. It never turns your camera; you aim. Off while the Mining macro, commissions or routes run.",
            y, m.qolAutoMine, () -> m.qolAutoMine = !m.qolAutoMine
        );
        y = this.dropdown(
            g, "mQolPreset", "Whitelist preset",
            "Fills the whitelist with a ready-made set. Custom keeps your own list.",
            y, MiningQol.PRESETS, Math.clamp((long)m.qolPreset, 0, MiningQol.PRESETS.length - 1), v -> {
                MiningQol.applyPreset(v);
                save();
            }
        );
        y = this.blockList(g, y, m.qolBlocks, "Whitelisted blocks (" + m.qolBlocks.size() + ")", "Auto mine only holds left click on these. Search and click to add, X to remove.");
        y = this.toggleRow(
            g, "mQolAbility", "Auto ability",
            "Uses your pickaxe ability (Mining Speed Boost, Pickobulus...) a moment after it's off cooldown, while you're mining with a pickaxe or drill: lets go of left click, right-clicks, then holds left click again. Now: "
                + MiningQol.ability() + (MiningQol.abilityReady() ? " ready" : " on cooldown") + ".",
            y, m.qolAutoAbility, () -> m.qolAutoAbility = !m.qolAutoAbility
        );
        if (m.qolAutoAbility) {
            y = this.rangeSlider(
                g, "mQolDelay", "Delay after cooldown",
                "Waits this long (random between the two dots) after the ability is available before using it.",
                y, () -> m.qolAbilityMin, () -> m.qolAbilityMax, v -> m.qolAbilityMin = (int)v, v -> m.qolAbilityMax = (int)v, 0.0, 3000.0, 50.0, MILLIS
            );
        }
        return y;
    }

    private int mineCustom(GuiGraphicsExtractor var1, int var2, ModConfig var3) {
        return this.blockList(
            var1,
            var2,
            var3.mining.customBlocks,
            "Blocks to mine",
            "Search and click to add. Top of the list = mined first (each step down is worth the Priority vs turning degrees). Uses every setting below: move closer, walking, sneak, rotations, precision, tick gliding."
        );
    }

    private List<String> searchList;

    private int blockList(GuiGraphicsExtractor var1, int var2, List<String> var3, String var4, String var5) {
        String tag = Integer.toHexString(System.identityHashCode(var3));
        int var6 = this.labelCard(var1, var4, var5, var2, 10);
        var2 += var6 + 4;
        List var7 = Miner.blocks(var3);

        for (int var8 = 0; var8 < var7.size(); var8++) {
            Block var9 = (Block)var7.get(var8);
            Ui.card(var1, this.cx, var2, this.cw, 22);
            var1.item(new ItemStack(var9.asItem()), this.cx + 6, var2 + 3);
            var1.text(
                this.font, this.font.plainSubstrByWidth(var8 + 1 + ". " + var9.getName().getString(), this.cw - 120), this.cx + 28, var2 + 7, -724230, false
            );
            int var10 = var8;
            if (var8 > 0) {
                this.ui.button(var1, this.font, "mCUp" + tag + var8, "↑", this.cx + this.cw - 60, var2 + 3, 22, 16, this.pmx, this.pmy, false, () -> {
                    Collections.swap(var3, var10, var10 - 1);
                    save();
                });
            }

            this.ui.button(var1, this.font, "mCDel" + tag + var8, "✕", this.cx + this.cw - 32, var2 + 3, 22, 16, this.pmx, this.pmy, false, () -> {
                if (var10 < var3.size()) {
                    var3.remove(var10);
                }

                save();
            });
            var2 += 24;
        }

        boolean var22 = "mBlkSearch".equals(this.editId) && (this.searchList == null || this.searchList == var3);
        Ui.card(var1, this.cx, var2, this.cw, 26);
        int var23 = this.cx + 6;
        int var24 = this.cw - 12;
        int var11 = var2 + 5;
        GuiUtil.roundedRect(
            var1, var23, var11, var24, 16, 5, var22 ? Theme.accent() : (Ui.in(this.pmx, this.pmy, var23, var11, var24, 16) ? 822083583 : 419430399)
        );
        GuiUtil.roundedRect(var1, var23 + 1, var11 + 1, var24 - 2, 14, 4, Theme.field());
        String var12 = var22 ? this.editBuf.toString() : "";
        var1.text(
            this.font,
            var12.isEmpty() && !var22 ? "Search blocks..." : this.font.plainSubstrByWidth(var12, var24 - 12, true),
            var23 + 5,
            var11 + 4,
            var12.isEmpty() && !var22 ? -8948865 : -724230,
            false
        );
        if (var22 && System.currentTimeMillis() / 500L % 2L == 0L) {
            int var13 = var23 + 5 + this.font.width(this.font.plainSubstrByWidth(var12, var24 - 12, true)) + 1;
            var1.fill(var13, var11 + 3, var13 + 1, var11 + 13, -724230);
        }

        this.ui.hit(var23, var11, var24, 16, () -> {
            this.editBuf.setLength(0);
            this.searchList = var3;
            this.openSearch();
        });
        var2 += 30;
        if (var22 && !var12.isBlank()) {
            List<Block> var25 = searchBlocks(var12, 10);
            if (var25.isEmpty()) {
                var1.text(this.font, "No block matches \"" + var12 + "\"", this.cx + 8, var2 + 2, -6382936, false);
                var2 += 14;
            }

            for (Block var15 : var25) {
                String var16 = blockId(var15);
                boolean var17 = var3.contains(var16);
                boolean var18 = Ui.in(this.pmx, this.pmy, this.cx, var2, this.cw, 20);
                GuiUtil.roundedRect(var1, this.cx, var2, this.cw, 20, 5, var18 ? 553648127 : 218103807);
                var1.item(new ItemStack(var15.asItem()), this.cx + 4, var2 + 2);
                var1.text(
                    this.font,
                    this.font.plainSubstrByWidth(var15.getName().getString(), this.cw / 2),
                    this.cx + 26,
                    var2 + 6,
                    var17 ? Theme.accent() : -724230,
                    false
                );
                String var19 = var16.replace("minecraft:", "");
                var1.text(
                    this.font,
                    this.font.plainSubstrByWidth(var17 ? "added" : var19, this.cw / 2 - 40),
                    this.cx + this.cw - 8 - this.font.width(this.font.plainSubstrByWidth(var17 ? "added" : var19, this.cw / 2 - 40)),
                    var2 + 6,
                    -6382936,
                    false
                );
                this.ui.hit(this.cx, var2, this.cw, 20, () -> {
                    if (!var3.contains(var16)) {
                        var3.add(var16);
                    }

                    save();
                    this.openSearch();
                });
                var2 += 22;
            }
        }

        return var2;
    }

    private int mineComm(GuiGraphicsExtractor var1, int var2, ModConfig var3) {
        ModConfig.Mining var4 = var3.mining;
        Minecraft var5 = Minecraft.getInstance();
        int var6 = this.labelCard(
            var1,
            "How it works",
            "/warp forge, walks to the Emissary and right-clicks it, claims every finished commission, then does the easiest open one: titanium, then mithril, then Glacite Walkers (pickaxe), then Goblins (weapon). \"Commission Complete\" in chat sends it back to claim. Claimed this run: "
                + Commissions.claimed()
                + ". /h comm starts or stops it.",
            var2,
            100
        );
        boolean var7 = Commissions.running();
        this.ui
            .button(
                var1, this.font, "mCommGo", var7 ? "Stop" : "Start", this.cx + this.cw - 90, var2 + (var6 - 18) / 2, 80, 18, this.pmx, this.pmy, !var7, () -> {
                    if (Commissions.running()) {
                        Commissions.stop(var5, "Stopped.");
                    } else {
                        var4.mode = 2;
                        save();
                        Commissions.start(var5);
                        this.onClose();
                    }
                }
            );
        var2 += var6 + 4;
        var2 = this.toggleRow(
            var1,
            "mCommSlay",
            "Slayer commissions",
            "Also takes Goblin Slayer and Glacite Walker Slayer. Off = mining commissions only.",
            var2,
            var4.commSlayers,
            () -> var4.commSlayers = !var4.commSlayers
        );
        var2 = this.slider(
            var1,
            "mPickSlot",
            "Pickaxe slot",
            "Hotbar slot of your pickaxe / drill (mining and Glacite Walkers).",
            var2,
            () -> var4.pickaxeSlot + 1,
            var1x -> var4.pickaxeSlot = (int)var1x - 1,
            1.0,
            9.0,
            1.0,
            WHOLE
        );
        var2 = this.slider(
            var1,
            "mWeapSlot",
            "Weapon slot",
            "Hotbar slot of the weapon it uses on Goblins.",
            var2,
            () -> var4.weaponSlot + 1,
            var1x -> var4.weaponSlot = (int)var1x - 1,
            1.0,
            9.0,
            1.0,
            WHOLE
        );
        var2 = this.sub(var1, "Spots", var2);
        var6 = this.labelCard(
            var1, "Emissary", var4.emissaryX + " " + var4.emissaryY + " " + var4.emissaryZ + ". The one it walks to after /warp forge.", var2, 90
        );
        this.ui.button(var1, this.font, "mEmHere", "Set here", this.cx + this.cw - 80, var2 + (var6 - 16) / 2, 70, 16, this.pmx, this.pmy, false, () -> {
            if (var5.player != null) {
                BlockPos var2x = var5.player.blockPosition();
                var4.emissaryX = var2x.getX();
                var4.emissaryY = var2x.getY();
                var4.emissaryZ = var2x.getZ();
                save();
            }
        });
        var2 += var6 + 4;

        for (Commissions.Area var9 : Commissions.AREAS) {
            BlockPos var10 = Commissions.spot(var9);
            boolean var11 = Commissions.customSpot(var9);
            var6 = this.labelCard(
                var1,
                var9.name(),
                var10.getX() + " " + var10.getY() + " " + var10.getZ() + (var11 ? " (yours)" : " (built-in estimate: stand in the area and Set here)"),
                var2,
                160
            );
            this.ui
                .button(
                    var1,
                    this.font,
                    "mSpot" + var9.key(),
                    "Set here",
                    this.cx + this.cw - 80,
                    var2 + (var6 - 16) / 2,
                    70,
                    16,
                    this.pmx,
                    this.pmy,
                    false,
                    () -> Commissions.setSpotHere(var5, var9)
                );
            if (var11) {
                this.ui
                    .button(
                        var1,
                        this.font,
                        "mSpotR" + var9.key(),
                        "Reset",
                        this.cx + this.cw - 150,
                        var2 + (var6 - 16) / 2,
                        64,
                        16,
                        this.pmx,
                        this.pmy,
                        false,
                        () -> Commissions.resetSpot(var5, var9)
                    );
            }

            var2 += var6 + 4;
        }

        return var2;
    }

    private int routeSteps(GuiGraphicsExtractor var1, int var2, String var3, Routes.Book var4, ModConfig.Route var5, int var6) {
        for (int var7 = 0; var7 < var5.steps.size(); var7++) {
            ModConfig.RouteStep var8 = var5.steps.get(var7);
            Ui.card(var1, this.cx, var2, this.cw, 18);
            String var10 = var8.type;

            String var9 = switch (var10) {
                case "warp" -> "Etherwarp";
                case "mine" -> "Mine";
                default -> "Walk";
            };
            var10 = var8.type.equals("mine") ? " (" + String.join(", ", var8.blocks.stream().map(var0 -> var0.replace("minecraft:", "")).toList()) + ")" : "";
            var1.text(
                this.font,
                this.font.plainSubstrByWidth(var7 + 1 + ". " + var9 + " " + var8.x + " " + var8.y + " " + var8.z + var10, this.cw - 40),
                this.cx + 8,
                var2 + 5,
                var7 == var6 ? Theme.accent() : -724230,
                false
            );
            int var13 = var7;
            this.ui.button(var1, this.font, var3 + var7, "✕", this.cx + this.cw - 26, var2 + 1, 20, 16, this.pmx, this.pmy, false, () -> {
                var4.halt(Minecraft.getInstance());
                if (var13 < var5.steps.size()) {
                    var5.steps.remove(var13);
                }

                save();
            });
            var2 += 20;
        }

        return var2 + 4;
    }

    private int mineRoutes(GuiGraphicsExtractor var1, int var2, ModConfig var3) {
        ModConfig.Mining var4 = var3.mining;
        Minecraft var5 = Minecraft.getInstance();
        ArrayList<String> var6 = new ArrayList<>(var4.routes.keySet());
        if (var6.isEmpty()) {
            int var7 = this.labelCard(
                var1,
                "No routes yet",
                "Make one below, or in game: /h add walk, /h add warp (looks at the block to etherwarp onto), /h add minable [blocks] (mines them from where you stand).",
                var2,
                10
            );
            var2 += var7 + 4;
        } else {
            String[] var23 = var6.toArray(new String[0]);
            int var8 = Math.max(0, var6.indexOf(var4.route));
            var2 = this.dropdown(
                var1,
                "mRouteSel",
                "Route",
                var4.route.isEmpty() ? "None loaded: pick one to load it and show its waypoints." : "Loaded; its waypoints are drawn in the world.",
                var2,
                var23,
                var4.route.isEmpty() ? -1 : var8,
                var3x -> {
                    if (Routes.running()) {
                        Routes.stop(var5, null);
                    }

                    var4.route = var6.get(var3x);
                    var4.showRoute = true;
                }
            );
        }

        ModConfig.Route var24 = Routes.current();
        if (var24 != null) {
            boolean var25 = Routes.running();
            int var9 = this.labelCard(
                var1,
                var4.route + ": " + var24.steps.size() + " step" + (var24.steps.size() == 1 ? "" : "s"),
                var25 ? Routes.status() : "Runs the steps in order and loops. Etherwarp needs an Aspect of the Void in your hotbar.",
                var2,
                250
            );
            int var10 = var2 + (var9 - 16) / 2;
            this.ui.button(var1, this.font, "mRtGo", var25 ? "Stop" : "Start", this.cx + this.cw - 70, var10, 60, 16, this.pmx, this.pmy, !var25, () -> {
                if (Routes.running()) {
                    Routes.stop(var5, "Stopped.");
                } else {
                    var4.mode = 3;
                    save();
                    Routes.start(var5);
                    if (Routes.running()) {
                        this.onClose();
                    }
                }
            });
            this.ui
                .button(
                    var1, this.font, "mRtShow", var4.showRoute ? "Hide" : "Show", this.cx + this.cw - 136, var10, 60, 16, this.pmx, this.pmy, false, () -> {
                        var4.showRoute = !var4.showRoute;
                        save();
                    }
                );
            this.ui
                .button(
                    var1,
                    this.font,
                    "mRtDel",
                    "Delete",
                    this.cx + this.cw - 202,
                    var10,
                    60,
                    16,
                    this.pmx,
                    this.pmy,
                    false,
                    () -> Routes.delete(var5, Routes.MINING, var4.route)
                );
            this.ui
                .button(
                    var1,
                    this.font,
                    "mRtUn",
                    "Unload",
                    this.cx + this.cw - 268,
                    var10,
                    60,
                    16,
                    this.pmx,
                    this.pmy,
                    false,
                    () -> Routes.unload(var5, Routes.MINING)
                );
            var2 += var9 + 4;
            var2 = this.routeSteps(var1, var2, "mRtX", Routes.MINING, var24, var25 ? Routes.index() : -1);
        }

        var2 = this.textRow(
            var1, "mRtNew", "New route", "Type a name and press Enter: it becomes the loaded route, then add steps in game.", var2, "", "name", 24, var1x -> {
                String var2x = var1x.trim().replaceAll("\\s+", "_");
                if (!var2x.isEmpty()) {
                    Routes.create(var5, Routes.MINING, var2x);
                }
            }
        );
        var2 = this.sub(var1, "Waypoints", var2);
        var2 = this.toggleRow(
            var1,
            "mRtEdit",
            "Allow route editing",
            "Right-click a waypoint in game with an empty hand to change its place in the route or delete it.",
            var2,
            var4.routeEdit,
            () -> var4.routeEdit = !var4.routeEdit
        );
        int var26 = this.labelCard(var1, "Colour", "Fill and border colour of the waypoint blocks.", var2, 154);

        for (int var28 = 0; var28 < SWATCHES.length; var28++) {
            int var29 = this.cx + this.cw - 10 - (SWATCHES.length - var28) * 18;
            int var11 = var2 + (var26 - 14) / 2;
            boolean var12 = (var4.waypointColor & 16777215) == SWATCHES[var28];
            GuiUtil.roundedRect(var1, var29 - 1, var11 - 1, 16, 16, 4, var12 ? -1 : 822083583);
            GuiUtil.roundedRect(var1, var29, var11, 14, 14, 3, 0xFF000000 | SWATCHES[var28]);
            int var13 = SWATCHES[var28];
            this.ui.hit(var29, var11, 14, 14, () -> {
                var4.waypointColor = var13;
                save();
            });
        }

        var2 += var26 + 4;
        var2 = this.textRow(
            var1,
            "mWpHex",
            "Custom colour",
            "Any hex colour, like 6EE7A8.",
            var2,
            String.format("%06X", var4.waypointColor & 16777215),
            "RRGGBB",
            7,
            var1x -> {
                try {
                    var4.waypointColor = Integer.parseInt(var1x.replace("#", "").trim(), 16) & 16777215;
                } catch (NumberFormatException var3x) {
                }
            }
        );
        var2 = this.slider(
            var1,
            "mWpFill",
            "Fill opacity",
            "How see-through the coloured block is.",
            var2,
            () -> var4.waypointOpacity,
            var1x -> var4.waypointOpacity = (int)var1x,
            0.0,
            100.0,
            1.0,
            PCT
        );
        var2 = this.slider(
            var1,
            "mWpBorder",
            "Border opacity",
            "The thin outline around each waypoint.",
            var2,
            () -> var4.waypointBorder,
            var1x -> var4.waypointBorder = (int)var1x,
            0.0,
            100.0,
            1.0,
            PCT
        );
        var26 = this.labelCard(
            var1,
            "Commands",
            "/h add walk | warp | minable [blocks]   /h route new | load | unload | delete <name>   /h route start | stop | list | remove [n|last] | clear | show | hide",
            var2,
            10
        );
        return var2 + var26 + 4;
    }

    private static long turn90(double var0, double var2) {
        double var4 = (70.0 + Math.max(75.0, var0) * (Math.log(23.5) / Math.log(2.0))) / Math.max(0.1, var2);
        double var6 = Math.max(60, ModConfig.get().rotation.maxSpeed) * Math.max(0.1, var2);
        return Math.round(Math.max(var4, Math.min(2500.0, 198.00000000000003 / var6 * 1000.0)));
    }

    private int rotSpeed(GuiGraphicsExtractor var1, int var2, ModConfig var3) {
        ModConfig.Rotation var4 = var3.rotation;
        ModConfig.Profile var5 = Rotator.learned();
        double var6 = var5 != null ? var5.b : 115.0;
        String var8 = !var4.learn
            ? "Self-learning is off, so the base is the default pace"
            : (
                var5 == null
                    ? "Still learning you (" + n(Rotator.profile(false)) + "/8 flicks), so the base is the default pace for now"
                    : "Base learned from " + Rotator.profileName() + "'s own mouse"
            );
        int var9 = this.labelCard(var1, "Base pace", var8 + ": a 90° turn takes about " + turn90(var6, 1.0) + " ms.", var2, 90);
        var2 += var9 + 4;
        var2 = this.slider(
            var1,
            "rSpeed",
            "Rotation multiplier",
            "For everything except fishing (fishing has its own in the Fishing tab). Multiplies the base pace. 1.00× = exactly the base, 2.00× = twice as fast, 0.50× = half. Now: 90° in about "
                + turn90(var6, var4.speed / 100.0)
                + " ms.",
            var2,
            () -> var4.speed,
            var1x -> var4.speed = (int)var1x,
            20.0,
            300.0,
            5.0,
            TIMES
        );
        return this.slider(
            var1,
            "rMax",
            "Top turn speed (°/s)",
            "A hard cap on how fast any turn can get at its fastest point, at 1.00×. It scales with every multiplier (mining, fishing, this one), so 0.60× tops out at 60% of this. Lower = calmer turns.",
            var2,
            () -> var4.maxSpeed,
            var1x -> var4.maxSpeed = (int)var1x,
            120.0,
            1500.0,
            10.0,
            WHOLE
        );
    }

    private static int n(ModConfig.Profile var0) {
        return var0 == null ? 0 : var0.samples;
    }

    private int rotFeel(GuiGraphicsExtractor var1, int var2, ModConfig var3) {
        ModConfig.Rotation var4 = var3.rotation;
        var2 = this.dropdown(
            var1,
            "rShape",
            "Speed profile",
            "How speed builds and fades in a turn. Min-jerk: smooth bell. Damped: leaves fast, settles in slowly (a critically damped spring, from ABCurves' ProDMP). Smoothed: min-jerk through ABCurves' 5-tap filter.",
            var2,
            Rotator.SHAPES,
            Math.clamp(var4.curveShape, 0, 2),
            var1x -> var4.curveShape = var1x
        );
        var2 = this.slider(
            var1,
            "rCurve",
            "Curve",
            "How much turns arc (a lopsided Bézier path) instead of going straight. 100% = as much as you do (when learned).",
            var2,
            () -> var4.curve,
            var1x -> var4.curve = (int)var1x,
            0.0,
            300.0,
            10.0,
            PCT
        );
        var2 = this.slider(
            var1,
            "rJitter",
            "Tremor",
            "Tiny hand shake while turning; bigger mid-flick, steadier when slow.",
            var2,
            () -> var4.jitter,
            var1x -> var4.jitter = (int)var1x,
            0.0,
            300.0,
            10.0,
            PCT
        );
        var2 = this.slider(
            var1,
            "rOver",
            "Overshoot",
            var4.learn
                ? "Not used while self-learning knows you: it overshoots as often as you do."
                : "Chance a long turn goes a little too far and corrects back.",
            var2,
            () -> var4.overshootChance,
            var1x -> var4.overshootChance = (int)var1x,
            0.0,
            100.0,
            5.0,
            PCT
        );
        var2 = this.slider(
            var1,
            "rSmooth",
            "Smoothing",
            "How softly it glides after a moving target instead of stepping each tick.",
            var2,
            () -> var4.smoothing,
            var1x -> var4.smoothing = (int)var1x,
            0.0,
            300.0,
            10.0,
            PCT
        );
        return this.toggleRow(
            var1,
            "rReact",
            "Reaction delay",
            "Waits a human reaction time (about 80-220 ms) before starting a new turn.",
            var2,
            var4.reaction,
            () -> var4.reaction = !var4.reaction
        );
    }

    private int rotLearn(GuiGraphicsExtractor var1, int var2, ModConfig var3) {
        ModConfig.Rotation var4 = var3.rotation;
        var2 = this.toggleRow(
            var1,
            "rLearn",
            "Self-learning",
            "Watches how you turn your mouse while you play (speed, how snappy, overshoot, curve) and copies it. Each account learns on its own and keeps adjusting as you play. Off = a fixed default base.",
            var2,
            var4.learn,
            () -> var4.learn = !var4.learn
        );
        if (!var4.learn) {
            return var2;
        } else {
            ModConfig.Profile var5 = Rotator.profile(false);
            String var6 = Rotator.profileName();
            int var7 = n(var5);
            String var8;
            if (var7 < 8) {
                var8 = "Learning " + var6 + ": " + var7 + "/8 flicks so far. Just play and look around; until then it uses the default base.";
            } else {
                String var9 = var5.peakAt < 0.4 ? "snappy" : (var5.peakAt > 0.52 ? "smooth" : "in between");
                var8 = var6
                    + " ("
                    + var7
                    + " flicks): 90° in about "
                    + turn90(var5.b, 1.0)
                    + " ms, "
                    + var9
                    + ", overshoots "
                    + Math.round(var5.overshootRate * 100.0)
                    + "% of the time by ~"
                    + Math.round(var5.overshootSize * 100.0)
                    + "%, "
                    + (var5.curve < 0.04 ? "fairly straight" : (var5.curve < 0.09 ? "slightly curved" : "curved"))
                    + " turns.";
            }

            int var11 = this.labelCard(var1, "What it learned", var8, var2, 90);
            this.ui.button(var1, this.font, "rReset", "Forget", this.cx + this.cw - 80, var2 + (var11 - 16) / 2, 70, 16, this.pmx, this.pmy, false, () -> {
                var4.profiles.remove(var6);
                var4.samples = 0;
                save();
            });
            return var2 + var11 + 4;
        }
    }

    private int rotWalk(GuiGraphicsExtractor var1, int var2, ModConfig var3) {
        ModConfig.Rotation var4 = var3.rotation;
        var2 = this.toggleRow(
            var1,
            "wSprint",
            "Sprint",
            "Runs on clear stretches when walking somewhere (melee chasing, recording start block, /h lookAt).",
            var2,
            var4.walkSprint,
            () -> var4.walkSprint = !var4.walkSprint
        );
        var2 = this.toggleRow(
            var1,
            "wJump",
            "Sprint-jump",
            "Off: only jumps where it has to (a block up, a gap, out of water). On: also keeps jumping while it sprints.",
            var2,
            var4.sprintJump,
            () -> var4.sprintJump = !var4.sprintJump
        );
        var2 = this.toggleRow(
            var1,
            "wAotv",
            "AOTV on long stretches",
            "Right-clicks the Aspect of the Void (or End) to jump ahead when 40+ blocks of straight path are left and you have 100+ mana. Your old item comes back right after.",
            var2,
            var4.walkAotv,
            () -> var4.walkAotv = !var4.walkAotv
        );
        var2 = this.slider(
            var1,
            "wFall",
            "Longest drop",
            "The highest ledge it walks off. Drops over 3 blocks cost extra, so it only takes them when they save a good bit of walking (and fall damage).",
            var2,
            () -> var4.fallHeight,
            var1x -> var4.fallHeight = (int)var1x,
            3.0,
            20.0,
            1.0,
            BLOCKS_U
        );
        return this.toggleRow(
            var1,
            "wFree",
            "Look around while walking",
            "Off: always turns to face where it walks. On: moving your mouse takes over the camera, and it walks sideways or backwards along the path until 1.5 s after you stop.",
            var2,
            var4.lookAround,
            () -> var4.lookAround = !var4.lookAround
        );
    }

    private int rodCard(GuiGraphicsExtractor var1, int var2) {
        LocalPlayer var3 = Minecraft.getInstance().player;
        int var4 = var3 == null ? -1 : HotbarResolver.findRod(var3, cfg());
        String var5 = var3 == null
            ? "Picks the fishing rod from your hotbar by itself."
            : (
                var4 < 0
                    ? "No fishing rod in your hotbar right now."
                    : "Found: " + var3.getInventory().getItem(var4).getHoverName().getString() + " (slot " + (var4 + 1) + ")."
            );
        int var6 = this.labelCard(var1, "Rod", var5, var2, 30);
        if (var3 != null && var4 >= 0) {
            GuiUtil.item(var1, var3.getInventory().getItem(var4), this.cx + this.cw - 26, var2 + (var6 - 16) / 2, 16.0F);
        }

        return var2 + var6 + 4;
    }

    private int safetyBody(GuiGraphicsExtractor var1, int var2, ModConfig var3) {
        ModConfig.Safety var4 = var3.safety;
        var2 = this.healthCard(var1, var2, var4);
        var2 = this.sub(var1, "Pause rules", var2);
        var2 = this.slider(
            var1,
            "minHealth",
            "Min health",
            "Pause at or below this many hearts.",
            var2,
            () -> var4.minHealth,
            var1x -> var4.minHealth = var1x,
            1.0,
            20.0,
            1.0,
            HEART
        );
        var2 = this.slider(
            var1,
            "drift",
            "Max drift",
            "Pause if you move farther than this from your fishing spot.",
            var2,
            () -> var4.maxDriftBlocks,
            var1x -> var4.maxDriftBlocks = var1x,
            0.5,
            5.0,
            0.25,
            BL
        );
        var2 = this.slider(
            var1,
            "errors",
            "Max errors",
            "Pause after this many failures without a bite.",
            var2,
            () -> var3.timing.maxFailuresInRow,
            var1x -> var3.timing.maxFailuresInRow = (int)var1x,
            1.0,
            10.0,
            1.0,
            WHOLE
        );
        var2 = this.toggleRow(
            var1,
            "fullInv",
            "Full inventory",
            "Pause when there are no empty slots.",
            var2,
            var4.pauseOnFullInventory,
            () -> var4.pauseOnFullInventory = !var4.pauseOnFullInventory
        );
        var2 = this.toggleRow(
            var1,
            "kb",
            "Knockback check",
            "After damage knocks you back, keep fishing if you settle near your spot.",
            var2,
            var4.knockbackCheck,
            () -> var4.knockbackCheck = !var4.knockbackCheck
        );
        var2 = this.slider(
            var1,
            "spot",
            "Spot range",
            "Farthest a knockback may leave you from your original fishing spot.",
            var2,
            () -> var4.knockbackRangeBlocks,
            var1x -> var4.knockbackRangeBlocks = var1x,
            1.0,
            6.0,
            0.5,
            BL
        );
        var2 = this.sub(var1, "Anti-AFK", var2);
        return this.toggleRow(
            var1,
            "afk",
            "Anti-AFK",
            "Slowly move the camera a little while waiting for a bite. With 90° look down on, only sideways.",
            var2,
            var3.antiAfk.enabled,
            () -> var3.antiAfk.enabled = !var3.antiAfk.enabled
        );
    }

    private int healthCard(GuiGraphicsExtractor var1, int var2, ModConfig.Safety var3) {
        LocalPlayer var4 = Minecraft.getInstance().player;
        List<String> var5 = this.wrap(
            "Menus and chat pause fishing; it picks up again when you close them. Other pauses need a restart (start/stop key twice).", this.cw - 20
        );
        int var6 = 32 + var5.size() * 10 + 6;
        Ui.card(var1, this.cx, var2, this.cw, var6);
        if (var4 != null) {
            float var7 = var4.getHealth();
            float var8 = Math.max(1.0F, var4.getMaxHealth());
            boolean var9 = var7 <= var3.minHealth;
            var1.text(this.font, String.format(Locale.US, "Health %.0f / %.0f", var7, var8), this.cx + 10, var2 + 8, -724230, false);
            int var10 = this.cw - 20;
            GuiUtil.roundedRect(var1, this.cx + 10, var2 + 20, var10, 4, 2, 687865855);
            int var11 = Math.round(var10 * Math.min(1.0F, var7 / var8));
            if (var11 > 0) {
                GuiUtil.roundedRect(var1, this.cx + 10, var2 + 20, var11, 4, 2, var9 ? -495247 : -11870592);
            }

            int var12 = this.cx + 10 + Math.round(var10 * (float)Math.min(1.0, var3.minHealth / var8));
            var1.fill(var12, var2 + 18, var12 + 1, var2 + 26, -1056964609);
        } else {
            var1.text(this.font, "Health shows here in game.", this.cx + 10, var2 + 8, -6382936, false);
        }

        int var13 = var2 + 32;

        for (String var15 : var5) {
            var1.text(this.font, var15, this.cx + 10, var13, -6382936, false);
            var13 += 10;
        }

        return var2 + var6 + 4;
    }

    private int hudBody(GuiGraphicsExtractor var1, int var2, ModConfig var3) {
        ModConfig.Hud var4 = var3.hud;
        var2 = this.toggleRow(var1, "showHud", "Show HUD", "The status panel on screen while you play.", var2, var3.showHud, () -> var3.showHud = !var3.showHud);
        var2 = this.toggleRow(var1, "compact", "Compact mode", "Only show the title and current state.", var2, var4.compact, () -> var4.compact = !var4.compact);
        var2 = this.toggleRow(
            var1,
            "progress",
            "Progress bar",
            "What it's waiting for and how long is left.",
            var2,
            var4.showProgress,
            () -> var4.showProgress = !var4.showProgress
        );
        var2 = this.toggleRow(
            var1, "health", "Health bar", "Your health next to the pause limit.", var2, var4.showHealth, () -> var4.showHealth = !var4.showHealth
        );
        var2 = this.toggleRow(
            var1, "feed", "Activity feed", "The last few things that happened.", var2, var4.showEvents, () -> var4.showEvents = !var4.showEvents
        );
        var2 = this.sub(var1, "Position", var2);
        ModConfig.Corner[] var5 = ModConfig.Corner.values();
        Ui.card(var1, this.cx, var2, this.cw, 36);
        Ui.label(var1, this.font, "Corner", null, this.cx + 10, var2 + 14, 80);
        int var6 = this.cx + 70;
        int var7 = this.cw - 80;
        int var8 = var7 / var5.length;
        GuiUtil.roundedRect(var1, var6, var2 + 9, var8 * var5.length, 18, 6, 419430399);

        for (int var9 = 0; var9 < var5.length; var9++) {
            ModConfig.Corner var10 = var5[var9];
            boolean var11 = var4.corner == var10;
            boolean var12 = Ui.in(this.pmx, this.pmy, var6 + var9 * var8, var2 + 9, var8, 18);
            if (var11) {
                GuiUtil.roundedRect(var1, var6 + var9 * var8 + 1, var2 + 10, var8 - 2, 16, 5, Theme.accent(144));
            } else if (var12) {
                GuiUtil.roundedRect(var1, var6 + var9 * var8 + 1, var2 + 10, var8 - 2, 16, 5, 352321535);
            }

            String var13 = this.font.plainSubstrByWidth(var10.label(), var8 - 6);
            var1.text(this.font, var13, var6 + var9 * var8 + (var8 - this.font.width(var13)) / 2, var2 + 14, var11 ? -724230 : -6382936, false);
            this.ui.hit(var6 + var9 * var8, var2 + 9, var8, 18, () -> {
                var4.corner = var10;
                save();
            });
        }

        var2 += 40;
        var2 = this.slider(
            var1,
            "opacity",
            "Opacity",
            "How see-through the panel is.",
            var2,
            () -> var4.opacityPercent,
            var1x -> var4.opacityPercent = (int)var1x,
            20.0,
            100.0,
            5.0,
            PCT
        );
        Ui.card(var1, this.cx, var2, this.cw, 36);
        Ui.label(var1, this.font, "Move the HUD", "Drag it anywhere on screen (sets the corner to Custom).", this.cx + 10, var2 + 7, this.cw - 110);
        this.ui.button(var1, this.font, "dragHud", "Drag HUD", this.cx + this.cw - 90, var2 + 10, 80, 16, this.pmx, this.pmy, true, () -> {
            var3.showHud = true;
            save();
            if (AutoFishClient.hud() != null) {
                Minecraft.getInstance().gui.setScreen(new HudEditScreen(this, AutoFishClient.hud()));
            }
        });
        return var2 + 40;
    }

    private int soundsBody(GuiGraphicsExtractor var1, int var2, ModConfig var3) {
        ModConfig.Sounds var4 = var3.sounds;
        var2 = this.sub(var1, "Play when", var2);
        var2 = this.toggleRow(
            var1,
            "sToggle",
            "Start / stop",
            "When you start or stop the mod, or flip the 90° toggle.",
            var2,
            var4.onToggle,
            () -> var4.onToggle = !var4.onToggle
        );
        var2 = this.toggleRow(var1, "sBite", "Bite", "When a bite is detected.", var2, var4.onBite, () -> var4.onBite = !var4.onBite);
        var2 = this.toggleRow(
            var1, "sSweep", "Area cleared", "When nearby sea creatures have been cleared.", var2, var4.onSweep, () -> var4.onSweep = !var4.onSweep
        );
        var2 = this.sub(var1, "Sound effect", var2);
        Ui.card(var1, this.cx, var2, this.cw, 36);
        Ui.label(var1, this.font, "Effect", "Click the arrows to pick one; it plays so you can hear it.", this.cx + 10, var2 + 7, this.cw - 200);
        ModConfig.Effect[] var5 = ModConfig.Effect.values();
        int var6 = this.cx + this.cw - 180;
        this.ui.button(var1, this.font, "fxPrev", "‹", var6, var2 + 10, 16, 16, this.pmx, this.pmy, false, () -> {
            var4.effect = var5[(var4.effect.ordinal() + var5.length - 1) % var5.length];
            save();
            SoundFx.play(1.0F);
        });
        GuiUtil.roundedRect(var1, var6 + 20, var2 + 10, 76, 16, 5, Theme.field());
        String var7 = this.font.plainSubstrByWidth(var4.effect.label(), 72);
        var1.text(this.font, var7, var6 + 20 + (76 - this.font.width(var7)) / 2, var2 + 14, -724230, false);
        this.ui.button(var1, this.font, "fxNext", "›", var6 + 100, var2 + 10, 16, 16, this.pmx, this.pmy, false, () -> {
            var4.effect = var4.effect.next();
            save();
            SoundFx.play(1.0F);
        });
        this.ui.button(var1, this.font, "fxTest", "Test", var6 + 122, var2 + 10, 48, 16, this.pmx, this.pmy, true, () -> SoundFx.play(1.0F));
        var2 += 40;
        return this.slider(
            var1,
            "volume",
            "Volume",
            "How loud the sounds are.",
            var2,
            () -> var4.volumePercent,
            var1x -> var4.volumePercent = (int)var1x,
            0.0,
            400.0,
            10.0,
            PCT
        );
    }

    private int fold(GuiGraphicsExtractor var1, String var2, String var3, String var4, boolean var5, int var6, FishingScreen.Body var7) {
        return this.fold(var1, var2, var3, var4, var5, var6, var7, false);
    }

    private int fold(GuiGraphicsExtractor var1, String var2, String var3, String var4, boolean var5, int var6, FishingScreen.Body var7, boolean var8) {
        float var9 = this.ui.ease("dd:" + var2, OPEN.contains(var2) ? 1.0F : 0.0F);
        int var10 = this.foldH.getOrDefault(var2, 0);
        int var11 = 26 + Math.round((var10 + 4) * var9);
        if (var8) {
            GuiUtil.roundedPanel(var1, this.cx, var6, this.cw, var11, 7, 1077936128, -1593882038);
        } else {
            Ui.card(var1, this.cx, var6, this.cw, var11);
        }

        boolean var12 = Ui.in(this.pmx, this.pmy, this.cx, var6, this.cw, 26);
        if (var12) {
            GuiUtil.roundedRect(var1, this.cx + 2, var6 + 2, this.cw - 4, 22, 6, var8 ? 419383882 : 285212671);
        }

        var1.text(this.font, var8 ? "⚠ " + var3 : var3, this.cx + 10, var6 + 9, var8 ? -46518 : -724230, false);
        var1.text(this.font, OPEN.contains(var2) ? "▾" : "▸", this.cx + this.cw - 16, var6 + 9, var12 ? -724230 : -6382936, false);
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
            int var17 = var7.draw(var6 + 28);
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

    private int disclaimer(GuiGraphicsExtractor var1, String var2, String var3, int var4) {
        List<String> var5 = this.wrap(var3, this.cw - 24);
        int var6 = 30 + var5.size() * 10 + 8;
        GuiUtil.roundedPanel(var1, this.cx, var4, this.cw, var6, 7, 1884291072, -46518);
        var1.pose().pushMatrix();
        var1.pose().translate(this.cx + 12, var4 + 8);
        var1.pose().scale(1.5F, 1.5F);
        var1.text(this.font, "⚠ " + var2, 0, 0, -46518, true);
        var1.pose().popMatrix();
        int var7 = var4 + 28;

        for (String var9 : var5) {
            var1.text(this.font, var9, this.cx + 12, var7, -14136, false);
            var7 += 10;
        }

        return var4 + var6 + 6;
    }

    private int sub(GuiGraphicsExtractor var1, String var2, int var3) {
        var1.text(this.font, var2.toUpperCase(Locale.ROOT), this.cx + 4, var3 + 4, -8948865, false);
        return var3 + 16;
    }

    private int labelCard(GuiGraphicsExtractor var1, String var2, String var3, int var4, int var5) {
        int var6 = this.cw - var5 - 20;
        List<String> var7 = var3 == null ? List.of() : this.wrap(var3, var6);
        int var8 = Math.max(36, 19 + var7.size() * 10 + 6);
        Ui.card(var1, this.cx, var4, this.cw, var8);
        var1.text(this.font, this.font.plainSubstrByWidth(var2, var6), this.cx + 10, var4 + 7, -724230, false);
        int var9 = var4 + 19;

        for (String var11 : var7) {
            var1.text(this.font, var11, this.cx + 10, var9, -6382936, false);
            var9 += 10;
        }

        return var8;
    }

    private int toggleRow(GuiGraphicsExtractor var1, String var2, String var3, String var4, int var5, boolean var6, Runnable var7) {
        int var8 = this.labelCard(var1, var3, var4, var5, 50);
        this.ui.toggle(var1, var2, this.cx + this.cw - 36, var5 + (var8 - 13) / 2, var6, () -> {
            var7.run();
            save();
        });
        return var5 + var8 + 4;
    }

    private int keyRow(GuiGraphicsExtractor var1, String var2, String var3, String var4, int var5, int var6, IntConsumer var7) {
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

    private int dropdown(GuiGraphicsExtractor var1, String var2, String var3, String var4, int var5, String[] var6, int var7, IntConsumer var8) {
        int var9 = Math.min(170, this.cw / 2);
        boolean var10 = var2.equals(this.openDrop);
        float var11 = this.ui.ease("drop:" + var2, var10 ? 1.0F : 0.0F);
        int var12 = Math.round((var6.length * 17 + 4) * var11);
        int var13 = this.cw - var9 - 40;
        List<String> var14 = this.wrap(var4, var13);
        int var15 = Math.max(36, 19 + var14.size() * 10 + 6);
        Ui.card(var1, this.cx, var5, this.cw, var15 + (var12 > 0 ? var12 + 4 : 0));
        var1.text(this.font, this.font.plainSubstrByWidth(var3, var13), this.cx + 10, var5 + 7, -724230, false);
        int var16 = var5 + 19;

        for (String var18 : var14) {
            var1.text(this.font, var18, this.cx + 10, var16, -6382936, false);
            var16 += 10;
        }

        int var25 = this.cx + this.cw - 10 - var9;
        int var26 = var5 + (var15 - 18) / 2;
        boolean var19 = Ui.in(this.pmx, this.pmy, var25, var26, var9, 18);
        GuiUtil.roundedRect(var1, var25, var26, var9, 18, 6, var10 ? Theme.accent() : (var19 ? 822083583 : 419430399));
        GuiUtil.roundedRect(var1, var25 + 1, var26 + 1, var9 - 2, 16, 5, Theme.field());
        var1.text(this.font, this.font.plainSubstrByWidth(var6[Math.clamp((long)var7, 0, var6.length - 1)], var9 - 22), var25 + 7, var26 + 5, -724230, false);
        var1.text(this.font, var10 ? "▴" : "▾", var25 + var9 - 12, var26 + 5, -6382936, false);
        this.ui.hit(var25, var26, var9, 18, () -> this.openDrop = var10 ? null : var2);
        if (var12 > 0) {
            int var20 = var5 + var15;

            for (int var21 = 0; var21 < var6.length && (var21 + 1) * 17 <= var12 + 4; var21++) {
                int var22 = var20 + var21 * 17;
                boolean var23 = Ui.in(this.pmx, this.pmy, this.cx + 6, var22, this.cw - 12, 16);
                if (var21 == var7) {
                    GuiUtil.roundedRect(var1, this.cx + 6, var22, this.cw - 12, 16, 5, Theme.accent(112));
                } else if (var23) {
                    GuiUtil.roundedRect(var1, this.cx + 6, var22, this.cw - 12, 16, 5, 352321535);
                }

                var1.text(this.font, var6[var21], this.cx + 14, var22 + 4, var21 == var7 ? -724230 : -6382936, false);
                int var24 = var21;
                if (var10) {
                    this.ui.hit(this.cx + 6, var22, this.cw - 12, 16, () -> {
                        var8.accept(var24);
                        this.openDrop = null;
                        save();
                    });
                }
            }
        }

        return var5 + var15 + 4 + (var12 > 0 ? var12 + 4 : 0);
    }

    private int rangeSlider(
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
        FishingScreen.Unit var16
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

    private static double snap(double var0, double var2, double var4, double var6) {
        var0 = var2 + Math.round((var0 - var2) / var6) * var6;
        return Math.max(var2, Math.min(var4, var0));
    }

    private int slider(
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
        FishingScreen.Unit var14
    ) {
        int var15 = Math.min(this.cw - 140, Math.max(150, this.cw / 2));
        int var16 = this.labelCard(var1, var3, var4, var5, var15);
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

    private int textRow(GuiGraphicsExtractor var1, String var2, String var3, String var4, int var5, String var6, String var7, int var8, Consumer<String> var9) {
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

    private void dragTo(double var1) {
        if (this.dragSet != null) {
            double var3 = Math.max(0.0, Math.min(1.0, (var1 - this.dragX) / Math.max(1, this.dragW)));
            this.dragSet.accept(snap(this.dragMin + var3 * (this.dragMax - this.dragMin), this.dragMin, this.dragMax, this.dragStep));
        }
    }

    private void commitEdit() {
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

    private List<String> wrap(String var1, int var2) {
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

    @Override
    public boolean mouseClicked(MouseButtonEvent var1, boolean var2) {
        if (Tabs.click(var1.x(), var1.y(), this.tab, AltarMacroClient.macro())) {
            return true;
        } else {
            if (this.listening != null) {
                this.listening = null;
                this.listenSet = null;
            }

            this.commitEdit();
            this.clickX = var1.x();
            return this.ui.click(var1.x(), var1.y()) ? true : super.mouseClicked(var1, var2);
        }
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent var1, double var2, double var4) {
        if (this.dragSet != null) {
            this.dragTo(var1.x());
            return true;
        } else {
            return super.mouseDragged(var1, var2, var4);
        }
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent var1) {
        if (this.dragSet != null) {
            this.dragSet = null;
            save();
            return true;
        } else {
            return super.mouseReleased(var1);
        }
    }

    @Override
    public boolean mouseScrolled(double var1, double var3, double var5, double var7) {
        this.scroll = Math.max(0, Math.min(this.maxScroll(), this.scroll - (int)Math.signum(var7) * 24));
        return true;
    }

    @Override
    public boolean charTyped(CharacterEvent var1) {
        if (this.editId == null) {
            return super.charTyped(var1);
        } else {
            int var2 = var1.codepoint();
            if (this.editText != null) {
                if (var1.isAllowedChatCharacter() && this.editBuf.length() < 64) {
                    this.editBuf.append(var1.codepointAsString());
                }
            } else if ((var2 >= 48 && var2 <= 57 || var2 == 46 || var2 == 45 && this.editLo != null && this.editBuf.indexOf("-") < 0)
                && this.editBuf.length() < 11) {
                this.editBuf.append((char)var2);
            }

            return true;
        }
    }

    @Override
    public boolean keyPressed(KeyEvent var1) {
        int var2 = var1.key();
        if (this.editId != null) {
            if (var2 == 40 || var2 == 88 || var2 == 43) {
                this.commitEdit();
            } else if (var2 == 41) {
                this.editId = null;
                this.editText = null;
                this.editSet = null;
                this.editLo = this.editHi = null;
            } else if (var2 == 42 && !this.editBuf.isEmpty()) {
                this.editBuf.setLength(this.editBuf.length() - 1);
            }

            return true;
        } else if (this.listening == null) {
            return super.keyPressed(var1);
        } else {
            if (var2 != 41) {
                if (var2 != 42 && var2 != 76) {
                    this.listenSet.accept(var2);
                } else {
                    this.listenSet.accept(-1);
                }
            }

            this.listening = null;
            this.listenSet = null;
            return true;
        }
    }

    @Override
    public void onClose() {
        this.commitEdit();
        save();
        super.onClose();
    }

    @Override
    public void removed() {
        this.commitEdit();
        save();
        if (this.textOn) {
            GuiUtil.textInput(this, false);
        }

        this.textOn = false;
        super.removed();
    }

    private interface Body {
        int draw(int var1);
    }

    private record Unit(double mult, String suffix, int dec) {
        String fmt(double var1) {
            double var3 = var1 * this.mult;
            return (this.dec == 0 ? String.valueOf(Math.round(var3)) : String.format(Locale.US, "%." + this.dec + "f", var3)) + this.suffix;
        }

        String plain(double var1) {
            double var3 = var1 * this.mult;
            return this.dec == 0 ? String.valueOf(Math.round(var3)) : String.format(Locale.US, "%." + this.dec + "f", var3);
        }
    }
}
