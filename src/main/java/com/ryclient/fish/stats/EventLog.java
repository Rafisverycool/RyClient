package com.ryclient.fish.stats;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public final class EventLog {
    private static final int CAPACITY = 20;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");
    private final List<EventLog.Entry> entries = new ArrayList<>();

    public void add(String var1) {
        this.entries.add(new EventLog.Entry(LocalTime.now().format(TIME), var1));
        if (this.entries.size() > 20) {
            this.entries.removeFirst();
        }
    }

    public List<EventLog.Entry> latest(int var1) {
        return List.copyOf(this.entries.subList(Math.max(0, this.entries.size() - var1), this.entries.size()));
    }

    public record Entry(String time, String text) {
    }
}
