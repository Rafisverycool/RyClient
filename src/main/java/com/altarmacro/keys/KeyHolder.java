package com.altarmacro.keys;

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
import com.altarmacro.gui.skills.*;
import com.altarmacro.hunting.*;
import com.altarmacro.mining.*;
import com.altarmacro.misc.*;
import com.altarmacro.npc.*;
import com.altarmacro.recorder.*;
import com.altarmacro.scheduler.*;
import com.altarmacro.*;


import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.InputConstants.Key;
import com.mojang.blaze3d.platform.InputConstants.Type;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.network.chat.Component;
import org.lwjgl.sdl.SDLMouse;

public final class KeyHolder {
    public static final int OFF = 0;
    public static final int PTT = 1;
    public static final int HOLD = 2;
    public static final String[] MODE_SHORT = new String[]{"OFF", "PTT", "HOLD"};
    public static final String[] MODE_LONG = new String[]{"Off", "Press to toggle", "Hold"};
    public static final String[] MODE_HELP = new String[]{
        "Normal key. Nothing changes.", "Press it in game to start holding, press again to let go.", "Held down right now until you set it back."
    };
    private static final Map<String, Integer> MODES = new LinkedHashMap<>();
    private static final Set<String> LATCHED = new LinkedHashSet<>();
    private static final Map<String, Boolean> LAST = new HashMap<>();
    private static boolean loaded;
    public static final List<KeyHolder.KeyDef> LAYOUT = new ArrayList<>();
    public static final List<KeyHolder.KeyDef> MOUSE = List.of(mouse("LMB", 1), mouse("RMB", 3));
    public static final float LAYOUT_W = 22.5F;
    public static final float LAYOUT_H = 6.25F;
    private static float cx;
    private static float cy;
    private static final int KP_DIVIDE = 84;
    private static final int KP_MINUS = 86;
    private static final int KP_PERIOD = 99;
    private static final int APPLICATION = 101;
    private static final Map<String, List<String>> BOUND_CACHE;
    private static long boundAt;

    private KeyHolder() {
    }

    private static KeyHolder.KeyDef mouse(String var0, int var1) {
        return new KeyHolder.KeyDef(var0, Type.MOUSE.getOrCreate(var1).getName(), 0.0F, 0.0F, 1.0F, 1.0F);
    }

    private static void row(float var0, float var1) {
        cy = var0;
        cx = var1;
    }

    private static void gap(float var0) {
        cx += var0;
    }

    private static void k(String var0, int var1) {
        k(var0, var1, 1.0F, 1.0F);
    }

    private static void k(String var0, int var1, float var2) {
        k(var0, var1, var2, 1.0F);
    }

    private static void k(String var0, int var1, float var2, float var3) {
        LAYOUT.add(new KeyHolder.KeyDef(var0, Type.KEYBOARD.getOrCreate(var1).getName(), cx, cy, var2, var3));
        cx += var2;
    }

    private static MacroConfig.KeyHolderCfg cfg() {
        return AltarMacroClient.config().keys;
    }

    private static void ensureLoaded() {
        if (!loaded) {
            loaded = true;
            MacroConfig.KeyHolderCfg var0 = cfg();
            if (var0.ptt == null) {
                var0.ptt = new ArrayList<>();
            }

            if (var0.armed != null && !var0.armed.isEmpty()) {
                for (String var2 : var0.armed) {
                    if (!var0.ptt.contains(var2)) {
                        var0.ptt.add(var2);
                    }
                }

                var0.armed.clear();
                AltarMacroClient.config().save();
            }

            var0.ptt.removeIf(var0x -> var0x.startsWith("key.mouse.") && MOUSE.stream().noneMatch(var1 -> var1.id().equals(var0x)));

            for (String var4 : var0.ptt) {
                MODES.put(var4, 1);
            }
        }
    }

    private static void savePtt() {
        ArrayList var0 = new ArrayList();

        for (Entry<String, Integer> var2 : MODES.entrySet()) {
            if (var2.getValue() == 1) {
                var0.add(var2.getKey());
            }
        }

        cfg().ptt = var0;
        AltarMacroClient.config().save();
    }

    public static int mode(String var0) {
        ensureLoaded();
        return MODES.getOrDefault(var0, 0);
    }

    public static void setMode(String var0, int var1) {
        ensureLoaded();
        int var2 = mode(var0);
        if (var2 != var1) {
            boolean var3 = isActive(var0);
            if (var1 == 0) {
                MODES.remove(var0);
            } else {
                MODES.put(var0, var1);
            }

            LATCHED.remove(var0);
            if (var3 && !isActive(var0)) {
                release(var0);
            }

            if (var2 == 1 || var1 == 1) {
                savePtt();
            }
        }
    }

