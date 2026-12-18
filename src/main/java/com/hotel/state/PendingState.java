package com.hotel.state;

import com.hotel.domain.Reservation;
import com.hotel.domain.ReservationStatus;

/** Pattern: State (Concrete State). Allowed: confirm, cancel. */
public class PendingState extends AbstractReservationState {

    @Override public ReservationStatus status() { return ReservationStatus.PENDING; }

    @Override public void confirm(Reservation reservation) { reservation.setState(new ConfirmedState()); }

    @Override public void cancel(Reservation reservation) { reservation.setState(new CancelledState()); }
}
