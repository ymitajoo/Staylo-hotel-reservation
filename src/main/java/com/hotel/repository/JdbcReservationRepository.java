package com.hotel.repository;

import com.hotel.db.DataAccessException;
import com.hotel.domain.BillingType;
import com.hotel.domain.ExtraService;
import com.hotel.domain.Reservation;
import com.hotel.domain.ReservationBuilder;
import com.hotel.domain.ReservationStatus;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Pattern: Repository (JDBC implementation). A reservation spans two tables
 * (reservations + reservation_services), so create() runs in one transaction.
 * Rows are turned back into objects with ReservationBuilder.
 */
public class JdbcReservationRepository implements ReservationRepository {

    private static final String SELECT =
            "SELECT id, guest_id, room_id, check_in, check_out, status, total_price FROM reservations";

    private final Connection connection;

    public JdbcReservationRepository(Connection connection) {
        this.connection = connection;
    }

    @Override
    public Reservation create(Reservation reservation) {
        boolean previousAutoCommit = true;
        try {
            previousAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);

            String sql = "INSERT INTO reservations (guest_id, room_id, check_in, check_out, status, total_price) "
                    + "VALUES (?, ?, ?, ?, ?, ?)";
            try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setLong(1, reservation.getGuestId());
                ps.setLong(2, reservation.getRoomId());
                ps.setString(3, reservation.getCheckIn().toString());
                ps.setString(4, reservation.getCheckOut().toString());
                ps.setString(5, reservation.getStatus().name());
                ps.setBigDecimal(6, reservation.getTotalPrice());
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    keys.next();
                    reservation.setId(keys.getLong(1));
                }
            }

            try (PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO reservation_services (reservation_id, service_id) VALUES (?, ?)")) {
                for (ExtraService service : reservation.getServices()) {
                    ps.setLong(1, reservation.getId());
                    ps.setLong(2, service.id());
                    ps.addBatch();
                }
                ps.executeBatch();
            }

            connection.commit();
            return reservation;
        } catch (SQLException e) {
            rollbackQuietly();
            throw new DataAccessException("Could not create reservation", e);
        } finally {
            restoreAutoCommit(previousAutoCommit);
        }
    }

    @Override
    public Optional<Reservation> findById(Long id) {
        try (PreparedStatement ps = connection.prepareStatement(SELECT + " WHERE id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not read reservation " + id, e);
        }
    }

    @Override
    public List<Reservation> findAll() {
        List<Reservation> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(SELECT + " ORDER BY id");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.add(map(rs));
            }
            return result;
        } catch (SQLException e) {
            throw new DataAccessException("Could not list reservations", e);
        }
    }

    @Override
    public List<Reservation> findByGuestId(long guestId) {
        List<Reservation> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(SELECT + " WHERE guest_id = ? ORDER BY id")) {
            ps.setLong(1, guestId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(map(rs));
                }
            }
            return result;
        } catch (SQLException e) {
            throw new DataAccessException("Could not list reservations of guest " + guestId, e);
        }
    }

    @Override
    public boolean existsOverlap(long roomId, LocalDate checkIn, LocalDate checkOut) {
        String sql = "SELECT COUNT(*) FROM reservations "
                + "WHERE room_id = ? AND status <> 'CANCELLED' AND check_in < ? AND check_out > ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, roomId);
            ps.setString(2, checkOut.toString());
            ps.setString(3, checkIn.toString());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not check room availability", e);
        }
    }

    /** Only the status changes after creation (dates, room and price are fixed once booked). */
    @Override
    public void update(Reservation reservation) {
        try (PreparedStatement ps = connection.prepareStatement("UPDATE reservations SET status = ? WHERE id = ?")) {
            ps.setString(1, reservation.getStatus().name());
            ps.setLong(2, reservation.getId());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Could not update reservation " + reservation.getId(), e);
        }
    }

    @Override
    public boolean deleteById(Long id) {
        try (PreparedStatement ps = connection.prepareStatement("DELETE FROM reservations WHERE id = ?")) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0; // reservation_services rows go away via ON DELETE CASCADE
        } catch (SQLException e) {
            throw new DataAccessException("Could not delete reservation " + id, e);
        }
    }

    private Reservation map(ResultSet rs) throws SQLException {
        long id = rs.getLong("id");
        ReservationBuilder builder = new ReservationBuilder() // Pattern: Builder (client)
                .id(id)
                .guestId(rs.getLong("guest_id"))
                .roomId(rs.getLong("room_id"))
                .dates(LocalDate.parse(rs.getString("check_in")), LocalDate.parse(rs.getString("check_out")))
                .totalPrice(rs.getBigDecimal("total_price"))
                .status(ReservationStatus.valueOf(rs.getString("status")));
        loadServices(id).forEach(builder::addService);
        return builder.build();
    }

    private List<ExtraService> loadServices(long reservationId) throws SQLException {
        String sql = "SELECT s.id, s.name, s.price, s.billing FROM reservation_services rs "
                + "JOIN services s ON s.id = rs.service_id WHERE rs.reservation_id = ? ORDER BY s.id";
        List<ExtraService> services = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, reservationId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    services.add(new ExtraService(rs.getLong("id"), rs.getString("name"),
                            rs.getBigDecimal("price"), BillingType.valueOf(rs.getString("billing"))));
                }
            }
        }
        return services;
    }

    private void rollbackQuietly() {
        try {
            connection.rollback();
        } catch (SQLException ignored) {
            // the original exception is the one worth reporting
        }
    }

    private void restoreAutoCommit(boolean value) {
        try {
            connection.setAutoCommit(value);
        } catch (SQLException ignored) {
            // nothing sensible to do
        }
    }
}