    public static void cycle(String var0) {
        setMode(var0, (mode(var0) + 1) % 3);
    }

    public static boolean isActive(String var0) {
        int var1 = mode(var0);
        return var1 == 2 || var1 == 1 && LATCHED.contains(var0);
    }

    public static List<String> active() {
        ensureLoaded();
        ArrayList var0 = new ArrayList();

        for (String var2 : MODES.keySet()) {
            if (isActive(var2)) {
                var0.add(var2);
            }
        }

        return var0;
    }

    public static int heldCount() {
        return active().size();
    }

    public static int count(int var0) {
        ensureLoaded();
        int var1 = 0;

        for (int var3 : MODES.values()) {
            if (var3 == var0) {
                var1++;
            }
        }

        return var1;
    }

    public static void releaseAll() {
        ensureLoaded();

        for (String var1 : active()) {
            if (mode(var1) == 2) {
                MODES.remove(var1);
            }

            LATCHED.remove(var1);
            release(var1);
        }
    }

    public static void resetAll() {
        releaseAll();
        MODES.clear();
        savePtt();
    }

    private static void release(String var0) {
        Key var1 = key(var0);
        if (var1 != null) {
            boolean var2 = physical(var0);

            for (KeyMapping var6 : Minecraft.getInstance().options.keyMappings) {
                if (var6.matches(var1) && var6.isDown() != var2) {
                    var6.setDown(var2);
                }
            }
        }
    }

    public static Key key(String var0) {
        try {
            return InputConstants.getKey(var0);
        } catch (Exception var2) {
            return null;
        }
    }

    public static boolean physical(String var0) {
        Key var1 = key(var0);
        if (var1 != null && var1 != InputConstants.UNKNOWN) {
            if (var1.getType() == Type.MOUSE) {
                MouseHandler var2 = Minecraft.getInstance().mouseHandler;
                int var3 = var1.getValue();
                if (var3 == 1) {
                    return var2.isLeftPressed();
                } else if (var3 == 3) {
                    return var2.isRightPressed();
                } else if (var3 == 2) {
                    return var2.isMiddlePressed();
                } else {
                    try {
                        int var4 = SDLMouse.SDL_GetMouseState((FloatBuffer)null, (FloatBuffer)null);
                        return var3 >= 1 && var3 <= 32 && (var4 & 1 << var3 - 1) != 0;
                    } catch (Throwable var51) {
                        return false;
                    }
                }
            } else {
                return InputConstants.isKeyDown(var1.getValue());
            }
        } else {
            return false;
        }
    }

    public static List<String> boundActions(String var0) {
        if (System.currentTimeMillis() - boundAt > 1000L) {
            BOUND_CACHE.clear();
            boundAt = System.currentTimeMillis();
        }

        return BOUND_CACHE.computeIfAbsent(var0, var0x -> {
            ArrayList var1 = new ArrayList();
            Key var2 = key(var0x);
            if (var2 == null) {
                return var1;
            } else {
                for (KeyMapping var6 : Minecraft.getInstance().options.keyMappings) {
                    if (var6.matches(var2)) {
                        var1.add(Component.translatable(var6.getName()).getString());
                    }
                }

                return var1;
            }
        });
    }

    private static boolean allowed(Minecraft var0) {
        return var0.player != null && (var0.gui.screen() == null || cfg().holdInMenus);
    }

    public static void poll(Minecraft var0) {
        if (var0.player != null) {
            ensureLoaded();
            boolean var1 = var0.gui.screen() == null && var0.isWindowActive();

            for (Entry var3 : MODES.entrySet()) {
                if ((Integer)var3.getValue() == 1) {
                    String var4 = (String)var3.getKey();
                    boolean var5 = physical(var4);
                    Boolean var6 = LAST.put(var4, var5);
                    if (var5 && var6 != null && !var6 && var1 && !LATCHED.remove(var4)) {
                        LATCHED.add(var4);
                    }
                }
            }
        }
    }

    public static void apply(Minecraft var0) {
        if (allowed(var0)) {
            for (String var2 : active()) {
                Key var3 = key(var2);
                if (var3 != null) {
                    for (KeyMapping var7 : var0.options.keyMappings) {
                        if (var7.matches(var3) && !var7.isDown()) {
                            var7.setDown(true);
                        }
                    }
                }
            }
        }
    }

    public static void tick(Minecraft var0) {
        if (var0.player == null) {
            LATCHED.clear();
            LAST.clear();
            if (MODES.containsValue(2)) {
                MODES.values().removeIf(var0x -> var0x == 2);
            }
        } else {
            poll(var0);
            apply(var0);
        }
    }

