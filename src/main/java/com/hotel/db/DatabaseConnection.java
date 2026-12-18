package com.hotel.db;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * Pattern: Singleton.
 *
 * Why a Singleton is justified here:
 *  - SQLite allows only one writer at a time, so several connections give no speed-up
 *    and only cause "database is locked" errors.
 *  - An in-memory SQLite database exists only as long as its single connection does.
 *  - The application is a single-user console program, so one shared connection is enough.
 *
 * Comparison with a connection pool (HikariCP, ...): a pool wins with PostgreSQL/MySQL and
 * many concurrent users, because requests run in parallel on different connections and a
 * broken connection is replaced automatically. For this app a pool would add a dependency
 * and configuration without any benefit.
 *
 * To avoid hidden global state, only the composition root (Main) calls getInstance();
 * repositories receive the Connection through their constructor (Dependency Inversion),
 * and tests create their own in-memory connections instead of using this class.
 */
public final class DatabaseConnection {

    private static final String DEFAULT_URL = "jdbc:sqlite:hotel.db";

    private static DatabaseConnection instance; // Pattern: Singleton (the one instance)

    private final Connection connection;

    private DatabaseConnection(String url) {
        try {
            this.connection = DriverManager.getConnection(url);
            DatabaseInitializer.initialize(connection);
        } catch (SQLException e) {
            throw new DataAccessException("Could not connect to " + url, e);
        }
    }

    /** Pattern: Singleton (global access point). Thread-safe, lazily created. */
    public static synchronized DatabaseConnection getInstance() {
        if (instance == null) {
            instance = new DatabaseConnection(System.getProperty("hotel.db.url", DEFAULT_URL));
        }
        return instance;
    }

    public Connection getConnection() { return connection; }

    public static synchronized void closeInstance() {
        if (instance != null) {
            try {
                instance.connection.close();
            } catch (SQLException ignored) {
                // closing on shutdown: nothing useful to do
            } finally {
                instance = null;
            }
        }
    }
}
