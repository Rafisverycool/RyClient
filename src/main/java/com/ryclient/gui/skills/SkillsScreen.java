package com.ryclient.gui.skills;

import com.ryclient.gui.Theme;
import com.ryclient.RyClient;
import com.ryclient.combat.Fighter;
import com.ryclient.core.Failsafes;
import com.ryclient.fish.config.ModConfig;
import com.ryclient.fish.core.AutomationController;
import com.ryclient.fish.core.AutomationState;
import com.ryclient.foraging.Forager;
import com.ryclient.gui.GuiUtil;
import com.ryclient.gui.BrowserScreen;
import com.ryclient.gui.Tabs;
import com.ryclient.gui.Ui;
import com.ryclient.hunting.Catcher;
import com.ryclient.hunting.Hunter;
import com.ryclient.mining.Commissions;
import com.ryclient.mining.Miner;
import com.ryclient.mining.TickGlide;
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

/** The skills screen (Fishing, Mining, Foraging, Hunting, Catch, Combat, Rotations, Failsafes). Each tab draws its sections from its own *Page class; the shared widgets live in SkillScreenBase. */
public class SkillsScreen extends SkillScreenBase {

    public SkillsScreen() {
        this(false);
    }

    public SkillsScreen(boolean var1) {
        this(var1 ? 1 : 0);
    }

    /** Section to scroll to once the page has laid itself out (-1: none). */
    public static java.util.List<String> sectionNames(int kind) {
        return java.util.List.of(switch(kind){
            case 0 -> FISH_SECTIONS;
            case 1 -> ROT_SECTIONS;
            case 2 -> MINE_SECTIONS;
            case 3 -> FORAGE_SECTIONS;
            case 4 -> SAFE_SECTIONS;
            case 5 -> HUNT_SECTIONS;
            case 6 -> CATCH_SECTIONS;
            case 7 -> FIGHT_SECTIONS;
            default -> new String[0];
        });
    }

    private int jump = -1;
    final NukerPreview preview = new NukerPreview();

    /** Opens a skills page (same numbers as the int constructor) scrolled to one of its sections, unfolded. */
    public static SkillsScreen at(int kind, int section) {
        SkillsScreen s = new SkillsScreen(kind);
        if (section >= 0 && section < s.SECTIONS.length) {
            s.jump = section;
            if (s.FEATURES[section] != null) {
                OPEN.add(s.FEATURES[section]);
            }
        }
        return s;
    }

