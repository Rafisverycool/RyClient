package com.ryclient.core;

import com.ryclient.RyClient;
import com.ryclient.bazaar.flipper.BazaarFlipper;
import com.ryclient.recorder.Recorder;

public final class HandsOff {
    private HandsOff() {
    }

    public static boolean active() {
        MacroConfig var0 = RyClient.config();
        return var0 != null && var0.handsOff && RyClient.macro() != null && RyClient.anyRunning() && !Guard.paused();
    }

    public static boolean macroRunning() {
        return RyClient.macro() != null && (RyClient.anyRunning() || Recorder.playing() || BazaarFlipper.running());
    }
}
