package com.hotel;

import com.hotel.domain.Guest;
import com.hotel.domain.Reservation;
import com.hotel.domain.ReservationBuilder;
import com.hotel.domain.ReservationStatus;
import com.hotel.domain.Room;
import com.hotel.factory.StandardRoomCreator;
import com.hotel.factory.SuiteRoomCreator;
import com.hotel.repository.JdbcExtraServiceRepository;
import com.hotel.repository.JdbcGuestRepository;
import com.hotel.repository.JdbcReservationRepository;
import com.hotel.repository.JdbcRoomRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Connection;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pattern: Repository (rooms and reservations, including the many-to-many services table). */
class ReservationRepositoryTest {

    private Connection connection;
    private JdbcRoomRepository rooms;
    private JdbcReservationRepository reservations;
    private JdbcExtraServiceRepository extras;
    private long guestId;
    private long roomId;

    @BeforeEach
    void setUp() throws Exception {
        connection = TestDb.newConnection();
        rooms = new JdbcRoomRepository(connection);
        reservations = new JdbcReservationRepository(connection);
        extras = new JdbcExtraServiceRepository(connection);
        guestId = new JdbcGuestRepository(connection).create(new Guest("Ann", "ann@example.com", "1")).getId();
        roomId = rooms.create(new StandardRoomCreator().createRoom(101)).getId();
    }

    @AfterEach
    void tearDown() throws Exception {
        connection.close();
    }

    private Reservation reservation(LocalDate in, LocalDate out) {
        return new ReservationBuilder().guestId(guestId).roomId(roomId).dates(in, out)
                .totalPrice(new BigDecimal("150.00")).build();
    }

    @Test
    void roomCrudKeepsRoomTypesNormalised() {
        Room suite = rooms.create(new SuiteRoomCreator().createRoom(301));
        rooms.create(new SuiteRoomCreator().createRoom(302));

        Room loaded = rooms.findById(suite.getId()).orElseThrow();
        assertEquals("SUITE", loaded.getType().name());
        assertEquals(3, rooms.findAll().size());

        loaded.setNumber(399);
        rooms.update(loaded);
        assertEquals(399, rooms.findById(suite.getId()).orElseThrow().getNumber());

        assertTrue(rooms.deleteById(suite.getId()));
        assertTrue(rooms.findById(suite.getId()).isEmpty());
    }

    @Test
    void createStoresReservationTogetherWithItsServices() {
        Reservation created = new ReservationBuilder().guestId(guestId).roomId(roomId)
                .dates(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 4))
                .services(extras.findAll())
                .totalPrice(new BigDecimal("300.00")).build();

        reservations.create(created);

        assertNotNull(created.getId());
        Reservation loaded = reservations.findById(created.getId()).orElseThrow();
        assertEquals(3, loaded.getServices().size());
        assertEquals(ReservationStatus.PENDING, loaded.getStatus());
        assertEquals(LocalDate.of(2026, 12, 1), loaded.getCheckIn());
        assertEquals(1, reservations.findByGuestId(guestId).size());
    }

    @Test
    void updatePersistsTheNewStatus() {
        Reservation created = reservations.create(reservation(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 3)));

        created.confirm();
        reservations.update(created);

        assertEquals(ReservationStatus.CONFIRMED, reservations.findById(created.getId()).orElseThrow().getStatus());
    }

    @Test
    void deleteRemovesTheReservationAndItsServiceLinks() throws Exception {
        Reservation created = new ReservationBuilder().guestId(guestId).roomId(roomId)
                .dates(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 3))
                .services(extras.findAll()).build();
        reservations.create(created);

        assertTrue(reservations.deleteById(created.getId()));

        assertTrue(reservations.findById(created.getId()).isEmpty());
        try (var st = connection.createStatement(); var rs = st.executeQuery("SELECT COUNT(*) FROM reservation_services")) {
            rs.next();
            assertEquals(0, rs.getInt(1));
        }
    }

    @Test
    void overlapDetectionIgnoresAdjacentAndCancelledReservations() {
        Reservation existing = reservations.create(reservation(LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 13)));

        assertTrue(reservations.existsOverlap(roomId, LocalDate.of(2026, 12, 12), LocalDate.of(2026, 12, 15)));
        assertTrue(reservations.existsOverlap(roomId, LocalDate.of(2026, 12, 8), LocalDate.of(2026, 12, 11)));
        assertFalse(reservations.existsOverlap(roomId, LocalDate.of(2026, 12, 13), LocalDate.of(2026, 12, 15)));
        assertFalse(reservations.existsOverlap(roomId, LocalDate.of(2026, 12, 7), LocalDate.of(2026, 12, 10)));

        existing.cancel();
        reservations.update(existing);
        assertFalse(reservations.existsOverlap(roomId, LocalDate.of(2026, 12, 12), LocalDate.of(2026, 12, 15)));
    }

    @Test
    void findAvailableExcludesBookedRooms() {
        Room other = rooms.create(new StandardRoomCreator().createRoom(102));
        reservations.create(reservation(LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 13)));

        var available = rooms.findAvailable(LocalDate.of(2026, 12, 11), LocalDate.of(2026, 12, 12));

        assertEquals(1, available.size());
        assertEquals(other.getId(), available.get(0).getId());
    }
}
