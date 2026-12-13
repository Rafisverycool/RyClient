package com.ryclient.fish.safety;

public record PauseCause(String reason, boolean autoResume) {
    public static PauseCause manual(String var0) {
        return new PauseCause(var0, false);
    }

    public static PauseCause temporary(String var0) {
        return new PauseCause(var0, true);
    }
}
