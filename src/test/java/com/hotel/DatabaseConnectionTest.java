package com.hotel;

import com.hotel.db.DatabaseConnection;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.sql.ResultSet;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pattern: Singleton. */
class DatabaseConnectionTest {

    @BeforeAll
    static void useInMemoryDatabase() {
        System.setProperty("hotel.db.url", "jdbc:sqlite::memory:");
    }

    @AfterAll
    static void cleanUp() {
        DatabaseConnection.closeInstance();
        System.clearProperty("hotel.db.url");
    }

    @Test
    void alwaysReturnsTheSameInstanceAndConnection() {
        DatabaseConnection first = DatabaseConnection.getInstance();
        DatabaseConnection second = DatabaseConnection.getInstance();

        assertSame(first, second);
        assertSame(first.getConnection(), second.getConnection());
    }

    @Test
    void createsTheSchemaOnFirstUse() throws Exception {
        try (Statement st = DatabaseConnection.getInstance().getConnection().createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM services")) {
            assertTrue(rs.next());
            assertTrue(rs.getInt(1) >= 3); // seed data from schema.sql
        }
    }

    @Test
    void closingTheSingletonAllowsANewOneToBeCreated() {
        DatabaseConnection before = DatabaseConnection.getInstance();
        DatabaseConnection.closeInstance();

        DatabaseConnection after = DatabaseConnection.getInstance();

        assertNotSame(before, after);
    }
}
