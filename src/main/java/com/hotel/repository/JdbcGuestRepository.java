package com.hotel.repository;

import com.hotel.db.DataAccessException;
import com.hotel.domain.Guest;
import com.hotel.domain.Role;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Pattern: Repository (JDBC implementation). All guest/account SQL lives here and only here. */
public class JdbcGuestRepository implements GuestRepository {

    private static final String SELECT = "SELECT id, name, email, phone, password_hash, role FROM guests";

    private final Connection connection;

    public JdbcGuestRepository(Connection connection) {
        this.connection = connection;
    }

    @Override
    public Guest create(Guest g) {
        String sql = "INSERT INTO guests (name, email, phone, password_hash, role) VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bind(ps, g);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) g.setId(keys.getLong(1));
            }
            return g;
        } catch (SQLException e) {
            throw new DataAccessException("Could not create guest", e);
        }
    }

    @Override
    public void update(Guest g) {
        String sql = "UPDATE guests SET name = ?, email = ?, phone = ?, password_hash = ?, role = ? WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            bind(ps, g);
            ps.setLong(6, g.getId());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Could not update guest " + g.getId(), e);
        }
    }

    @Override
    public Optional<Guest> findById(Long id) {
        return queryOne("id = ?", id);
    }

    @Override
    public Optional<Guest> findByEmail(String email) {
        return queryOne("email = ?", email);
    }

    @Override
    public List<Guest> findAll() {
        List<Guest> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(SELECT + " ORDER BY id");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) result.add(map(rs));
            return result;
        } catch (SQLException e) {
            throw new DataAccessException("Could not list guests", e);
        }
    }

    @Override
    public boolean deleteById(Long id) {
        try (PreparedStatement ps = connection.prepareStatement("DELETE FROM guests WHERE id = ?")) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("Could not delete guest " + id, e);
        }
    }

    private Optional<Guest> queryOne(String where, Object value) {
        try (PreparedStatement ps = connection.prepareStatement(SELECT + " WHERE " + where)) {
            ps.setObject(1, value);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not read guest", e);
        }
    }

    private void bind(PreparedStatement ps, Guest g) throws SQLException {
        ps.setString(1, g.getName());
        ps.setString(2, g.getEmail());
        ps.setString(3, g.getPhone());
        ps.setString(4, g.getPasswordHash());
        ps.setString(5, g.getRole().name());
    }

    private Guest map(ResultSet rs) throws SQLException {
        Guest g = new Guest(rs.getLong("id"), rs.getString("name"), rs.getString("email"), rs.getString("phone"));
        g.setPasswordHash(rs.getString("password_hash"));
        g.setRole(Role.valueOf(rs.getString("role")));
        return g;
    }
}
