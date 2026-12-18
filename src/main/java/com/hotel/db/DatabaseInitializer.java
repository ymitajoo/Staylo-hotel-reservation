package com.hotel.db;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

/** Runs schema.sql (tables and seed data) on a connection. Safe to call repeatedly. */
public final class DatabaseInitializer {

    private DatabaseInitializer() { }

    public static void initialize(Connection connection) {
        String script = readSchema();
        try (Statement statement = connection.createStatement()) {
            for (String sql : script.split(";")) {
                String trimmed = sql.trim();
                if (!trimmed.isEmpty()) {
                    statement.execute(trimmed);
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not initialize the database schema", e);
        }
    }

    private static String readSchema() {
        try (InputStream in = DatabaseInitializer.class.getResourceAsStream("/schema.sql")) {
            if (in == null) {
                throw new DataAccessException("schema.sql not found on the classpath", null);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new DataAccessException("Could not read schema.sql", e);
        }
    }
}
