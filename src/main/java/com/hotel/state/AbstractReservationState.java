package com.hotel.state;

import com.hotel.domain.Reservation;

/**
 * Pattern: State (shared base). Every transition is illegal by default;
 * concrete states override only the transitions they allow.
 */
public abstract class AbstractReservationState implements ReservationState {

    @Override public void confirm(Reservation reservation)  { reject("confirm"); }
    @Override public void checkIn(Reservation reservation)  { reject("check in"); }
    @Override public void checkOut(Reservation reservation) { reject("check out"); }
    @Override public void cancel(Reservation reservation)   { reject("cancel"); }

    private void reject(String action) {
        throw new IllegalStateException("Cannot " + action + " a reservation that is " + status());
    }
}
