package com.hotel;

import com.hotel.observer.NotificationFeed;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NotificationFeedTest {

    @Test
    void returnsNewestFirstAndKeepsOnlyTheLatestLines() {
        NotificationFeed feed = new NotificationFeed(2);

        feed.add("first");
        feed.add("second");
        feed.add("third");

        List<String> latest = feed.latest(10);
        assertEquals(2, latest.size());
        assertTrue(latest.get(0).endsWith("third"));
        assertTrue(latest.get(1).endsWith("second"));
    }

    @Test
    void latestRespectsTheRequestedCount() {
        NotificationFeed feed = new NotificationFeed();
        feed.add("a");
        feed.add("b");

        assertEquals(1, feed.latest(1).size());
    }
}
