package com.ryclient.misc;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Once per game start (when you first join a world): reads mod_version on GitHub's main branch and, when it's newer
 * than this build, shows a small notice top-centre for 10 seconds. Fails silently (offline, rate limit, private repo).
 */
public final class UpdateCheck {
    private static final String API = "https://raw.githubusercontent.com/Rafisverycool/RyClient/main/gradle.properties";
    private static final long SHOW_MS = 10_000L;

    private static boolean asked;
    private static volatile String newer;
    private static long shownAt;

    private UpdateCheck() {
    }

    private static String current() {
        return FabricLoader.getInstance().getModContainer("ryclient")
            .map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("0");
    }

    /** Every tick: start the check the first time there's a player. */
    public static void tick(Minecraft mc) {
        if (asked || mc.player == null) {
            return;
        }
        asked = true;
        String mine = current();
        HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build()
            .sendAsync(HttpRequest.newBuilder(URI.create(API)).timeout(Duration.ofSeconds(10))
                .header("User-Agent", "RyClient-update-check").build(),
                HttpResponse.BodyHandlers.ofString())
            .thenAccept(r -> {
                if (r.statusCode() != 200) {
                    return;
                }
                Matcher m = Pattern.compile("(?m)^mod_version\\s*=\\s*(\\S+)").matcher(r.body());
                if (m.find() && compare(m.group(1), mine) > 0) {
                    newer = m.group(1).replaceFirst("^[vV]", "");
                }
            })
            .exceptionally(t -> null);
    }

    /** Numeric compare of "1.2.3" style versions (a leading v and any -suffix ignored). */
    static int compare(String a, String b) {
        String[] x = a.replaceFirst("^[vV]", "").split("[-+]")[0].split("\\.");
        String[] y = b.replaceFirst("^[vV]", "").split("[-+]")[0].split("\\.");
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int p = i < x.length ? num(x[i]) : 0;
            int q = i < y.length ? num(y[i]) : 0;
            if (p != q) {
                return Integer.compare(p, q);
            }
        }
        return 0;
    }

    private static int num(String s) {
        try {
            return Integer.parseInt(s.replaceAll("\\D", ""));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** HUD: the notice, fading out over its last second. */
    public static void draw(GuiGraphicsExtractor g, Minecraft mc) {
        if (newer == null) {
            return;
        }
        long now = System.currentTimeMillis();
        if (shownAt == 0L) {
            shownAt = now;
        }
        long age = now - shownAt;
        if (age > SHOW_MS) {
            return;
        }
        float fade = Math.min(1.0F, (SHOW_MS - age) / 1000.0F);
        int a = (int) (fade * 255) << 24;
        String l1 = "RyClient update available: " + newer;
        String l2 = "You have " + current() + ". Get it on GitHub (Rafisverycool/RyClient).";
        int w = Math.max(mc.font.width(l1), mc.font.width(l2)) + 16;
        int x = (g.guiWidth() - w) / 2;
        int y = 8;
        g.fill(x, y, x + w, y + 28, ((int) (fade * 0xD0) << 24) | 0x16161C);
        g.fill(x, y, x + 3, y + 28, a | 0x6EE07A);
        g.text(mc.font, l1, x + 9, y + 5, a | 0x6EE07A, false);
        g.text(mc.font, l2, x + 9, y + 16, a | 0xC8C8D0, false);
    }
}
