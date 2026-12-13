package com.ryclient.gui;

import com.ryclient.RyClient;
import com.ryclient.core.MacroConfig;
import com.ryclient.gui.Tabs.*;
import com.ryclient.keys.KeyHolder;
import com.ryclient.recorder.Playback;
import com.ryclient.recorder.Recorder;
import com.ryclient.recorder.RecordingFiles;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Matrix3x2fStack;

/** The address bar: search, suggestions and typed commands. */
public final class TabSearch {
    private TabSearch() {
    }

    public static boolean focused() {
        return Tabs.focused;
    }

    public static String query() {
        return Tabs.query.toString();
    }

    public static void focusSearch() {
        Tabs.focused = true;
        Tabs.allSelected = !Tabs.query.isEmpty();
        Tabs.caretTime = System.currentTimeMillis();
        Screen var0 = Minecraft.getInstance().gui.screen();
        if (var0 != null) {
            var0.setFocused(null);
        }

        GuiUtil.textInput(Tabs.SEARCH_INPUT, true);
        refresh();
    }

    public static void closeSearch() {
        if (Tabs.focused) {
            GuiUtil.textInput(Tabs.SEARCH_INPUT, false);
        }

        Tabs.focused = false;
        Tabs.allSelected = false;
        Tabs.query.setLength(0);
        Tabs.suggestions = List.of();
    }

    public static void anchorDropdown(int var0, int var1, int var2) {
        Tabs.anchorX = var0;
        Tabs.anchorY = var1;
        Tabs.anchorW = var2;
    }

    static void refresh() {
        Tabs.selected = 0;
        Tabs.suggestions = buildSuggestions(Tabs.query.toString().trim());
    }

    static boolean matches(String var0, String... var1) {
        if (var0.isEmpty()) {
            return true;
        } else {
            String var2 = var0.toLowerCase(Locale.ROOT);

            for (String var6 : var1) {
                if (var6 != null && var6.toLowerCase(Locale.ROOT).contains(var2)) {
                    return true;
                }
            }

            for (String var15 : var2.split("\\s+")) {
                boolean var7 = false;

                for (String var11 : var1) {
                    if (var11 != null && var11.toLowerCase(Locale.ROOT).contains(var15)) {
                        var7 = true;
                    }
                }

                if (!var7) {
                    return false;
                }
            }

            return true;
        }
    }

