package com.hotel.state;

import com.hotel.domain.ReservationStatus;

/** Pattern: State (Concrete State). Final state: nothing is allowed. */
public class CancelledState extends AbstractReservationState {

    @Override public ReservationStatus status() { return ReservationStatus.CANCELLED; }
}
