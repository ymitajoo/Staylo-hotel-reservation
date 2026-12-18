package com.hotel;

import com.hotel.domain.Reservation;
import com.hotel.domain.ReservationBuilder;
import com.hotel.domain.ReservationStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Pattern: State. */
class ReservationStateTest {

    private Reservation newReservation() {
        return new ReservationBuilder()
                .guestId(1).roomId(1)
                .dates(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 3))
                .totalPrice(new BigDecimal("100"))
                .build();
    }

    @Test
    void happyPathGoesPendingConfirmedCheckedInCheckedOut() {
        Reservation reservation = newReservation();
        assertEquals(ReservationStatus.PENDING, reservation.getStatus());

        reservation.confirm();
        assertEquals(ReservationStatus.CONFIRMED, reservation.getStatus());

        reservation.checkIn();
        assertEquals(ReservationStatus.CHECKED_IN, reservation.getStatus());

        reservation.checkOut();
        assertEquals(ReservationStatus.CHECKED_OUT, reservation.getStatus());
    }

    @Test
    void pendingAndConfirmedReservationsCanBeCancelled() {
        Reservation pending = newReservation();
        pending.cancel();
        assertEquals(ReservationStatus.CANCELLED, pending.getStatus());

        Reservation confirmed = newReservation();
        confirmed.confirm();
        confirmed.cancel();
        assertEquals(ReservationStatus.CANCELLED, confirmed.getStatus());
    }

    @Test
    void illegalTransitionsAreRejected() {
        Reservation pending = newReservation();
        assertThrows(IllegalStateException.class, pending::checkIn);
        assertThrows(IllegalStateException.class, pending::checkOut);

        Reservation checkedIn = newReservation();
        checkedIn.confirm();
        checkedIn.checkIn();
        assertThrows(IllegalStateException.class, checkedIn::cancel);

        Reservation cancelled = newReservation();
        cancelled.cancel();
        assertThrows(IllegalStateException.class, cancelled::confirm);
    }

    @Test
    void reservationRebuiltFromAStatusStartsInTheMatchingState() {
        Reservation reservation = new ReservationBuilder()
                .guestId(1).roomId(1)
                .dates(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 3))
                .status(ReservationStatus.CHECKED_IN)
                .build();

        reservation.checkOut();

        assertEquals(ReservationStatus.CHECKED_OUT, reservation.getStatus());
    }
}
