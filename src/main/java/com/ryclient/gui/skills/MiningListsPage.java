package com.ryclient.gui.skills;

import com.ryclient.gui.Theme;
import com.ryclient.fish.config.ModConfig;
import com.ryclient.gui.GuiUtil;
import com.ryclient.gui.Ui;
import com.ryclient.gui.UiText;
import com.ryclient.mining.Commissions;
import com.ryclient.mining.MinerTargets;
import com.ryclient.pathfinding.RouteLoader;
import com.ryclient.pathfinding.Routes;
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

/** Mining tab: commissions, routes and block lists. */
public final class MiningListsPage {
    private MiningListsPage() {
    }

    private static int page;
    private static List<String> browsing;
    private static String query="";
    private static String lastQuery;
    private static int lastLimit;
    private static List<Block> matches;
    static List<Block> searchBlocks(String var0,int var1){
        if(matches==null || !var0.equals(lastQuery) || var1!=lastLimit){
            lastQuery=var0;
            lastLimit=var1;
            matches=findBlocks(var0,var1);
        }
        return matches;
    }

    private static List<Block> findBlocks(String var0, int var1) {
        if (SkillsScreen.ALL_BLOCKS == null) {
            SkillsScreen.ALL_BLOCKS = new ArrayList<>();

            for (Block var3 : BuiltInRegistries.BLOCK) {
                if (var3 != net.minecraft.world.level.block.Blocks.AIR && var3 != net.minecraft.world.level.block.Blocks.CAVE_AIR && var3 != net.minecraft.world.level.block.Blocks.VOID_AIR) {
                    SkillsScreen.ALL_BLOCKS.add(var3);
                }
            }
        }

        String var9 = var0.toLowerCase(Locale.ROOT).trim();
        ArrayList var10 = new ArrayList();
        ArrayList var4 = new ArrayList();
        if (var9.isEmpty()) {
            return SkillsScreen.ALL_BLOCKS;
        } else {
            for (Block var6 : SkillsScreen.ALL_BLOCKS) {
                String var7 = var6.getName().getString().toLowerCase(Locale.ROOT);
                String var8 = BuiltInRegistries.BLOCK.getKey(var6).getPath();
                if (blockId(var6).equals(var9)) {var10.add(0,var6);} else if (var7.startsWith(var9) || var8.startsWith(var9.replace(' ', '_'))) {
                    var10.add(var6);
                } else if (blockId(var6).contains(var9) || var7.contains(var9) || var8.contains(var9.replace(' ', '_'))) {
                    var4.add(var6);
                }
            }

            var10.addAll(var4);
            return (List<Block>)(var10.size() > var1 ? var10.subList(0, var1) : var10);
        }
    }

    static String blockId(Block var0) {
        return BuiltInRegistries.BLOCK.getKey(var0).toString();
    }

    static void openSearch(SkillsScreen s) {
        s.editId = "mBlkSearch";
        s.editText = var0 -> {};
        s.editSet = null;
        s.editLo = s.editHi = null;
    }

    static int blockList(SkillsScreen s, GuiGraphicsExtractor var1, int var2, List<String> var3, String var4, String var5) {
        return blockList(s, var1, var2, var3, var4, var5, null, null);
    }

