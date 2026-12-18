package com.hotel.state;

import com.hotel.domain.Reservation;
import com.hotel.domain.ReservationStatus;

/** Pattern: State (Concrete State). Allowed: check in, cancel. */
public class ConfirmedState extends AbstractReservationState {

    @Override public ReservationStatus status() { return ReservationStatus.CONFIRMED; }

    @Override public void checkIn(Reservation reservation) { reservation.setState(new CheckedInState()); }

    @Override public void cancel(Reservation reservation) { reservation.setState(new CancelledState()); }
}
