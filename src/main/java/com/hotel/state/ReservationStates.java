package com.hotel.state;

import com.hotel.domain.ReservationStatus;

/** Maps the persisted status (a database column) back to a State object. */
public final class ReservationStates {

    private ReservationStates() { }

    public static ReservationState of(ReservationStatus status) {
        return switch (status) {
            case PENDING -> new PendingState();
            case CONFIRMED -> new ConfirmedState();
            case CHECKED_IN -> new CheckedInState();
            case CHECKED_OUT -> new CheckedOutState();
            case CANCELLED -> new CancelledState();
        };
    }
}
