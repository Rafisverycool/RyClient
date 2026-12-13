package com.ryclient.gui.render;

import com.ryclient.RyClient;
import com.ryclient.core.MacroConfig;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Which fonts RyClient's UI can use: any .ttf/.otf/.ttc dropped in {@code config/ryclient/fonts}, plus a few common
 * fonts already installed on the computer. "Minecraft" keeps the game's own font.
 */
public final class UiFonts {
    public static final String MINECRAFT = "Minecraft";
    public static final String AUTO = "auto";
    /** Installed fonts worth offering, first found wins for "auto". Name, then paths per OS. */
    private static final String[][] SYSTEM = {
        {"Segoe UI", "C:/Windows/Fonts/segoeui.ttf"},
        {"Helvetica", "/System/Library/Fonts/Helvetica.ttc"},
        {"Inter", "/usr/share/fonts/truetype/inter/Inter-Regular.ttf", "/usr/share/fonts/inter/Inter-Regular.otf"},
        {"Noto Sans", "/usr/share/fonts/truetype/noto/NotoSans-Regular.ttf", "/usr/share/fonts/noto/NotoSans-Regular.ttf"},
        {"DejaVu Sans", "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", "/usr/share/fonts/TTF/DejaVuSans.ttf"},
        {"Ubuntu", "/usr/share/fonts/truetype/ubuntu/Ubuntu-R.ttf"},
        {"Bahnschrift", "C:/Windows/Fonts/bahnschrift.ttf"},
        {"Arial", "C:/Windows/Fonts/arial.ttf", "/System/Library/Fonts/Supplemental/Arial.ttf", "/Library/Fonts/Arial.ttf"},
        {"Calibri", "C:/Windows/Fonts/calibri.ttf"},
        {"Verdana", "C:/Windows/Fonts/verdana.ttf", "/System/Library/Fonts/Supplemental/Verdana.ttf"},
        {"Tahoma", "C:/Windows/Fonts/tahoma.ttf", "/System/Library/Fonts/Supplemental/Tahoma.ttf"},
        {"Trebuchet MS", "C:/Windows/Fonts/trebuc.ttf", "/System/Library/Fonts/Supplemental/Trebuchet MS.ttf"},
        {"Consolas", "C:/Windows/Fonts/consola.ttf"},
        {"Menlo", "/System/Library/Fonts/Menlo.ttc"},
    };

    private static Map<String, Path> available;
    private static final Map<String, TtfFont> LOADED = new LinkedHashMap<>();
    private static final List<String> BROKEN = new ArrayList<>();

    private UiFonts() {
    }

    public static Path folder() {
        Path p = FabricLoader.getInstance().getConfigDir().resolve("ryclient").resolve("fonts");
        try {
            Files.createDirectories(p);
        } catch (IOException ignored) {
        }
        return p;
    }

    /** Font name to file, your own fonts first. Rescanned by {@link #reload()}. */
    public static synchronized Map<String, Path> available() {
        if (available == null) {
            Map<String, Path> out = new LinkedHashMap<>();
            try (Stream<Path> files = Files.list(folder())) {
                files.filter(f -> {
                    String n = f.getFileName().toString().toLowerCase(Locale.ROOT);
                    return n.endsWith(".ttf") || n.endsWith(".otf") || n.endsWith(".ttc");
                }).sorted().forEach(f -> {
                    TtfFont font = TtfFont.load(f, null);
                    if (font != null) {
                        out.putIfAbsent(font.name, f);
                        LOADED.putIfAbsent(font.name, font);
                    }
                });
            } catch (IOException ignored) {
            }
            for (String[] s : SYSTEM) {
                for (int i = 1; i < s.length; i++) {
                    Path p = Path.of(s[i]);
                    if (Files.isRegularFile(p)) {
                        out.putIfAbsent(s[0], p);
                        break;
                    }
                }
            }
            available = out;
        }
        return available;
    }

    /** Names to show in the font picker. */
    public static List<String> names() {
        List<String> n = new ArrayList<>();
        n.add(MINECRAFT);
        n.addAll(available().keySet());
        return n;
    }

    public static synchronized void reload() {
        available = null;
        LOADED.clear();
        BROKEN.clear();
    }

    public static void openFolder() {
        String path = folder().toAbsolutePath().toString();
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        String[] cmd = os.contains("win") ? new String[]{"explorer", path} : os.contains("mac") ? new String[]{"open", path} : new String[]{"xdg-open", path};
        try {
            new ProcessBuilder(cmd).start();
        } catch (IOException ignored) {
        }
    }

    public static String selected() {
        MacroConfig c = RyClient.config();
        String s = c == null || c.visuals == null || c.visuals.uiFont == null ? AUTO : c.visuals.uiFont;
        if (AUTO.equals(s)) {
            return available().isEmpty() ? MINECRAFT : available().keySet().iterator().next();
        }
        return s;
    }

    public static float size() {
        MacroConfig c = RyClient.config();
        float s = c == null || c.visuals == null ? 9.0F : c.visuals.uiFontSize;
        return Math.max(6.0F, Math.min(14.0F, s));
    }

    /** The font RyClient's UI draws with, or null for the game's own font. */
    public static TtfFont current() {
        String name = selected();
        if (MINECRAFT.equals(name) || BROKEN.contains(name)) {
            return null;
        }
        TtfFont f = LOADED.get(name);
        if (f == null) {
            Path p = available().get(name);
            f = p == null ? null : TtfFont.load(p, name);
            if (f == null) {
                BROKEN.add(name);
                return null;
            }
            LOADED.put(name, f);
        }
        return f;
    }
}
