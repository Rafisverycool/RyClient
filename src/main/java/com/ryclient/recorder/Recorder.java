package com.ryclient.recorder;

import com.ryclient.RyClient;
import com.ryclient.core.MacroConfig;
import com.ryclient.gui.recorder.MyomScreen;
import com.ryclient.gui.recorder.RenameRecordingScreen;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map.Entry;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.phys.Vec3;

/** Player recorder: capturing inputs into a recording. */
public final class Recorder {
    static final Gson GSON = new GsonBuilder().create();
    static final Path DIR = FabricLoader.getInstance().getGameDir().resolve("ryclient").resolve("recordings");
    static final Path OLD_DIR = FabricLoader.getInstance().getConfigDir().resolve("ryclient").resolve("recordings");
    static boolean migrated;
    static Recorder.Recording rec;
    static final Map<String, Integer> recIndex = new HashMap<>();
    static final List<Recorder.Ev> pending = new ArrayList<>();
    static boolean lastWasContainer;
    static int countdown = -1;
    static String countdownName;
    static Recorder.Recording play;
    static int pos;
    static int waited;
    static boolean loop;
    static float[] track;
    static float yawShift;
    static float fromY;
    static float fromP;
    static final float BLEND_TICKS = 8.0F;
    static final Set<String> touched = new HashSet<>();
    static final Map<KeyMapping, Integer> lastCounts = new HashMap<>();
    static float[] rot = new float[3072];
    static int rotLen;
    static long lastSampleNanos;
    static final Field CLICK_COUNT;
    static final Field HOVERED_SLOT;
    static float[] posBuf;
    static int posLen;
    static boolean walking;
    static String routeName;
    static Recorder.Recording routeRec;
    static long routeLoaded;
    static double playOx;
    static double playOy;
    static double playOz;
    static final Map<String, Recorder.Info> INFO_CACHE;
    static long listedAt;
    static final Map<String, Entry<Long, Recorder.Info>> FILE_CACHE;

    private Recorder() {
    }

    static MacroConfig.RecCfg opts() {
        MacroConfig var0 = RyClient.config();
        return var0 != null && var0.rec != null ? var0.rec : new MacroConfig.RecCfg();
    }

    public static boolean recording() {
        return rec != null;
    }

    public static boolean playing() {
        return play != null;
    }

    public static boolean countingDown() {
        return countdown >= 0;
    }

    public static int countdownSeconds() {
        return (countdown + 19) / 20;
    }

    public static int recordTicks() {
        return rec == null ? 0 : rec.frames.size();
    }

    public static String playingName() {
        return play == null ? "" : play.name;
    }

    public static int playPos() {
        return pos;
    }

    public static int playLength() {
        return play == null ? 0 : play.frames.size();
    }

    public static boolean looping() {
        return loop;
    }

    public static String clock(int var0) {
        int var1 = var0 / 20;
        return var1 / 60 + ":" + String.format(Locale.ROOT, "%02d", var1 % 60);
    }

    static void say(Minecraft var0, ChatFormatting var1, String var2) {
        if (var0.player != null) {
            if (com.ryclient.altar.macro.AltarMacro.chatAllowed()) var0.player.sendSystemMessage(Component.literal("[RyClient] ").withStyle(ChatFormatting.GOLD).append(Component.literal(var2).withStyle(var1)));
        }
    }

    static boolean skip(Minecraft var0, KeyMapping var1) {
        if (RyClient.isOwnMapping(var1)) {
            return true;
        } else if (var1.getName().startsWith("key.debug")) {
            return true;
        } else if (var1 != var0.options.keyChat && var1 != var0.options.keyCommand && var1 != var0.options.keyScreenshot && var1 != var0.options.keyFullscreen) {
            for (KeyMapping var5 : var0.options.keyHotbarSlots) {
                if (var1 == var5) {
                    return true;
                }
            }

            return false;
        } else {
            return true;
        }
    }

    static int clicks(KeyMapping var0) {
        if (CLICK_COUNT == null) {
            return 0;
        } else {
            try {
                return CLICK_COUNT.getInt(var0);
            } catch (IllegalAccessException var2) {
                return 0;
            }
        }
    }

    static void addClicks(KeyMapping var0, int var1) {
        if (CLICK_COUNT != null && var1 > 0) {
            try {
                CLICK_COUNT.setInt(var0, CLICK_COUNT.getInt(var0) + var1);
            } catch (IllegalAccessException var3) {
            }
        }
    }

    public static void startCountdown(Minecraft var0, String var1) {
        if (recording() || playing()) {
            stopAll(var0);
        }

        countdownName = var1;
        countdown = Math.max(0, Math.min(10, opts().countdown)) * 20;
    }

