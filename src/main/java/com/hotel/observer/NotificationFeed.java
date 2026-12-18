package com.hotel.observer;

import java.time.LocalTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Keeps the latest notification lines produced by the observers so the web UI can show them.
 * Observers write to it through a plain Consumer, so they stay independent of the UI.
 */
public class NotificationFeed {

    private final Deque<String> lines = new ArrayDeque<>();
    private final int capacity;

    public NotificationFeed() {
        this(50);
    }

    public NotificationFeed(int capacity) {
        this.capacity = capacity;
    }

    public synchronized void add(String line) {
        lines.addFirst(LocalTime.now().withNano(0) + "  " + line);
        while (lines.size() > capacity) {
            lines.removeLast();
        }
    }

    /** Newest first. */
    public synchronized List<String> latest(int count) {
        List<String> result = new ArrayList<>();
        for (String line : lines) {
            if (result.size() >= count) {
                break;
            }
            result.add(line);
        }
        return result;
    }
}
