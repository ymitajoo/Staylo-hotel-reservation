package com.hotel.observer;

/**
 * Pattern: Observer (Observer interface).
 *
 * Problem: when a reservation changes, several independent things must happen
 * (email the guest, write an audit log, ...). BookingService must not know about any of them.
 */
@FunctionalInterface
public interface ReservationObserver {

    void onReservationChanged(ReservationEvent event);
}
