package com.hotel;

import com.hotel.domain.BillingType;
import com.hotel.domain.ExtraService;
import com.hotel.domain.Reservation;
import com.hotel.domain.ReservationBuilder;
import com.hotel.domain.ReservationStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Pattern: Builder. */
class ReservationBuilderTest {

    private static final LocalDate IN = LocalDate.of(2026, 12, 1);
    private static final LocalDate OUT = LocalDate.of(2026, 12, 4);

    @Test
    void buildsAReservationWithDefaultsAndOptionalParts() {
        ExtraService spa = new ExtraService(3L, "SPA", new BigDecimal("60"), BillingType.PER_STAY);

        Reservation reservation = new ReservationBuilder()
                .guestId(7).roomId(9).dates(IN, OUT)
                .addService(spa)
                .totalPrice(new BigDecimal("210"))
                .build();

        assertEquals(7, reservation.getGuestId());
        assertEquals(9, reservation.getRoomId());
        assertEquals(3, reservation.getNights());
        assertEquals(ReservationStatus.PENDING, reservation.getStatus());
        assertEquals(1, reservation.getServices().size());
    }

    @Test
    void refusesToBuildAnIncompleteReservation() {
        assertThrows(IllegalStateException.class, () -> new ReservationBuilder().roomId(1).dates(IN, OUT).build());
        assertThrows(IllegalStateException.class, () -> new ReservationBuilder().guestId(1).dates(IN, OUT).build());
        assertThrows(IllegalStateException.class, () -> new ReservationBuilder().guestId(1).roomId(1).build());
    }

    @Test
    void refusesCheckOutThatIsNotAfterCheckIn() {
        assertThrows(IllegalStateException.class,
                () -> new ReservationBuilder().guestId(1).roomId(1).dates(OUT, IN).build());
        assertThrows(IllegalStateException.class,
                () -> new ReservationBuilder().guestId(1).roomId(1).dates(IN, IN).build());
    }
}