    public SkillsScreen(int var1) {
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
        BrowserScreen.background(var1, this.width, this.height);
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
                                                ? "How RyClient turns and walks, for every feature"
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
        GuiUtil.roundedRect(var1, var12, this.top + 8, var11, 14, 7, FishingPage.stateColor(this) & 16777215 | 1610612736);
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

            com.ryclient.gui.render.Icons.draw(var1, com.ryclient.gui.render.Icons.forSection(this.SECTIONS[var26]), this.left + 14, var13 - 1, 10, var16 ? Theme.accent() : -6382936);
            var1.text(this.font, this.font.plainSubstrByWidth(this.SECTIONS[var26], this.catW - 44), this.left + 29, var13, var16 ? Theme.accent() : -724230, false);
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
        // the wheel moves the target; the page glides to it
        int shown = Math.round(this.ui.ease("scroll", this.scroll));
        int var27 = this.viewTop + 4 - shown;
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
            this.sectionY[0] = var27 + shown;
            var27 = CombatPage.fightOverview(this, var1, var27, var66) + 6;
            this.sectionY[1] = var27 + shown;
            var27 = this.fold(
                    var1,
                    "kWhich",
                    "Which mobs",
                    var67.names.isBlank() ? (var67.hostileOnly ? "Hostile" : "Anything") : "Your list",
                    true,
                    var27,
                    var3x -> CombatPage.fightWhich(this, var1, var3x, var67)
                )
                + 6;
            this.sectionY[2] = var27 + shown;
            var27 = this.fold(
                    var1, "kHow", "Fighting", var67.walk ? (var67.useLeash ? var67.leash + " bl leash" : "No leash") : "Stands still", false, var27, var3x -> CombatPage.fightHow(this, var1, var3x, var67)
                )
                + 6;
            this.sectionY[3] = var27 + shown;
            var27 = this.fold(
                    var1,
                    "kRot",
                    "Rotations",
                    var67.blatant ? "Blatant" : String.format(Locale.ROOT, "%.2f×", var67.turnSpeed / 100.0),
                    var67.blatant,
                    var27,
                    var3x -> RotationsPage.turning(this, 
                        var1, "kRot", var3x, () -> var67.turnSpeed, var1xx -> var67.turnSpeed = var1xx, var67.blatant, () -> var67.blatant = !var67.blatant
                    ),
                    var67.blatant
                )
                + 6;
        } else if (this.hunt) {
            ModConfig.Hunting var68 = var66.hunt;
            this.sectionY[0] = var27 + shown;
            var27 = HuntingPage.huntOverview(this, var1, var27, var66) + 6;
            this.sectionY[1] = var27 + shown;
            var27 = this.fold(var1, "hMud", "Mudworm", var68.mode == 0 ? "Selected" : null, var68.mode == 0, var27, var3x -> HuntingPage.huntMud(this, var1, var3x, var68))
                + 6;
            this.sectionY[2] = var27 + shown;
            var27 = this.fold(
                    var1, "hLilac", "Lushlilac", var68.mode == 1 ? "Selected" : null, var68.mode == 1, var27, var3x -> HuntingPage.huntLilac(this, var1, var3x, var68)
                )
                + 6;
            this.sectionY[3] = var27 + shown;
            var27 = this.fold(
                    var1,
                    "hRoute",
                    "Lushlilac route",
                    var68.useRoute ? (var68.route.isEmpty() ? "On, none loaded" : var68.route) : "Off",
                    var68.useRoute,
                    var27,
                    var3x -> HuntingPage.huntRoute(this, var1, var3x, var68)
                )
                + 6;
            this.sectionY[4] = var27 + shown;
            var27 = this.fold(var1, "hEther", "Etherwarp", var68.etherRange + " blocks", false, var27, var3x -> HuntingPage.huntEther(this, var1, var3x, var68)) + 6;
            this.sectionY[5] = var27 + shown;
            var27 = this.fold(
                    var1,
                    "hRot",
                    "Rotations",
                    var68.noRotate ? "No rotate" : (var68.blatant ? "Blatant" : String.format(Locale.ROOT, "%.2f×", var68.turnSpeed / 100.0)),
                    var68.blatant,
                    var27,
                    var3x -> RotationsPage.turning(this, 
                        var1,
                        "hRot",
                        HuntingPage.noRotateRow(this, var1, var3x, var68),
                        () -> var68.turnSpeed,
                        var1xx -> var68.turnSpeed = var1xx,
                        var68.blatant,
                        () -> var68.blatant = !var68.blatant
                    ),
                    var68.blatant
                )
                + 6;
            this.sectionY[6] = var27 + shown;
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
                        var4x = CatchPage.catchOverview(this, var1, var4x, var66) + 6;
                        var4x = this.sub(var1, "Mobs", var4x);
                        var4x = CatchPage.catchMobs(this, var1, var4x, var72);
                        var4x = this.sub(var1, "Catching", var4x);
                        var4x = CatchPage.catchHow(this, var1, var4x, var72);
                        var4x = this.sub(var1, "Rotations", var4x);
                        var4x = RotationsPage.turning(this, 
                            var1, "cRot", var4x, () -> var72.turnSpeed, var1xx -> var72.turnSpeed = var1xx, var72.blatant, () -> var72.blatant = !var72.blatant
                        );
                        var4x = this.sub(var1, "Helpers", var4x);
                        return CatchPage.catchHelp(this, var1, var4x, var72);
                    }
                )
                + 6;
        } else if (this.katch) {
            ModConfig.Catching var69 = var66.katch;
            this.sectionY[0] = var27 + shown;
            var27 = CatchPage.catchOverview(this, var1, var27, var66) + 6;
            this.sectionY[1] = var27 + shown;
            long var73 = var69.targets.stream().filter(var0 -> var0.on).count();
            var27 = this.fold(var1, "cMobs", "Mobs", var73 + " on", var73 > 0L, var27, var3x -> CatchPage.catchMobs(this, var1, var3x, var69)) + 6;
            this.sectionY[2] = var27 + shown;
            var27 = this.fold(var1, "cHow", "Catching", null, false, var27, var3x -> CatchPage.catchHow(this, var1, var3x, var69)) + 6;
            this.sectionY[3] = var27 + shown;
            var27 = this.fold(
                    var1,
                    "cRot",
                    "Rotations",
                    var69.blatant ? "Blatant" : String.format(Locale.ROOT, "%.2f×", var69.turnSpeed / 100.0),
                    var69.blatant,
                    var27,
                    var3x -> RotationsPage.turning(this, 
                        var1, "cRot", var3x, () -> var69.turnSpeed, var1xx -> var69.turnSpeed = var1xx, var69.blatant, () -> var69.blatant = !var69.blatant
                    ),
                    var69.blatant
                )
                + 6;
            this.sectionY[4] = var27 + shown;
            var27 = this.fold(var1, "cHelp", "Helpers", var69.autoReel ? "Auto reel" : null, var69.autoReel, var27, var3x -> CatchPage.catchHelp(this, var1, var3x, var69))
                + 6;
        } else if (this.safe) {
            var27 = SafetyPage.failsafes(this, var1, var27, var66);
        } else if (this.mine) {
            this.sectionY[0] = var27 + shown;
            var27 = MiningPage.mineOverview(this, var1, var27, var66) + 6;
            this.sectionY[1] = var27 + shown;
            var27 = this.fold(
                    var1,
                    "mBlocks",
                    "Mithril",
                    COLOUR_SHORT[var66.mining.priority] + (var66.mining.titanium ? " + Ti" : ""),
                    var66.mining.mode == 0,
                    var27,
                    var3x -> MiningPage.mineBlocks(this, var1, var3x, var66)
                )
                + 6;
            this.sectionY[2] = var27 + shown;
            var27 = this.fold(
                    var1,
                    "mCustom",
                    "Custom blocks",
                    var66.mining.customBlocks.size() + " block" + (var66.mining.customBlocks.size() == 1 ? "" : "s"),
                    var66.mining.mode == 1,
                    var27,
                    var3x -> MiningPage.mineCustom(this, var1, var3x, var66)
                )
                + 6;
            this.sectionY[3] = var27 + shown;
            var27 = this.fold(
                    var1,
                    "mComm",
                    "Commissions",
                    Commissions.running() ? "Running" : (var66.mining.mode == 2 ? "Selected" : "Off"),
                    var66.mining.mode == 2,
                    var27,
                    var3x -> MiningListsPage.mineComm(this, var1, var3x, var66)
                )
                + 6;
            this.sectionY[4] = var27 + shown;
            var27 = this.fold(
                    var1,
                    "mRoute",
                    "Routes",
                    var66.mining.route.isEmpty() ? "None loaded" : var66.mining.route,
                    var66.mining.mode == 3,
                    var27,
                    var3x -> MiningListsPage.mineRoutes(this, var1, var3x, var66)
                )
                + 6;
            this.sectionY[5] = var27 + shown;
            var27 = this.fold(
                    var1,
                    "mGlide",
                    "Tick gliding",
                    var66.mining.tickGlide ? "On, " + TickGlide.glideTicks() + " ticks" : "Off",
                    var66.mining.tickGlide,
                    var27,
                    var3x -> MiningPage.mineGlide(this, var1, var3x, var66)
                )
                + 6;
            this.sectionY[6] = var27 + shown;
            var27 = this.fold(
                    var1,
                    "mRot",
                    "Nuker & aim",
                    com.ryclient.core.Nuker.MODES[Math.clamp(var66.mining.nuke,0,2)],
                    var66.mining.nuke!=0,
                    var27,
                    var3x -> MiningPage.mineRot(this, var1, var3x, var66)
                )
                + 6;
            var27 = this.fold(
                    var1,
                    "mExcavator",
                    "Excavator",
                    com.ryclient.mining.Excavator.running() ? "Running" : (var66.mining.mode == 4 ? "Selected" : "Off"),
                    var66.mining.mode == 4 || com.ryclient.mining.Excavator.running(),
                    var27,
                    var3x -> MiningPage.mineExcavator(this, var1, var3x, var66)
                )
                + 6;
            this.sectionY[7] = var27 + shown;
            var27 = this.fold(
                    var1,
                    "mWalk",
                    "Movement",
                    (var66.mining.walk
                        ? (var66.mining.travelWalk && var66.mining.travelEther ? "Walk + warp" : var66.mining.travelWalk ? "Walk" : var66.mining.travelEther ? "Warp" : "No way picked")
                        : "Off")
                        + (var66.mining.moveCloser ? ", closer " + BL.fmt(var66.mining.closerRadius) : ""),
                    var66.mining.walk || var66.mining.moveCloser,
                    var27,
                    var3x -> MiningPage.mineWalk(this, var1, var3x, var66)
                )
                + 6;
            this.sectionY[8] = var27 + shown;
            var27 = this.fold(
                    var1,
                    "mQol",
                    "Mining QoL",
                    (var66.mining.qolAutoMine ? "Auto mine" : "") + (var66.mining.qolAutoMine && var66.mining.qolAutoAbility ? " + " : "") + (var66.mining.qolAutoAbility ? "Auto ability" : "") + (!var66.mining.qolAutoMine && !var66.mining.qolAutoAbility ? "Off" : ""),
                    var66.mining.qolAutoMine || var66.mining.qolAutoAbility,
                    var27,
                    var3x -> MiningPage.mineQol(this, var1, var3x, var66)
                )
                + 6;
        } else if (this.forage) {
            ModConfig.Foraging var70 = var66.forage;
            this.sectionY[0] = var27 + shown;
            var27 = ForagingPage.forageOverview(this, var1, var27, var66) + 6;
            this.sectionY[1] = var27 + shown;
            var27 = this.fold(
                    var1,
                    "foRouteF",
                    "Custom route",
                    var70.route.isEmpty() ? "None" : var70.route,
                    !var70.route.isEmpty(),
                    var27,
                    var3x -> ForagingPage.forageRoute(this, var1, var3x, var70)
                )
                + 6;
            this.sectionY[2] = var27 + shown;
            var27 = this.fold(var1, "foTreesF", "Trees", Forager.TREES[var70.trees], true, var27, var3x -> ForagingPage.forageTrees(this, var1, var3x, var70)) + 6;
            this.sectionY[3] = var27 + shown;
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
                    var3x -> ForagingPage.forageLists(this, var1, var3x, var70)
                )
                + 6;
            this.sectionY[4] = var27 + shown;
            var27 = this.fold(
                    var1,
                    "foThrowS",
                    "Throw axe",
                    !var70.throwAxe ? "Off" : (var70.throwLeft > 0 ? "On, if < " + var70.throwLeft + " logs" : "On"),
                    var70.throwAxe,
                    var27,
                    var3x -> ForagingPage.forageThrow(this, var1, var3x, var70)
                )
                + 6;
            this.sectionY[5] = var27 + shown;
            var27 = this.fold(var1, "foMoveS", "Moving", var70.jump ? "Jumps" : "No jumping", var70.jump, var27, var3x -> ForagingPage.forageMove(this, var1, var3x, var70))
                + 6;
            this.sectionY[6] = var27 + shown;
            var27 = this.fold(
                    var1,
                    "foStopS",
                    "Stopping",
                    var70.stopAfterMin > 0 ? "After " + var70.stopAfterMin + " min" : "When no trees are left",
                    var70.stopAfterMin > 0,
                    var27,
                    var3x -> ForagingPage.forageStop(this, var1, var3x, var70)
                )
                + 6;
        } else if (this.rot) {
            this.sectionY[0] = var27 + shown;
            var27 = RotationsPage.rotSpeed(this, var1, var27, var66) + 6;
            this.sectionY[1] = var27 + shown;
            var27 = this.fold(var1, "rFeel", "Feel", null, false, var27, var3x -> RotationsPage.rotFeel(this, var1, var3x, var66)) + 6;
            this.sectionY[2] = var27 + shown;
            var27 = this.fold(
                    var1,
                    "rLearnF",
                    "Self-learning",
                    var66.rotation.learn ? "On" : "Off",
                    var66.rotation.learn,
                    var27,
                    var3x -> RotationsPage.rotLearn(this, var1, var3x, var66)
                )
                + 6;
            this.sectionY[3] = var27 + shown;
            var27 = this.fold(
                    var1,
                    "rBlat",
                    "Blatant",
                    var66.rotation.blatant ? "On for everything" : "Off",
                    var66.rotation.blatant,
                    var27,
                    var3x -> RotationsPage.rotBlatant(this, var1, var3x, var66),
                    true
                )
                + 6;
            this.sectionY[4] = var27 + shown;
            var27 = this.fold(
                    var1,
                    "rWalk",
                    "Walking",
                    var66.rotation.walkSprint ? "Sprints" : "Walks",
                    var66.rotation.walkSprint,
                    var27,
                    var3x -> RotationsPage.rotWalk(this, var1, var3x, var66)
                )
                + 6;
            this.sectionY[5] = var27 + shown;
            var27 = this.fold(
                    var1,
                    "rEther",
                    "Etherwarp travel",
                    var66.rotation.etherTravel ? "On" : "Off",
                    var66.rotation.etherTravel,
                    var27,
                    var3x -> RotationsPage.rotEther(this, var1, var3x, var66)
                )
                + 6;
            this.sectionY[6] = var27 + shown;
            var27 = this.fold(
                    var1,
                    "rTravel",
                    "Travel modes",
                    "Per module",
                    true,
                    var27,
                    var3x -> RotationsPage.rotTravel(this, var1, var3x, var66)
                )
                + 6;
        } else {
            this.sectionY[0] = var27 + shown;
            var27 = FishingPage.overview(this, var1, var27) + 6;
            this.sectionY[1] = var27 + shown;
            var27 = this.fold(var1, "fFish", "Fishing", null, false, var27, var3x -> FishingPage.fishingBody(this, var1, var3x, var66)) + 6;
            this.sectionY[2] = var27 + shown;
            var27 = this.fold(
                    var1,
                    "fCombat",
                    "Combat",
                    var66.combat.enabled ? KILL_SHORT[Math.clamp((long)var66.combat.killMode, 0, KILL_SHORT.length - 1)] : "Auto-kill off",
                    var66.combat.enabled,
                    var27,
                    var3x -> CombatPage.combatBody(this, var1, var3x, var66)
                )
                + 6;
            this.sectionY[3] = var27 + shown;
            var27 = this.fold(var1, "fRot", "Rotations", TIMES.fmt(var66.rotation.fishSpeed), false, var27, var3x -> RotationsPage.rotationBody(this, var1, var3x, var66)) + 6;
            this.sectionY[4] = var27 + shown;
            var27 = this.fold(var1, "fSafety", "Safety", null, false, var27, var3x -> SafetyPage.safetyBody(this, var1, var3x, var66)) + 6;
            this.sectionY[5] = var27 + shown;
            var27 = this.fold(var1, "fHud", "HUD", var66.showHud ? "Shown" : "Hidden", var66.showHud, var27, var3x -> SafetyPage.hudBody(this, var1, var3x, var66)) + 6;
            this.sectionY[6] = var27 + shown;
            var27 = this.fold(var1, "fSounds", "Sounds", null, false, var27, var3x -> SafetyPage.soundsBody(this, var1, var3x, var66)) + 6;
        }

        this.contentH = var27 + shown - this.viewTop;
        if (this.jump >= 0) {
            this.scroll = Math.max(0, Math.min(this.maxScroll(), this.sectionY[this.jump] - this.viewTop - 2));
            this.ui.snap("scroll", this.scroll); // opening straight at a section: no glide
            this.jump = -1;
        }
        this.ui.unclip();
        var1.disableScissor();
        if (this.maxScroll() > 0) {
            int var71 = this.viewBottom - this.viewTop;
            int var75 = Math.max(20, var71 * var71 / (this.contentH + 10));
            int var76 = this.viewTop + (var71 - var75) * Math.min(shown, this.maxScroll()) / this.maxScroll();
            GuiUtil.roundedRect(var1, this.cx + this.cw + 3, var76, 3, var75, 1, 1358954495);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent var1, boolean var2) {
        if (Tabs.click(var1.x(), var1.y(), this.tab, RyClient.macro())) {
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
        preview.release();
        super.removed();
    }
}
