package com.ryclient.core;

import com.ryclient.fish.config.ModConfig;
import com.ryclient.fish.sound.SoundFx;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import org.lwjgl.sdl.SDLVideo;

/** What happens when a failsafe or an alert goes off: each one is its own setting (Failsafes page). */
public final class Alerts {
    private static long lastNotify;

    private Alerts() {
    }

    public static void fire(Minecraft mc, String title, String text) {
        ModConfig.Failsafe c = ModConfig.get().failsafe;
        if (c.sound) {
            for (int i = 0; i < 3; i++) {
                SoundFx.play(0.6F + i * 0.3F);
            }
        }
        if (c.flash) {
            try {
                SDLVideo.SDL_FlashWindow(mc.getWindow().handle(), 2);
            } catch (Throwable ignored) {
            }
        }
        if (c.tabIn) {
            // bring the game window up (Windows may only flash it if you're typing in another window)
            try {
                SDLVideo.SDL_RestoreWindow(mc.getWindow().handle());
                SDLVideo.SDL_RaiseWindow(mc.getWindow().handle());
            } catch (Throwable ignored) {
            }
        }
        if (c.notify) {
            notifyDesktop(title, text);
        }
    }

    /** A Windows notification (bottom right). Nothing on other systems. */
    private static void notifyDesktop(String title, String text) {
        long now = System.currentTimeMillis();
        if (now - lastNotify < 3000L || !System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win")) {
            return;
        }
        lastNotify = now;
        // the text goes in through environment variables, never into the script itself
        String script = "[Windows.UI.Notifications.ToastNotificationManager, Windows.UI.Notifications, ContentType = WindowsRuntime] > $null;"
            + "$x = [Windows.UI.Notifications.ToastNotificationManager]::GetTemplateContent([Windows.UI.Notifications.ToastTemplateType]::ToastText02);"
            + "$t = $x.GetElementsByTagName('text');"
            + "$t.Item(0).AppendChild($x.CreateTextNode($env:RY_TITLE)) > $null;"
            + "$t.Item(1).AppendChild($x.CreateTextNode($env:RY_TEXT)) > $null;"
            + "$n = [Windows.UI.Notifications.ToastNotification]::new($x);"
            + "[Windows.UI.Notifications.ToastNotificationManager]::CreateToastNotifier('{1AC14E77-02E7-4E5D-B744-2EB1AE5198B7}\\WindowsPowerShell\\v1.0\\powershell.exe').Show($n)";
        try {
            ProcessBuilder pb = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-WindowStyle", "Hidden", "-Command", script);
            pb.environment().put("RY_TITLE", title);
            pb.environment().put("RY_TEXT", text);
            pb.redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD);
            pb.start();
        } catch (Throwable e) {
            Log.log("alerts", "couldn't show a Windows notification: %s", e);
        }
    }
}
