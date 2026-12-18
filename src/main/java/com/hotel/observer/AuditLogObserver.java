package com.hotel.observer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

/** Pattern: Observer (Concrete Observer). Records every status change. */
public class AuditLogObserver implements ReservationObserver {

    private final List<String> entries = new ArrayList<>();
    private final Consumer<String> output;

    public AuditLogObserver(Consumer<String> output) {
        this.output = output;
    }

    @Override
    public void onReservationChanged(ReservationEvent event) {
        String line = String.format("[AUDIT] Reservation #%s: %s -> %s",
                event.reservation().getId(), event.from() == null ? "NEW" : event.from(), event.to());
        entries.add(line);
        output.accept(line);
    }

    public List<String> getEntries() { return Collections.unmodifiableList(entries); }
}
