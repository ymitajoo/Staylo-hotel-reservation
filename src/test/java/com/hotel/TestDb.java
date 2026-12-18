package com.hotel;

import com.hotel.db.DatabaseInitializer;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/** Gives every test its own fresh in-memory database, so tests never share state. */
public final class TestDb {

    private TestDb() { }

    public static Connection newConnection() throws SQLException {
        Connection connection = DriverManager.getConnection("jdbc:sqlite::memory:");
        DatabaseInitializer.initialize(connection);
        return connection;
    }
}