    static List<Tabs.Suggestion> buildSuggestions(String var0) {
        List<Tabs.Suggestion> var1 = new ArrayList<>();
        Minecraft var2 = Minecraft.getInstance();
        if (var0.startsWith("/")) {
            String var11 = var0.substring(1);
            var1.add(new Tabs.Suggestion("Run " + var0, "command", new ItemStack(Items.COMMAND_BLOCK), () -> runCommand(var11)));
            if (var11.isEmpty() || "ryclient record".startsWith(var11) || var11.startsWith("record")) {
                var1.add(new Tabs.Suggestion("/ryclient record <name>", "start recording a preset", new ItemStack(Items.JUKEBOX), () -> {
                    Tabs.query.setLength(0);
                    Tabs.query.append("/ryclient record ");
                    Tabs.allSelected = false;
                    refresh();
                }));
            }

            return var1;
        } else {
            for (Tabs.Tab var6 : Tabs.shown()) {
                if (matches(var0, var6.title, var6.keywords, var6.url)) {
                    var1.add(new Tabs.Suggestion(var6.title, var6.url, var6.icon, () -> Tabs.open(var6, null)));
                }
            }

            if (!var0.isEmpty()) {
                MacroConfig var10 = RyClient.config();

                for (Tabs.Tab var7 : ModulesScreen.MODULES) {
                    if (matches(var0, var7.title + " module", var7.keywords + " module toggle enable disable on off")) {
                        boolean var8 = var10.moduleOn(var7.name());
                        var1.add(new Tabs.Suggestion((var8 ? "Turn off " : "Turn on ") + var7.title, "module", var7.icon, () -> {
                            ModulesScreen.setModule(var10, var7, !var10.moduleOn(var7.name()));
                            refresh();
                        }));
                    }
                }

                for (String[] var16 : SettingsScreen.searchIndex()) {
                    if (matches(var0, var16[0], var16[1] + " setting")) {
                        var1.add(new Tabs.Suggestion(var16[0], "settings · " + var16[1], Tabs.Tab.SETTINGS.icon, () -> {
                            SettingsScreen.focusSetting(var16[0], var16[1]);
                            Tabs.open(Tabs.Tab.SETTINGS, null);
                        }));
                    }
                }

                String[][] var14 = new String[][]{
                    {"Wardrobe swapper", "DUNGEONS", "wd keybind armor"},
                    {"Wardrobe menu keybind", "DUNGEONS", "wd"},
                    {"Leap menu", "DUNGEONS", "spirit leap class position arrange"},
                    {"Name changer", "MISC", "nick fake name"},
                    {"Hide server ID", "MISC", "server id hider scoreboard streamer"},
                    {"Storage search", "MISC", "storage ender chest backpack search find highlight"},
                    {"Pet menu keybind", "DUNGEONS", "pets quick summon swap"},
                    {"Equipment menu", "DUNGEONS", "equipment eq"},
                    {"Pets menu", "DUNGEONS", "pets"},
                    {"Loadout swapper", "DUNGEONS", "loadout ld keybind swap"},
                    {"Auto fishing", "FISHING", "autofish start stop toggle key"},
                    {"Bite detection", "FISHING", "bite marker sound splash motion"},
                    {"Sea creature auto-kill", "FISHING", "combat hyperion weapon radius aim"},
                    {"Fishing safety", "FISHING", "health drift knockback anti afk"},
                    {"Fishing HUD", "FISHING", "status hud overlay corner opacity"},
                    {"Mithril miner", "MINING", "mine mithril start stop key"},
                    {"Mining priority", "MINING", "priority blue green gray titanium msb"},
                    {"Self-learning mining", "MINING", "learn mining habits rotation"},
                    {"Foraging route", "FORAGING", "custom route walk warp waypoint steps load save"},
                    {"Selected trees", "FORAGING", "tree outline whitelist blacklist list only skip"},
                    {"Throw axe", "FORAGING", "throw axe range cooldown"},
                    {"Chop order", "FORAGING", "order trunk branches bottom top sweep"},
                    {"Look around while walking", "ROTATIONS", "free look camera rotate moving pathfinder"},
                    {"Rotation multiplier", "ROTATIONS", "speed multiplier turn pace"},
                    {"Self-learning rotations", "ROTATIONS", "learn mouse habits profile"},
                    {"Walking (pathfinder)", "ROTATIONS", "walk sprint run jump pathfinding lookat"},
                    {"Mudworm macro", "HUNTING", "mudworm etherwarp aotv rewarp"},
                    {"Lushlilac macro", "HUNTING", "lushlilac lilac azalea bush route etherwarp"},
                    {"Auto Lasso Reel", "HUNTING", "lasso reel hunting"},
                    {"Auto Catch", "HUNTING", "auto catch mobs lasso frog axolotl"},
                    {"Blatant rotations", "ROTATIONS", "blatant snap fast rotation"},
                    {"Etherwarp travel", "ROTATIONS", "etherwarp aotv warp travel teleport goto target"},
                    {"Kill mobs around you", "COMBAT", "combat kill mobs leash"}
                };

                for (String[] var23 : var14) {
                    Tabs.Tab var9 = Tabs.Tab.valueOf(var23[1]);
                    if (ModulesScreen.visible(var9) && matches(var0, var23[0], var23[2])) {
                        var1.add(new Tabs.Suggestion(var23[0], "settings · " + var9.title, var9.icon, () -> Tabs.open(var9, null)));
                    }
                }

                for (String var21 : RecordingFiles.names()) {
                    if (matches(var0, var21, "play replay recording preset")) {
                        var1.add(new Tabs.Suggestion("Play \"" + var21 + "\"", "recording", new ItemStack(Items.MUSIC_DISC_CAT), () -> {
                            var2.gui.setScreen(null);
                            Playback.play(var2, var21, false);
                        }));
                    }
                }

                if (matches(var0, "start record new recording")) {
                    var1.add(new Tabs.Suggestion("Start a new recording", "recorder", new ItemStack(Items.REDSTONE), () -> {
                        var2.gui.setScreen(null);
                        Recorder.startCountdown(var2, RecordingFiles.autoName());
                    }));
                }

                if (matches(var0, "release held keys stop holding all")) {
                    var1.add(new Tabs.Suggestion("Release all held keys", KeyHolder.heldCount() + " held", new ItemStack(Items.TRIPWIRE_HOOK), () -> {
                        KeyHolder.releaseAll();
                        closeSearch();
                    }));
                }

                if (matches(var0, "start stop macro run toggle")) {
                    var1.add(
                        new Tabs.Suggestion(
                            RyClient.anyRunning() ? "Stop the macro" : "Start the macro", "macro", new ItemStack(Items.REDSTONE_TORCH), () -> {
                                closeSearch();
                                RyClient.toggleSelected(var2);
                            }
                        )
                    );
                }
            }

            if (var1.size() > 8) {
                var1 = var1.subList(0, 8);
            }

            return var1;
        }
    }

    static void runCommand(String var0) {
        Minecraft var1 = Minecraft.getInstance();
        closeSearch();
        if (var1.getConnection() != null && !var0.isBlank()) {
            var1.gui.setScreen(null);
            var1.getConnection().sendCommand(var0.trim());
        }
    }