    public static void startRecording(Minecraft var0, String var1) {
        if (var0.player != null) {
            Playback.stopPlayback(var0, false);
            countdown = -1;
            var1 = RecordingFiles.clean(var1);
            if (var1.isEmpty()) {
                var1 = RecordingFiles.autoName();
            }

            rec = new Recorder.Recording();
            rec.name = var1;
            rec.created = System.currentTimeMillis();
            rec.noCam = !opts().camera;
            rec.noSlot = !opts().hotbar;
            recIndex.clear();
            pending.clear();
            lastCounts.clear();

            for (KeyMapping var5 : var0.options.keyMappings) {
                lastCounts.put(var5, clicks(var5));
            }

            rotLen = 0;
            lastSampleNanos = 0L;
            posLen = 0;
            rec.hasStart = true;
            rec.sx = var0.player.getX();
            rec.sy = var0.player.getY();
            rec.sz = var0.player.getZ();
            lastWasContainer = var0.gui.screen() instanceof AbstractContainerScreen;
            say(var0, ChatFormatting.RED, "● Recording \"" + var1 + "\". Stop with /ryclient record stop or the panic key.");
        }
    }

    public static void stopRecording(Minecraft var0) {
        stopRecording(var0, true);
    }

    public static void stopRecording(Minecraft var0, boolean var1) {
        if (rec != null) {
            Recorder.Recording var2 = rec;
            rec = null;
            if (rotLen > 0 && !var2.noCam) {
                var2.r = Arrays.copyOf(rot, rotLen);
            }

            var2.pos = Arrays.copyOf(posBuf, Math.min(posLen, var2.frames.size() * 3));

            while (var2.frames.size() > 1) {
                Recorder.Frame var3 = var2.frames.get(var2.frames.size() - 1);
                if (var3.d != null && var3.d.length > 0 || var3.c != null || var3.e != null) {
                    break;
                }

                var2.frames.remove(var2.frames.size() - 1);
            }

            if (var2.pos.length > var2.frames.size() * 3) {
                var2.pos = Arrays.copyOf(var2.pos, var2.frames.size() * 3);
            }

            RecordingFiles.save(var2);
            say(var0, ChatFormatting.GREEN, "Saved \"" + var2.name + "\" (" + clock(var2.frames.size()) + ").");
            if (var1 && var0.player != null) {
                var0.gui.setScreen(new RenameRecordingScreen(var2.name, var0.gui.screen()));
            }
        }
    }

    static int index(String var0) {
        return recIndex.computeIfAbsent(var0, var0x -> {
            rec.keys.add(var0x);
            return rec.keys.size() - 1;
        });
    }

    static void capture(Minecraft var0) {
        LocalPlayer var1 = var0.player;
        Recorder.Frame var2 = new Recorder.Frame();
        var2.y = var1.getYRot();
        var2.p = var1.getXRot();
        var2.s = var1.getInventory().getSelectedSlot();
        ArrayList<Integer> var3 = new ArrayList<>();
        ArrayList<Integer> var4 = new ArrayList<>();

        for (KeyMapping var8 : var0.options.keyMappings) {
            if (!skip(var0, var8)) {
                int var9 = clicks(var8);
                Integer var10 = lastCounts.get(var8);
                int var11 = var10 == null ? 0 : Math.max(0, var9 - var10);
                lastCounts.put(var8, var9);
                if (var8.isDown() || var11 != 0) {
                    int var12 = index(var8.getName());
                    if (var8.isDown()) {
                        var3.add(var12);
                    }

                    for (int var13 = 0; var13 < var11; var13++) {
                        var4.add(var12);
                    }
                }
            }
        }

        var2.d = var3.stream().mapToInt(Integer::intValue).toArray();
        if (!var4.isEmpty()) {
            var2.c = var4.stream().mapToInt(Integer::intValue).toArray();
        }

        boolean var14 = var0.gui.screen() instanceof AbstractContainerScreen;
        if (lastWasContainer && var0.gui.screen() == null) {
            pending.add(Recorder.Ev.of("close"));
        }

        lastWasContainer = var14;
        if (!pending.isEmpty()) {
            var2.e = new ArrayList<>(pending);
            pending.clear();
        }

        rec.frames.add(var2);
        if (posLen + 3 > posBuf.length) {
            posBuf = Arrays.copyOf(posBuf, posBuf.length * 2);
        }

        posBuf[posLen++] = (float)(var1.getX() - rec.sx);
        posBuf[posLen++] = (float)(var1.getY() - rec.sy);
        posBuf[posLen++] = (float)(var1.getZ() - rec.sz);
    }

    public static Slot hoveredSlot(AbstractContainerScreen<?> var0) {
        if (HOVERED_SLOT == null) {
            return null;
        } else {
            try {
                return (Slot)HOVERED_SLOT.get(var0);
            } catch (IllegalAccessException var2) {
                return null;
            }
        }
    }