    /** insta: when not null, every row gets an "Instamine" switch that adds/removes the block from this list. */
    static int blockList(SkillsScreen s, GuiGraphicsExtractor var1, int var2, List<String> var3, String var4, String var5, List<String> insta, List<String> blatant) {
        String tag = Integer.toHexString(System.identityHashCode(var3));
        int var6 = s.labelCard(var1, var4, var5, var2, 10);
        var2 += var6 + 4;
        List var7 = MinerTargets.blocks(var3);

        for (int var8 = 0; var8 < var7.size(); var8++) {
            if(var2>=s.clipBot || var2+22<=s.clipTop){var2+=24;continue;}
            Block var9 = (Block)var7.get(var8);
            Ui.card(var1, s.cx, var2, s.cw, 22);
            if(var9.asItem()!=Items.AIR)var1.item(new ItemStack(var9.asItem()), s.cx + 6, var2 + 3);
            var1.text(
                s.font(), s.font().plainSubstrByWidth(var8 + 1 + ". " + var9.getName().getString(), s.cw - (insta != null ? 200 : 120)), s.cx + 28, var2 + 7, -724230, false
            );
            int var10 = var8;
            if (insta != null) {
                String id = blockId(var9);
                if (blatant != null && blatant.remove(id)) {
                    // old Blatant marks are plain Instamine now
                    if (!insta.contains(id)) {
                        insta.add(id);
                    }
                    SkillsScreen.save();
                }
                boolean on = insta.contains(id);
                // click: Instamine on / off
                Runnable flip = () -> {
                    if (on) {
                        insta.remove(id);
                    } else {
                        insta.add(id);
                    }

                    SkillsScreen.save();
                };
                int bx = s.cx + s.cw - 142;
                s.ui.button(var1, s.font(), "mCInsta" + tag + var8, on ? "Instamine ✔" : "Instamine", bx, var2 + 3, 78, 16, s.pmx, s.pmy, on, flip);
            }
            if (var8 > 0) {
                s.ui.button(var1, s.font(), "mCUp" + tag + var8, "↑", s.cx + s.cw - 60, var2 + 3, 22, 16, s.pmx, s.pmy, false, () -> {
                    Collections.swap(var3, var10, var10 - 1);
                    SkillsScreen.save();
                });
            }

            s.ui.button(var1, s.font(), "mCDel" + tag + var8, "✕", s.cx + s.cw - 32, var2 + 3, 22, 16, s.pmx, s.pmy, false, () -> {
                if (var10 < var3.size()) {
                    String gone = var3.remove(var10);
                    if (insta != null) {
                        insta.remove(gone);
                    }
                    if (blatant != null) {
                        blatant.remove(gone);
                    }
                }

                SkillsScreen.save();
            });
            var2 += 24;
        }

        boolean var22 = "mBlkSearch".equals(s.editId) && (s.searchList == null || s.searchList == var3);
        Ui.card(var1, s.cx, var2, s.cw, 26);
        int var23 = s.cx + 6;
        int var24 = s.cw - 12;
        int var11 = var2 + 5;
        GuiUtil.roundedRect(
            var1, var23, var11, var24, 16, 5, var22 ? Theme.accent() : (Ui.in(s.pmx, s.pmy, var23, var11, var24, 16) ? 822083583 : 419430399)
        );
        GuiUtil.roundedRect(var1, var23 + 1, var11 + 1, var24 - 2, 14, 4, Theme.field());
        String var12 = var22 ? s.editBuf.toString() : "";
        var1.text(
            s.font(),
            var12.isEmpty() && !var22 ? "Browse all blocks or search by ID..." : s.font().plainSubstrByWidth(var12, var24 - 12, true),
            var23 + 5,
            var11 + 4,
            var12.isEmpty() && !var22 ? -8948865 : -724230,
            false
        );
        if (var22 && System.currentTimeMillis() / 500L % 2L == 0L) {
            int var13 = var23 + 5 + s.font().width(s.font().plainSubstrByWidth(var12, var24 - 12, true)) + 1;
            var1.fill(var13, var11 + 3, var13 + 1, var11 + 13, -724230);
        }

        s.ui.hit(var23, var11, var24, 16, () -> {
            s.editBuf.setLength(0);
            browsing=var3;
            page=0;
            query="";
            s.searchList = var3;
            openSearch(s);
        });
        var2 += 30;
        if (var22 || browsing==var3) {
            if(var22 && !query.equals(var12)){page=0;query=var12;}
            var12=query;
            List<Block> results=searchBlocks(query,Integer.MAX_VALUE);
            int pages=Math.max(1,(results.size()+9)/10);
            page=Math.clamp(page,0,pages-1);
            final String keep=query;
            var1.text(s.font(),results.size()+" blocks   "+(page+1)+" / "+pages,s.cx+5,var2+5,Ui.MUTED,false);
            int bx=s.cx+s.cw-115;
            for(int i=0;i<3;i++){
                final int action=i;
                s.ui.button(var1,s.font(),"browse"+tag+i,new String[]{"Prev","Next","Close"}[i],bx+i*38,var2,36,16,s.pmx,s.pmy,false,()->{
                    if(action==2){browsing=null;s.searchList=null;s.editId=null;return;}
                    page=Math.floorMod(page+(action==0?-1:1),pages);
                    s.searchList=var3;s.editBuf.setLength(0);s.editBuf.append(keep);openSearch(s);
                });
            }
            var2+=20;
            List<Block> var25=results.subList(page*10,Math.min(results.size(),page*10+10));
            if (var25.isEmpty()) {
                var1.text(s.font(), "No block matches \"" + var12 + "\"", s.cx + 8, var2 + 2, -6382936, false);
                var2 += 14;
            }

            for (Block var15 : var25) {
                if(var2>=s.clipBot || var2+20<=s.clipTop){var2+=22;continue;}
                String var16 = blockId(var15);
                boolean var17 = var3.contains(var16);
                boolean var18 = Ui.in(s.pmx, s.pmy, s.cx, var2, s.cw, 20);
                GuiUtil.roundedRect(var1, s.cx, var2, s.cw, 20, 5, var18 ? 553648127 : 218103807);
                if(var15.asItem()!=Items.AIR)var1.item(new ItemStack(var15.asItem()), s.cx + 4, var2 + 2);
                var1.text(
                    s.font(),
                    s.font().plainSubstrByWidth(var15.getName().getString(), s.cw / 2),
                    s.cx + 26,
                    var2 + 6,
                    var17 ? Theme.accent() : -724230,
                    false
                );
                String var19 = var16.replace("minecraft:", "");
                var1.text(
                    s.font(),
                    s.font().plainSubstrByWidth(var17 ? "added" : var19, s.cw / 2 - 40),
                    s.cx + s.cw - 8 - s.font().width(s.font().plainSubstrByWidth(var17 ? "added" : var19, s.cw / 2 - 40)),
                    var2 + 6,
                    -6382936,
                    false
                );
                s.ui.hit(s.cx, var2, s.cw, 20, () -> {
                    if (!var3.contains(var16)) {
                        var3.add(var16);
                    }

                    SkillsScreen.save();
                    openSearch(s);
                });
                var2 += 22;
            }
        }

        return var2;
    }

