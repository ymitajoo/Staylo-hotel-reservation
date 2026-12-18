package com.hotel.repository;

import com.hotel.db.DataAccessException;
import com.hotel.domain.BillingType;
import com.hotel.domain.ExtraService;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Pattern: Repository (JDBC implementation). Catalogue of extra services. */
public class JdbcExtraServiceRepository implements ExtraServiceRepository {

    private static final String SELECT = "SELECT id, name, price, billing FROM services";

    private final Connection connection;

    public JdbcExtraServiceRepository(Connection connection) {
        this.connection = connection;
    }

    @Override
    public ExtraService create(ExtraService service) {
        String sql = "INSERT INTO services (name, price, billing) VALUES (?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, service.name());
            ps.setBigDecimal(2, service.price());
            ps.setString(3, service.billing().name());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return new ExtraService(keys.getLong(1), service.name(), service.price(), service.billing());
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not create service", e);
        }
    }

    @Override
    public Optional<ExtraService> findById(Long id) {
        try (PreparedStatement ps = connection.prepareStatement(SELECT + " WHERE id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not read service " + id, e);
        }
    }

    @Override
    public List<ExtraService> findAll() {
        List<ExtraService> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(SELECT + " ORDER BY id");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.add(map(rs));
            }
            return result;
        } catch (SQLException e) {
            throw new DataAccessException("Could not list services", e);
        }
    }

    @Override
    public void update(ExtraService service) {
        String sql = "UPDATE services SET name = ?, price = ?, billing = ? WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, service.name());
            ps.setBigDecimal(2, service.price());
            ps.setString(3, service.billing().name());
            ps.setLong(4, service.id());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Could not update service " + service.id(), e);
        }
    }

    @Override
    public boolean deleteById(Long id) {
        try (PreparedStatement ps = connection.prepareStatement("DELETE FROM services WHERE id = ?")) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("Could not delete service " + id, e);
        }
    }

    private ExtraService map(ResultSet rs) throws SQLException {
        return new ExtraService(rs.getLong("id"), rs.getString("name"), rs.getBigDecimal("price"),
                BillingType.valueOf(rs.getString("billing")));
    }
}
