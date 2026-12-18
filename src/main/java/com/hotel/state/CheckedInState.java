package com.hotel.state;

import com.hotel.domain.Reservation;
import com.hotel.domain.ReservationStatus;

/** Pattern: State (Concrete State). Allowed: check out. */
public class CheckedInState extends AbstractReservationState {

    @Override public ReservationStatus status() { return ReservationStatus.CHECKED_IN; }

    @Override public void checkOut(Reservation reservation) { reservation.setState(new CheckedOutState()); }
}
