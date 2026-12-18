package com.hotel.repository;

import com.hotel.db.DataAccessException;
import com.hotel.domain.Room;
import com.hotel.domain.RoomType;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Pattern: Repository (JDBC implementation). Rooms and their room_types rows. */
public class JdbcRoomRepository implements RoomRepository {

    private static final String SELECT =
            "SELECT r.id, r.number, t.name AS type_name, t.base_price, t.capacity "
                    + "FROM rooms r JOIN room_types t ON t.id = r.room_type_id";

    private final Connection connection;

    public JdbcRoomRepository(Connection connection) {
        this.connection = connection;
    }

    @Override
    public Room create(Room room) {
        try {
            long typeId = findOrCreateTypeId(room.getType());
            try (PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO rooms (number, room_type_id) VALUES (?, ?)", Statement.RETURN_GENERATED_KEYS)) {
                ps.setInt(1, room.getNumber());
                ps.setLong(2, typeId);
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        room.setId(keys.getLong(1));
                    }
                }
            }
            return room;
        } catch (SQLException e) {
            throw new DataAccessException("Could not create room " + room.getNumber(), e);
        }
    }

    @Override
    public Optional<Room> findById(Long id) {
        try (PreparedStatement ps = connection.prepareStatement(SELECT + " WHERE r.id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not read room " + id, e);
        }
    }

    @Override
    public List<Room> findAll() {
        List<Room> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(SELECT + " ORDER BY r.number");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.add(map(rs));
            }
            return result;
        } catch (SQLException e) {
            throw new DataAccessException("Could not list rooms", e);
        }
    }

    @Override
    public List<Room> findAvailable(LocalDate checkIn, LocalDate checkOut) {
        String sql = SELECT + " WHERE r.id NOT IN ("
                + "SELECT room_id FROM reservations "
                + "WHERE status <> 'CANCELLED' AND check_in < ? AND check_out > ?) "
                + "ORDER BY r.number";
        List<Room> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, checkOut.toString());
            ps.setString(2, checkIn.toString());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(map(rs));
                }
            }
            return result;
        } catch (SQLException e) {
            throw new DataAccessException("Could not search available rooms", e);
        }
    }

    @Override
    public void update(Room room) {
        try {
            long typeId = findOrCreateTypeId(room.getType());
            try (PreparedStatement ps = connection.prepareStatement(
                    "UPDATE rooms SET number = ?, room_type_id = ? WHERE id = ?")) {
                ps.setInt(1, room.getNumber());
                ps.setLong(2, typeId);
                ps.setLong(3, room.getId());
                ps.executeUpdate();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not update room " + room.getId(), e);
        }
    }

    @Override
    public boolean deleteById(Long id) {
        try (PreparedStatement ps = connection.prepareStatement("DELETE FROM rooms WHERE id = ?")) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("Could not delete room " + id, e);
        }
    }

    /** room_types is filled on demand from the type produced by the Factory Method. */
    private long findOrCreateTypeId(RoomType type) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("SELECT id FROM room_types WHERE name = ?")) {
            ps.setString(1, type.name());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getLong(1);
                }
            }
        }
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO room_types (name, base_price, capacity) VALUES (?, ?, ?)",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, type.name());
            ps.setBigDecimal(2, type.basePrice());
            ps.setInt(3, type.capacity());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    private Room map(ResultSet rs) throws SQLException {
        RoomType type = new RoomType(rs.getString("type_name"), rs.getBigDecimal("base_price"), rs.getInt("capacity"));
        return new Room(rs.getLong("id"), rs.getInt("number"), type);
    }
}
