package com.hotel;

import com.hotel.domain.Guest;
import com.hotel.domain.Reservation;
import com.hotel.domain.ReservationStatus;
import com.hotel.factory.StandardRoomCreator;
import com.hotel.observer.ReservationEvent;
import com.hotel.observer.ReservationEventPublisher;
import com.hotel.pricing.PriceCalculator;
import com.hotel.pricing.RegularPricing;
import com.hotel.pricing.WeekendPricing;
import com.hotel.repository.JdbcExtraServiceRepository;
import com.hotel.repository.JdbcGuestRepository;
import com.hotel.repository.JdbcReservationRepository;
import com.hotel.repository.JdbcRoomRepository;
import com.hotel.service.BookingService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Connection;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Integration test: all patterns working together through BookingService. */
class BookingServiceTest {

    private Connection connection;
    private BookingService booking;
    private final List<ReservationEvent> events = new ArrayList<>();
    private long guestId;
    private long roomId;

    @BeforeEach
    void setUp() throws Exception {
        connection = TestDb.newConnection();
        JdbcGuestRepository guests = new JdbcGuestRepository(connection);
        JdbcRoomRepository rooms = new JdbcRoomRepository(connection);

        ReservationEventPublisher publisher = new ReservationEventPublisher();
        publisher.attach(events::add);

        booking = new BookingService(new JdbcReservationRepository(connection), guests, rooms,
                new JdbcExtraServiceRepository(connection), new PriceCalculator(new RegularPricing()), publisher);

        guestId = guests.create(new Guest("Ann", "ann@example.com", "1")).getId();
        roomId = rooms.create(new StandardRoomCreator().createRoom(101)).getId(); // 50.00 per night
    }

    @AfterEach
    void tearDown() throws Exception {
        connection.close();
    }

    @Test
    void bookingCalculatesThePriceFromStrategyAndServices() {
        // 3 nights * 50 + Breakfast 3 * 15 + Airport transfer 30 (seeded services 1 and 2)
        Reservation reservation = booking.book(guestId, roomId,
                LocalDate.of(2026, 11, 9), LocalDate.of(2026, 11, 12), List.of(1L, 2L));

        assertEquals(0, new BigDecimal("225.00").compareTo(reservation.getTotalPrice()));
        assertEquals(ReservationStatus.PENDING, reservation.getStatus());
        assertEquals(2, booking.get(reservation.getId()).getServices().size());
    }

    @Test
    void switchingTheStrategyAffectsNewBookings() {
        booking.setPricingStrategy(new WeekendPricing());

        // one Friday night: 50 * 1.20
        Reservation reservation = booking.book(guestId, roomId,
                LocalDate.of(2026, 11, 13), LocalDate.of(2026, 11, 14), List.of());

        assertEquals(0, new BigDecimal("60.00").compareTo(reservation.getTotalPrice()));
    }

    @Test
    void overlappingBookingsAreRejectedButAdjacentOnesAreAllowed() {
        booking.book(guestId, roomId, LocalDate.of(2026, 11, 10), LocalDate.of(2026, 11, 13), List.of());

        assertThrows(IllegalStateException.class, () ->
                booking.book(guestId, roomId, LocalDate.of(2026, 11, 12), LocalDate.of(2026, 11, 14), List.of()));

        Reservation adjacent = booking.book(guestId, roomId,
                LocalDate.of(2026, 11, 13), LocalDate.of(2026, 11, 15), List.of());
        assertEquals(ReservationStatus.PENDING, adjacent.getStatus());
    }

    @Test
    void cancellingFreesTheRoomAgain() {
        Reservation first = booking.book(guestId, roomId,
                LocalDate.of(2026, 11, 10), LocalDate.of(2026, 11, 13), List.of());

        booking.cancel(first.getId());

        Reservation second = booking.book(guestId, roomId,
                LocalDate.of(2026, 11, 10), LocalDate.of(2026, 11, 13), List.of());
        assertEquals(ReservationStatus.PENDING, second.getStatus());
    }

    @Test
    void lifeCycleIsPersistedAndEveryChangeNotifiesObservers() {
        Reservation reservation = booking.book(guestId, roomId,
                LocalDate.of(2026, 11, 10), LocalDate.of(2026, 11, 12), List.of());

        booking.confirm(reservation.getId());
        booking.checkIn(reservation.getId());
        booking.checkOut(reservation.getId());

        assertEquals(ReservationStatus.CHECKED_OUT, booking.get(reservation.getId()).getStatus());
        assertEquals(4, events.size()); // created + 3 transitions
        assertEquals(ReservationStatus.CHECKED_IN, events.get(3).from());
        assertEquals(ReservationStatus.CHECKED_OUT, events.get(3).to());
    }

    @Test
    void illegalTransitionLeavesStatusUnchangedAndNotifiesNobody() {
        Reservation reservation = booking.book(guestId, roomId,
                LocalDate.of(2026, 11, 10), LocalDate.of(2026, 11, 12), List.of());
        int eventsBefore = events.size();

        assertThrows(IllegalStateException.class, () -> booking.checkIn(reservation.getId()));

        assertEquals(ReservationStatus.PENDING, booking.get(reservation.getId()).getStatus());
        assertEquals(eventsBefore, events.size());
    }

    @Test
    void unknownGuestRoomOrServiceIsRejected() {
        LocalDate in = LocalDate.of(2026, 11, 10);
        LocalDate out = LocalDate.of(2026, 11, 12);

        assertThrows(IllegalArgumentException.class, () -> booking.book(999, roomId, in, out, List.of()));
        assertThrows(IllegalArgumentException.class, () -> booking.book(guestId, 999, in, out, List.of()));
        assertThrows(IllegalArgumentException.class, () -> booking.book(guestId, roomId, in, out, List.of(999L)));
        assertThrows(IllegalArgumentException.class, () -> booking.book(guestId, roomId, out, in, List.of()));
    }
}