    public static void onSlotClick(AbstractContainerScreen<?> var0, MouseButtonEvent var1) {
        if (rec != null && HOVERED_SLOT != null && opts().menus) {
            Slot var2;
            try {
                var2 = (Slot)HOVERED_SLOT.get(var0);
            } catch (IllegalAccessException var5) {
                return;
            }

            if (var2 != null) {
                Recorder.Ev var3 = Recorder.Ev.of("slot");
                var3.slot = var2.index;
                var3.btn = var1.button();
                ContainerInput var4 = var1.button() == 2 ? ContainerInput.CLONE : (var1.hasShiftDown() ? ContainerInput.QUICK_MOVE : ContainerInput.PICKUP);
                var3.in = var4.name();
                if (var4 == ContainerInput.CLONE) {
                    var3.btn = 2;
                }

                pending.add(var3);
            }
        }
    }

    public static void onSlotKey(AbstractContainerScreen<?> var0, KeyEvent var1) {
        if (rec != null && HOVERED_SLOT != null && opts().menus) {
            Minecraft var2 = Minecraft.getInstance();

            Slot var3;
            try {
                var3 = (Slot)HOVERED_SLOT.get(var0);
            } catch (IllegalAccessException var6) {
                return;
            }

            if (var3 != null) {
                for (int var4 = 0; var4 < 9; var4++) {
                    if (var2.options.keyHotbarSlots[var4].matches(var1)) {
                        Recorder.Ev var5 = Recorder.Ev.of("slot");
                        var5.slot = var3.index;
                        var5.btn = var4;
                        var5.in = ContainerInput.SWAP.name();
                        pending.add(var5);
                        return;
                    }
                }

                if (var2.options.keyDrop.matches(var1)) {
                    Recorder.Ev var7 = Recorder.Ev.of("slot");
                    var7.slot = var3.index;
                    var7.btn = var1.hasControlDown() ? 1 : 0;
                    var7.in = ContainerInput.THROW.name();
                    pending.add(var7);
                }
            }
        }
    }

    public static void onCommand(String var0) {
        if (rec != null && opts().chat) {
            String var1 = var0.toLowerCase(Locale.ROOT);
            if (!var1.startsWith("ryclient") && !var1.startsWith("ry ") && !var1.equals("ry") && !var1.startsWith("h ") && !var1.equals("h")) {
                Recorder.Ev var2 = Recorder.Ev.of("cmd");
                var2.text = var0;
                pending.add(var2);
            }
        }
    }

    public static void onChat(String var0) {
        if (rec != null && opts().chat) {
            Recorder.Ev var1 = Recorder.Ev.of("chat");
            var1.text = var0;
            pending.add(var1);
        }
    }

    public static void stopAll(Minecraft var0) {
        countdown = -1;
        if (rec != null) {
            stopRecording(var0);
        }

        Playback.stopPlayback(var0, true);
    }

    public static void tick(Minecraft var0) {
        if (var0.player == null) {
            if (rec != null) {
                stopRecording(var0, false);
            }

            play = null;
            touched.clear();
            countdown = -1;
        } else {
            if (countdown >= 0) {
                if (countdown == 0) {
                    startRecording(var0, countdownName);
                } else {
                    countdown--;
                }
            }

            if (rec != null) {
                capture(var0);
            }

            if (play != null) {
                Playback.playTick(var0);
            }

            if (opts().showRoute) {
                String var1 = play != null ? play.name : MyomScreen.routeName();
                RecorderRender.drawRoute(var0, var1);
            }
        }
    }

    static {
        Field var0 = null;
        Field var1 = null;

        try {
            var0 = KeyMapping.class.getDeclaredField("clickCount");
            var0.setAccessible(true);
        } catch (Exception var4) {
            RyClient.LOGGER.warn("Recorder: can't read key presses ({}), only held keys are recorded", var4.toString());
        }

        try {
            var1 = AbstractContainerScreen.class.getDeclaredField("hoveredSlot");
            var1.setAccessible(true);
        } catch (Exception var3) {
            RyClient.LOGGER.warn("Recorder: can't read the hovered slot ({}), menu clicks aren't recorded", var3.toString());
        }

        CLICK_COUNT = var0;
        HOVERED_SLOT = var1;
        posBuf = new float[3072];
        INFO_CACHE = new LinkedHashMap<>();
        FILE_CACHE = new HashMap<>();
    }

    public static class Ev {
        public String t;
        public int slot;
        public int btn;
        public String in;
        public String text;

        static Recorder.Ev of(String var0) {
            Recorder.Ev var1 = new Recorder.Ev();
            var1.t = var0;
            return var1;
        }
    }

    public static class Frame {
        public float y;
        public float p;
        public int s;
        public int[] d;
        public int[] c;
        public List<Recorder.Ev> e;
    }

    public record Info(String name, int ticks, int presses, int menuClicks, int messages, long created, List<String> keys) {
    }

    public static class Recording {
        public String name;
        public long created;
        public List<String> keys = new ArrayList<>();
        public List<Recorder.Frame> frames = new ArrayList<>();
        public float[] r;
        public boolean noCam;
        public boolean noSlot;
        public boolean hasStart;
        public double sx;
        public double sy;
        public double sz;
        public float[] pos;
    }
}