    static int mineComm(SkillsScreen s, GuiGraphicsExtractor var1, int var2, ModConfig var3) {
        ModConfig.Mining var4 = var3.mining;
        Minecraft var5 = Minecraft.getInstance();
        int var6 = s.labelCard(
            var1,
            "How it works",
            "/warp forge, walks to the Emissary and right-clicks it, claims every finished commission, then does the easiest open one: titanium, then mithril, then Glacite Walkers (pickaxe), then Goblins (weapon). \"Commission Complete\" in chat sends it back to claim. Claimed s run: "
                + Commissions.claimed()
                + ". /h comm starts or stops it.",
            var2,
            100
        );
        boolean var7 = Commissions.running();
        s.ui
            .button(
                var1, s.font(), "mCommGo", var7 ? "Stop" : "Start", s.cx + s.cw - 90, var2 + (var6 - 18) / 2, 80, 18, s.pmx, s.pmy, !var7, () -> {
                    if (Commissions.running()) {
                        Commissions.stop(var5, "Stopped.");
                    } else {
                        var4.mode = 2;
                        SkillsScreen.save();
                        Commissions.start(var5);
                        s.onClose();
                    }
                }
            );
        var2 += var6 + 4;
        var2 = s.toggleRow(
            var1,
            "mCommSlay",
            UiText.title("mCommSlay"),
            UiText.desc("mCommSlay"),
            var2,
            var4.commSlayers,
            () -> var4.commSlayers = !var4.commSlayers
        );
        var2 = s.slider(
            var1,
            "mPickSlot",
            UiText.title("mPickSlot"),
            UiText.desc("mPickSlot"),
            var2,
            () -> var4.pickaxeSlot + 1,
            var1x -> var4.pickaxeSlot = (int)var1x - 1,
            1.0,
            9.0,
            1.0,
            SkillsScreen.WHOLE
        );
        var2 = s.slider(
            var1,
            "mWeapSlot",
            UiText.title("mWeapSlot"),
            UiText.desc("mWeapSlot"),
            var2,
            () -> var4.weaponSlot + 1,
            var1x -> var4.weaponSlot = (int)var1x - 1,
            1.0,
            9.0,
            1.0,
            SkillsScreen.WHOLE
        );
        var2 = s.sub(var1, "Spots", var2);
        var6 = s.labelCard(
            var1, "Emissary", var4.emissaryX + " " + var4.emissaryY + " " + var4.emissaryZ + ". The one it walks to after /warp forge.", var2, 90
        );
        s.ui.button(var1, s.font(), "mEmHere", "Set here", s.cx + s.cw - 80, var2 + (var6 - 16) / 2, 70, 16, s.pmx, s.pmy, false, () -> {
            if (var5.player != null) {
                BlockPos var2x = var5.player.blockPosition();
                var4.emissaryX = var2x.getX();
                var4.emissaryY = var2x.getY();
                var4.emissaryZ = var2x.getZ();
                SkillsScreen.save();
            }
        });
        var2 += var6 + 4;

        for (Commissions.Area var9 : Commissions.AREAS) {
            BlockPos var10 = Commissions.spot(var9);
            boolean var11 = Commissions.customSpot(var9);
            var6 = s.labelCard(
                var1,
                var9.name(),
                var10.getX() + " " + var10.getY() + " " + var10.getZ() + (var11 ? " (yours)" : " (built-in estimate: stand in the area and Set here)"),
                var2,
                160
            );
            s.ui
                .button(
                    var1,
                    s.font(),
                    "mSpot" + var9.key(),
                    "Set here",
                    s.cx + s.cw - 80,
                    var2 + (var6 - 16) / 2,
                    70,
                    16,
                    s.pmx,
                    s.pmy,
                    false,
                    () -> Commissions.setSpotHere(var5, var9)
                );
            if (var11) {
                s.ui
                    .button(
                        var1,
                        s.font(),
                        "mSpotR" + var9.key(),
                        "Reset",
                        s.cx + s.cw - 150,
                        var2 + (var6 - 16) / 2,
                        64,
                        16,
                        s.pmx,
                        s.pmy,
                        false,
                        () -> Commissions.resetSpot(var5, var9)
                    );
            }

            var2 += var6 + 4;
        }

        return var2;
    }