    static void submit() {
        if (!Tabs.suggestions.isEmpty()) {
            GuiUtil.clickSound();
            Tabs.suggestions.get(Math.max(0, Math.min(Tabs.selected, Tabs.suggestions.size() - 1))).action().run();
        }
    }

    public static boolean keyPressed(KeyEvent var0, Tabs.Tab var1) {
        int var2 = var0.key();
        boolean var3 = var0.hasControlDown();
        if (var3 && var2 == 15) {
            focusSearch();
            return true;
        } else if (var3 && var2 == 23) {
            Tabs.open(Tabs.Tab.HOME, null);
            return true;
        } else if (Tabs.picker && var2 == 41) {
            Tabs.picker = false;
            return true;
        } else if (var3 && var2 >= 30 && var2 <= 38) {
            Tabs.Tab[] var8 = TabChrome.sidebar(var1);
            int var9 = var2 - 30;
            if (var9 < var8.length) {
                Tabs.open(var8[var9], null);
            }

            return true;
        } else if (var3 && var2 == 16) {
            Tabs.picker = !Tabs.picker;
            Tabs.pickScroll = 0.0;
            return true;
        } else if (var3 && var2 == 43) {
            Tabs.Tab[] var7 = TabChrome.sidebar(var1);
            int var5 = Arrays.asList(var7).indexOf(var1);
            int var6 = (Math.max(0, var5) + (var0.hasShiftDown() ? var7.length - 1 : 1)) % var7.length;
            Tabs.open(var7[var6], null);
            return true;
        } else if (var0.hasAltDown() && var2 == 80) {
            Tabs.back();
            return true;
        } else if (var0.hasAltDown() && var2 == 79) {
            Tabs.forward();
            return true;
        } else if (!Tabs.focused) {
            return false;
        } else {
            switch (var2) {
                case 4:
                    if (var3) {
                        Tabs.allSelected = true;
                    }
                    break;
                case 25:
                    if (var3) {
                        if (Tabs.allSelected) {
                            Tabs.query.setLength(0);
                        }

                        Tabs.allSelected = false;
                        String var4 = Minecraft.getInstance().keyboardHandler.getClipboard();
                        Tabs.query.append(var4.replaceAll("[\\r\\n]", " "));
                        refresh();
                    }
                    break;
                case 40:
                case 88:
                    submit();
                    break;
                case 41:
                    closeSearch();
                    break;
                case 42:
                    if (!Tabs.allSelected && !var3) {
                        if (!Tabs.query.isEmpty()) {
                            Tabs.query.setLength(Tabs.query.length() - 1);
                        }
                    } else {
                        Tabs.query.setLength(var3 && !Tabs.allSelected ? Math.max(0, Tabs.query.toString().trim().lastIndexOf(32) + 1) : 0);
                    }

                    Tabs.allSelected = false;
                    refresh();
                    break;
                case 81:
                    Tabs.selected = Tabs.suggestions.isEmpty() ? 0 : (Tabs.selected + 1) % Tabs.suggestions.size();
                    break;
                case 82:
                    Tabs.selected = Tabs.suggestions.isEmpty() ? 0 : (Tabs.selected + Tabs.suggestions.size() - 1) % Tabs.suggestions.size();
            }

            Tabs.caretTime = System.currentTimeMillis();
            return true;
        }
    }

    public static boolean charTyped(CharacterEvent var0) {
        if (!Tabs.focused) {
            return false;
        } else if (!var0.isAllowedChatCharacter()) {
            return true;
        } else {
            if (Tabs.allSelected) {
                Tabs.query.setLength(0);
            }

            Tabs.allSelected = false;
            if (Tabs.query.length() < 120) {
                Tabs.query.append(var0.codepointAsString());
            }

            Tabs.caretTime = System.currentTimeMillis();
            refresh();
            return true;
        }
    }

    static boolean inHomeSearch(double var0, double var2) {
        return Tabs.current == Tabs.Tab.HOME && HomeScreen.searchHit(var0, var2);
    }

    public static void drawQuery(GuiGraphicsExtractor var0, Font var1, int var2, int var3, int var4, String var5) {
        String var6 = Tabs.query.toString();
        if (var6.isEmpty()) {
            var0.text(var1, var5, var2, var3, -2130706433, false);
        }

        String var7 = var6;

        while (var1.width(var7) > var4 - 4 && !var7.isEmpty()) {
            var7 = var7.substring(1);
        }

        if (Tabs.allSelected && !var6.isEmpty()) {
            var0.fill(var2 - 1, var3 - 1, var2 + var1.width(var7) + 1, var3 + 9, Theme.accent(112));
        }

        var0.text(var1, var7, var2, var3, -593430, false);
        if (Tabs.focused && (System.currentTimeMillis() - Tabs.caretTime) % 1000L < 550L) {
            int var8 = var2 + var1.width(var7);
            var0.fill(var8, var3 - 1, var8 + 1, var3 + 9, -593430);
        }
    }
}
