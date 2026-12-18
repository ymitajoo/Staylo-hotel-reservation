package com.hotel.observer;

import com.hotel.domain.Reservation;
import com.hotel.domain.ReservationStatus;

/** Data sent to observers. "from" is null when the reservation has just been created. */
public record ReservationEvent(Reservation reservation, ReservationStatus from, ReservationStatus to) {
}
