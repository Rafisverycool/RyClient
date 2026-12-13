package com.altarmacro.gui.npc;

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
import com.altarmacro.gui.recorder.*;
import com.altarmacro.gui.rift.*;
import com.altarmacro.gui.scheduler.*;
import com.altarmacro.gui.skills.*;
import com.altarmacro.hunting.*;
import com.altarmacro.keys.*;
import com.altarmacro.mining.*;
import com.altarmacro.misc.*;
import com.altarmacro.npc.*;
import com.altarmacro.recorder.*;
import com.altarmacro.scheduler.*;
import com.altarmacro.*;


import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public class NpcScreen extends BrowserScreen {
    private static final int ROW = 34;
    private static String query = "";
    private final Ui ui = new Ui();
    private int left;
    private int top;
    private int w;
    private int listTop;
    private int listBottom;
    private int scroll;
    private boolean typing;
    private List<NpcWiki.Place> hits = List.of();
    private List<NpcWiki.Place> source;
    private String hitsFor;

    public NpcScreen() {
        super(Component.literal("NPC finder"), Tabs.Tab.NPCS);
    }

    @Override
    protected void init() {
        this.w = Math.min(760, Tabs.contentW(this.width));
        this.left = Tabs.centerX(this.width, this.w);
        this.top = 36;
        this.listTop = this.top + 138;
        this.listBottom = this.height - 16;
        NpcFinder.load(false);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
        Tabs.drawBackground(var1, this.width, this.height);
    }

    @Override
    protected void extractPage(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
        this.ui.begin();
        Minecraft var5 = Minecraft.getInstance();
        MacroConfig var6 = AltarMacroClient.config();
        boolean var7 = NpcFinder.running();
        GuiUtil.roundedPanel(var1, this.left, this.top, this.w, 30, 9, Theme.panel(), 553648127);
        var1.text(this.font, "NPC finder", this.left + 12, this.top + 11, -724230, false);
        int var8 = this.left + 22 + this.font.width("NPC finder");
        String var9 = var7
            ? NpcFinder.status()
            : (
                NpcWiki.loading()
                    ? "Getting the list from the wiki..."
                    : (NpcWiki.error() != null ? "Wiki: " + NpcWiki.error() : "Locations from the Hypixel SkyBlock Wiki (CC BY-NC-SA)")
            );
        var1.text(
            this.font,
            this.font.plainSubstrByWidth(var9, this.left + this.w - 84 - var8),
            var8,
            this.top + 11,
            var7 ? -11870592 : (NpcWiki.error() != null ? -495247 : -6382936),
            false
        );
        if (var7) {
            this.ui
                .button(
                    var1, this.font, "stop", "Stop", this.left + this.w - 74, this.top + 7, 64, 16, var2, var3, true, () -> NpcFinder.stop(var5, "stopped.")
                );
        } else {
            this.ui.button(var1, this.font, "refresh", "Refresh", this.left + this.w - 74, this.top + 7, 64, 16, var2, var3, false, () -> NpcFinder.load(true));
        }

        int var10 = (this.w - 6) / 2;
        int var11 = this.top + 34;
        Ui.card(var1, this.left, var11, var10, 34);
        Ui.label(var1, this.font, "Warp to the island", "Uses /warp when the NPC is on another island.", this.left + 10, var11 + 7, var10 - 50);
        this.ui.toggle(var1, "warp", this.left + var10 - 34, var11 + 10, var6.npcWarp, () -> {
            var6.npcWarp = !var6.npcWarp;
            var6.save();
        });
        int var12 = this.left + var10 + 6;
        Ui.card(var1, var12, var11, var10, 34);
        Ui.label(var1, this.font, "Auto accept dialogue", NpcDialogue.clicked() > 0 ? "Clicks NPC options for you (" + NpcDialogue.clicked() + " so far)." : "Clicks the options NPCs give you in chat.", var12 + 10, var11 + 7, var10 - 50);
        this.ui.toggle(var1, "accept", var12 + var10 - 34, var11 + 10, var6.npcAutoAccept, () -> {
            var6.npcAutoAccept = !var6.npcAutoAccept;
            var6.save();
        });
        int qy = var11 + 38;
        int qw3 = (this.w - 12) / 3;
        Ui.card(var1, this.left, qy, qw3, 34);
        Ui.label(var1, this.font, "Pick the first option", "With several options, take the first.", this.left + 10, qy + 7, qw3 - 50);
        this.ui.toggle(var1, "first", this.left + qw3 - 34, qy + 10, var6.npcAcceptFirst, () -> {
            var6.npcAcceptFirst = !var6.npcAcceptFirst;
            var6.save();
        });
        int qx2 = this.left + qw3 + 6;
        Ui.card(var1, qx2, qy, qw3, 34);
        Ui.label(var1, this.font, "Etherwarp to NPCs", "NPC finder and quest: AOTV / AOTE in your hotbar, else walks.", qx2 + 10, qy + 7, qw3 - 50);
        this.ui.toggle(var1, "qether", qx2 + qw3 - 34, qy + 10, var6.npcQuestEther, () -> {
            var6.npcQuestEther = !var6.npcQuestEther;
            var6.save();
        });
        int qx3 = this.left + 2 * (qw3 + 6);
        int qw = this.left + this.w - qx3;
        boolean qOn = NpcQuest.running();
        Ui.card(var1, qx3, qy, qw, 34);
        String obj = qOn ? NpcQuest.status() : NpcQuest.objective(var5);
        Ui.label(var1, this.font, "Auto goto quest NPC", obj == null || obj.isEmpty() ? "Goes to your objective's NPC and talks." : (qOn ? obj : "Objective: " + obj), qx3 + 10, qy + 7, qw - 70);
        this.ui.button(var1, this.font, "quest", qOn ? "Stop" : "Start", qx3 + qw - 58, qy + 9, 50, 16, var2, var3, !qOn, () -> {
            if (NpcQuest.running()) {
                NpcQuest.stop(var5, "Stopped.");
            } else {
                NpcQuest.startAuto(var5);
                if (NpcQuest.running()) {
                    var5.gui.setScreen(null);
                }
            }
        });
        int var13 = this.top + 112;
        GuiUtil.roundedRect(
            var1, this.left, var13, this.w, 20, 6, this.typing ? Theme.accent() : (Ui.in(var2, var3, this.left, var13, this.w, 20) ? 822083583 : 419430399)
        );
        GuiUtil.roundedRect(var1, this.left + 1, var13 + 1, this.w - 2, 18, 5, Theme.field());
        String var14 = this.font.plainSubstrByWidth(query, this.w - 20, true);
        var1.text(
            this.font,
            query.isEmpty() && !this.typing ? "Search an NPC, quest or place..." : var14,
            this.left + 8,
            var13 + 6,
            query.isEmpty() && !this.typing ? -8948865 : -724230,
            false
        );
        if (this.typing && System.currentTimeMillis() / 500L % 2L == 0L) {
            var1.fill(this.left + 9 + this.font.width(var14), var13 + 4, this.left + 10 + this.font.width(var14), var13 + 16, -724230);
        }

        this.ui.hit(this.left, var13, this.w, 20, () -> this.type(true));
        if (this.source != NpcWiki.places() || !query.equals(this.hitsFor)) {
            if (!query.equals(this.hitsFor)) {
                this.scroll = 0;
            }

            this.source = NpcWiki.places();
            this.hitsFor = query;
            this.hits = NpcWiki.search(query);
        }

        this.scroll = Math.clamp((long)this.scroll, 0, this.maxScroll());
        var1.enableScissor(this.left, this.listTop, this.left + this.w, this.listBottom);
        this.ui.clip(this.listTop, this.listBottom);
        if (this.hits.isEmpty()) {
            var1.text(
                this.font,
                NpcWiki.places().isEmpty()
                    ? (NpcWiki.loading() ? "Downloading, this takes a few seconds the first time." : "No list yet. Press Refresh.")
                    : "Nothing matches, or the wiki has no coordinates for it.",
                this.left + 8,
                this.listTop + 8,
                -6382936,
                false
            );
        }

        for (int var15 = this.scroll / 34; var15 < this.hits.size(); var15++) {
            int var16 = this.listTop + var15 * 34 - this.scroll;
            if (var16 > this.listBottom) {
                break;
            }

            NpcWiki.Place var17 = this.hits.get(var15);
            Ui.card(var1, this.left, var16, this.w - 8, 30);
            int var18 = this.w - 90;
            String var19 = String.format(Locale.US, "%.0f %.0f %.0f", var17.x(), var17.y(), var17.z());
            var1.text(this.font, var17.name(), this.left + 10, var16 + 5, NpcFinder.target() == var17 ? Theme.accent() : -724230, false);
            int var20 = this.left + 18 + this.font.width(var17.name());
            var1.text(
                this.font,
                this.font.plainSubstrByWidth(NpcFinder.where(var17) + "  " + var19, Math.max(0, this.left + var18 - var20)),
                var20,
                var16 + 5,
                -6382936,
                false
            );
            var1.text(
                this.font,
                this.font.plainSubstrByWidth(var17.quests().isEmpty() ? var17.about() : "Quest: " + var17.quests(), var18 - 10),
                this.left + 10,
                var16 + 17,
                var17.quests().isEmpty() ? -8948865 : -340971,
                false
            );
            this.ui.button(var1, this.font, "go" + var15, "Go", this.left + this.w - 66, var16 + 7, 50, 16, var2, var3, true, () -> {
                NpcFinder.start(var5, var17);
                var5.gui.setScreen(null);
            });
        }

        this.ui.unclip();
        var1.disableScissor();
        if (this.maxScroll() > 0) {
            int var21 = this.listBottom - this.listTop;
            int var22 = Math.max(20, (int)((long)var21 * var21 / (this.hits.size() * 34)));
            GuiUtil.roundedRect(
                var1, this.left + this.w - 4, this.listTop + (int)((long)(var21 - var22) * this.scroll / this.maxScroll()), 3, var22, 1, 1358954495
            );
        }
    }

    private int maxScroll() {
        return Math.max(0, this.hits.size() * 34 - (this.listBottom - this.listTop));
    }

    private void type(boolean var1) {
        if (this.typing != var1) {
            GuiUtil.textInput(this, var1);
        }

        this.typing = var1;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent var1, boolean var2) {
        this.type(false);
        if (Tabs.click(var1.x(), var1.y(), this.tab, AltarMacroClient.macro())) {
            return true;
        } else {
            return this.ui.click(var1.x(), var1.y()) ? true : super.mouseClicked(var1, var2);
        }
    }

    @Override
    public boolean mouseScrolled(double var1, double var3, double var5, double var7) {
        this.scroll = Math.clamp((long)(this.scroll - (int)Math.signum(var7) * 34 * 2), 0, this.maxScroll());
        return true;
    }

    @Override
    public boolean charTyped(CharacterEvent var1) {
        if (!this.typing) {
            return super.charTyped(var1);
        } else {
            if (var1.isAllowedChatCharacter() && query.length() < 60) {
                query = query + var1.codepointAsString();
            }

            return true;
        }
    }

    @Override
    public boolean keyPressed(KeyEvent var1) {
        if (!this.typing) {
            return super.keyPressed(var1);
        } else {
            int var2 = var1.key();
            if (var2 == 41 || var2 == 40 || var2 == 88) {
                this.type(false);
            } else if (var2 == 42 && !query.isEmpty()) {
                query = var1.hasControlDown() ? "" : query.substring(0, query.offsetByCodePoints(query.length(), -1));
            }

            return true;
        }
    }

    @Override
    public void removed() {
        this.type(false);
        super.removed();
    }
}