    static int routeSteps(SkillsScreen s, GuiGraphicsExtractor var1, int var2, String var3, Routes.Book var4, ModConfig.Route var5, int var6) {
        for (int var7 = 0; var7 < var5.steps.size(); var7++) {
            ModConfig.RouteStep var8 = var5.steps.get(var7);
            Ui.card(var1, s.cx, var2, s.cw, 18);
            String var10 = var8.type;

            String var9 = switch (var10) {
                case "warp" -> "Etherwarp";
                case "mine" -> "Mine";
                default -> "Walk";
            };
            var10 = var8.type.equals("mine") ? " (" + String.join(", ", var8.blocks.stream().map(var0 -> var0.replace("minecraft:", "")).toList()) + ")" : "";
            var1.text(
                s.font(),
                s.font().plainSubstrByWidth(var7 + 1 + ". " + var9 + " " + var8.x + " " + var8.y + " " + var8.z + var10, s.cw - 40),
                s.cx + 8,
                var2 + 5,
                var7 == var6 ? Theme.accent() : -724230,
                false
            );
            int var13 = var7;
            s.ui.button(var1, s.font(), var3 + var7, "✕", s.cx + s.cw - 26, var2 + 1, 20, 16, s.pmx, s.pmy, false, () -> {
                var4.halt(Minecraft.getInstance());
                if (var13 < var5.steps.size()) {
                    var5.steps.remove(var13);
                }

                SkillsScreen.save();
            });
            var2 += 20;
        }

        return var2 + 4;
    }

