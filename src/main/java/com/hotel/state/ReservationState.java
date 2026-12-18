package com.hotel.state;

import com.hotel.domain.Reservation;
import com.hotel.domain.ReservationStatus;

/**
 * Pattern: State (State interface).
 *
 * Problem: a reservation moves through PENDING -> CONFIRMED -> CHECKED_IN -> CHECKED_OUT
 * (or CANCELLED) and each status allows different actions. Instead of switch/if chains on a
 * status field, every status is its own class that knows which transitions are legal.
 */
public interface ReservationState {

    ReservationStatus status();

    void confirm(Reservation reservation);

    void checkIn(Reservation reservation);

    void checkOut(Reservation reservation);

    void cancel(Reservation reservation);
}
