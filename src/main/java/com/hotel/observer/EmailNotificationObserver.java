package com.hotel.observer;

import com.hotel.repository.GuestRepository;

import java.util.function.Consumer;

/**
 * Pattern: Observer (Concrete Observer). "Sends" an email to the guest.
 * The output is a Consumer so tests can capture it (and a real mail sender could replace it).
 */
public class EmailNotificationObserver implements ReservationObserver {

    private final GuestRepository guests;
    private final Consumer<String> output;

    public EmailNotificationObserver(GuestRepository guests, Consumer<String> output) {
        this.guests = guests;
        this.output = output;
    }

    @Override
    public void onReservationChanged(ReservationEvent event) {
        guests.findById(event.reservation().getGuestId()).ifPresent(guest ->
                output.accept(String.format("[EMAIL to %s] Reservation #%s is now %s",
                        guest.getEmail(), event.reservation().getId(), event.to())));
    }
}