    static int mineRoutes(SkillsScreen s, GuiGraphicsExtractor var1, int var2, ModConfig var3) {
        ModConfig.Mining var4 = var3.mining;
        Minecraft var5 = Minecraft.getInstance();
        ArrayList<String> var6 = new ArrayList<>(var4.routes.keySet());
        if (var6.isEmpty()) {
            int var7 = s.labelCard(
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
            var2 = s.dropdown(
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

        ModConfig.Route var24 = RouteLoader.current();
        if (var24 != null) {
            boolean var25 = Routes.running();
            int var9 = s.labelCard(
                var1,
                var4.route + ": " + var24.steps.size() + " step" + (var24.steps.size() == 1 ? "" : "s"),
                var25 ? Routes.status() : "Runs the steps in order and loops. Etherwarp needs an Aspect of the Void in your hotbar.",
                var2,
                250
            );
            int var10 = var2 + (var9 - 16) / 2;
            s.ui.button(var1, s.font(), "mRtGo", var25 ? "Stop" : "Start", s.cx + s.cw - 70, var10, 60, 16, s.pmx, s.pmy, !var25, () -> {
                if (Routes.running()) {
                    Routes.stop(var5, "Stopped.");
                } else {
                    var4.mode = 3;
                    SkillsScreen.save();
                    Routes.start(var5);
                    if (Routes.running()) {
                        s.onClose();
                    }
                }
            });
            s.ui
                .button(
                    var1, s.font(), "mRtShow", var4.showRoute ? "Hide" : "Show", s.cx + s.cw - 136, var10, 60, 16, s.pmx, s.pmy, false, () -> {
                        var4.showRoute = !var4.showRoute;
                        SkillsScreen.save();
                    }
                );
            s.ui
                .button(
                    var1,
                    s.font(),
                    "mRtDel",
                    "Delete",
                    s.cx + s.cw - 202,
                    var10,
                    60,
                    16,
                    s.pmx,
                    s.pmy,
                    false,
                    () -> RouteLoader.delete(var5, Routes.MINING, var4.route)
                );
            s.ui
                .button(
                    var1,
                    s.font(),
                    "mRtUn",
                    "Unload",
                    s.cx + s.cw - 268,
                    var10,
                    60,
                    16,
                    s.pmx,
                    s.pmy,
                    false,
                    () -> RouteLoader.unload(var5, Routes.MINING)
                );
            var2 += var9 + 4;
            var2 = routeSteps(s, var1, var2, "mRtX", Routes.MINING, var24, var25 ? Routes.index() : -1);
        }

        var2 = s.textRow(
            var1, "mRtNew", UiText.title("mRtNew"), UiText.desc("mRtNew"), var2, "", "name", 24, var1x -> {
                String var2x = var1x.trim().replaceAll("\\s+", "_");
                if (!var2x.isEmpty()) {
                    RouteLoader.create(var5, Routes.MINING, var2x);
                }
            }
        );
        var2 = s.sub(var1, "Waypoints", var2);
        var2 = s.toggleRow(
            var1,
            "mRtEdit",
            UiText.title("mRtEdit"),
            UiText.desc("mRtEdit"),
            var2,
            var4.routeEdit,
            () -> var4.routeEdit = !var4.routeEdit
        );
        int var26 = s.labelCard(var1, "Colour", "Fill and border colour of the waypoint blocks.", var2, 154);

        for (int var28 = 0; var28 < SkillsScreen.SWATCHES.length; var28++) {
            int var29 = s.cx + s.cw - 10 - (SkillsScreen.SWATCHES.length - var28) * 18;
            int var11 = var2 + (var26 - 14) / 2;
            boolean var12 = (var4.waypointColor & 16777215) == SkillsScreen.SWATCHES[var28];
            GuiUtil.roundedRect(var1, var29 - 1, var11 - 1, 16, 16, 4, var12 ? -1 : 822083583);
            GuiUtil.roundedRect(var1, var29, var11, 14, 14, 3, 0xFF000000 | SkillsScreen.SWATCHES[var28]);
            int var13 = SkillsScreen.SWATCHES[var28];
            s.ui.hit(var29, var11, 14, 14, () -> {
                var4.waypointColor = var13;
                SkillsScreen.save();
            });
        }

        var2 += var26 + 4;
        var2 = s.textRow(
            var1,
            "mWpHex",
            UiText.title("mWpHex"),
            UiText.desc("mWpHex"),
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
        var2 = s.slider(
            var1,
            "mWpFill",
            UiText.title("mWpFill"),
            UiText.desc("mWpFill"),
            var2,
            () -> var4.waypointOpacity,
            var1x -> var4.waypointOpacity = (int)var1x,
            0.0,
            100.0,
            1.0,
            SkillsScreen.PCT
        );
        var2 = s.slider(
            var1,
            "mWpBorder",
            UiText.title("mWpBorder"),
            UiText.desc("mWpBorder"),
            var2,
            () -> var4.waypointBorder,
            var1x -> var4.waypointBorder = (int)var1x,
            0.0,
            100.0,
            1.0,
            SkillsScreen.PCT
        );
        var26 = s.labelCard(
            var1,
            "Commands",
            "/h add walk | warp | minable [blocks]   /h route new | load | unload | delete <name>   /h route start | stop | list | remove [n|last] | clear | show | hide",
            var2,
            10
        );
        return var2 + var26 + 4;
    }
}