    public static void debug(Minecraft var0) {
        ensureLoaded();
        if (MODES.isEmpty()) {
            AltarMacro.say(var0, ChatFormatting.GRAY, "No keys are set up. Open the Key Holder and click a key.");
        } else {
            for (Entry<String, Integer> var2 : MODES.entrySet()) {
                String var3 = var2.getKey();
                Key var4 = key(var3);
                StringBuilder var5 = new StringBuilder();
                if (var4 != null) {
                    for (KeyMapping var9 : var0.options.keyMappings) {
                        if (var9.matches(var4)) {
                            var5.append(" ").append(Component.translatable(var9.getName()).getString()).append(var9.isDown() ? "=down" : "=up");
                        }
                    }
                }

                AltarMacro.say(
                    var0,
                    ChatFormatting.GRAY,
                    var3
                        + " "
                        + MODE_SHORT[var2.getValue()]
                        + (isActive(var3) ? " HOLDING" : "")
                        + " real="
                        + physical(var3)
                        + (var5.isEmpty() ? " (not bound to anything)" : var5.toString())
                );
            }
        }
    }

    public static void frame(Minecraft var0) {
        poll(var0);
        apply(var0);
    }

    static {
        int[] var0 = new int[]{4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 23, 24, 25, 26, 27, 28, 29};
        int[] var1 = new int[]{58, 59, 60, 61, 62, 63, 64, 65, 66, 67, 68, 69};
        int[] var2 = new int[]{30, 31, 32, 33, 34, 35, 36, 37, 38, 39};
        row(0.0F, 0.0F);
        k("Esc", 41);
        gap(1.0F);

        for (int var3 = 0; var3 < 12; var3++) {
            k("F" + (var3 + 1), var1[var3]);
            if (var3 == 3 || var3 == 7) {
                gap(0.5F);
            }
        }

        row(0.0F, 15.25F);
        k("PrtSc", 70);
        k("ScrLk", 71);
        k("Pause", 72);
        row(1.25F, 0.0F);
        k("`", 53);

        for (int var7 = 0; var7 < 10; var7++) {
            k(var7 == 9 ? "0" : String.valueOf(var7 + 1), var2[var7]);
        }

        k("-", 45);
        k("=", 46);
        k("Backspace", 42, 2.0F);
        row(1.25F, 15.25F);
        k("Ins", 73);
        k("Home", 74);
        k("PgUp", 75);
        row(1.25F, 18.5F);
        k("Num", 83);
        k("/", 84);
        k("*", 85);
        k("-", 86);
        row(2.25F, 0.0F);
        k("Tab", 43, 1.5F);

        for (char var6 : "QWERTYUIOP".toCharArray()) {
            k(String.valueOf(var6), var0[var6 - 'A']);
        }

        k("[", 47);
        k("]", 48);
        k("\\", 49, 1.5F);
        row(2.25F, 15.25F);
        k("Del", 76);
        k("End", 77);
        k("PgDn", 78);
        row(2.25F, 18.5F);
        k("7", 95);
        k("8", 96);
        k("9", 97);
        k("+", 87, 1.0F, 2.0F);
        row(3.25F, 0.0F);
        k("Caps", 57, 1.75F);

        for (char var15 : "ASDFGHJKL".toCharArray()) {
            k(String.valueOf(var15), var0[var15 - 'A']);
        }

        k(";", 51);
        k("'", 52);
        k("Enter", 40, 2.25F);
        row(3.25F, 18.5F);
        k("4", 92);
        k("5", 93);
        k("6", 94);
        row(4.25F, 0.0F);
        k("L-Shift", 225, 2.25F);

        for (char var16 : "ZXCVBNM".toCharArray()) {
            k(String.valueOf(var16), var0[var16 - 'A']);
        }

        k(",", 54);
        k(".", 55);
        k("/", 56);
        k("R-Shift", 229, 2.75F);
        row(4.25F, 16.25F);
        k("↑", 82);
        row(4.25F, 18.5F);
        k("1", 89);
        k("2", 90);
        k("3", 91);
        k("Ent", 88, 1.0F, 2.0F);
        row(5.25F, 0.0F);
        k("L-Ctrl", 224, 1.25F);
        k("L-Win", 227, 1.25F);
        k("L-Alt", 226, 1.25F);
        k("Spacebar", 44, 6.25F);
        k("R-Alt", 230, 1.25F);
        k("R-Win", 231, 1.25F);
        k("Menu", 101, 1.25F);
        k("R-Ctrl", 228, 1.25F);
        row(5.25F, 15.25F);
        k("←", 80);
        k("↓", 81);
        k("→", 79);
        row(5.25F, 18.5F);
        k("0", 98, 2.0F);
        k(".", 99);
        BOUND_CACHE = new HashMap<>();
    }

    public record KeyDef(String label, String id, float x, float y, float w, float h) {
    }
}
