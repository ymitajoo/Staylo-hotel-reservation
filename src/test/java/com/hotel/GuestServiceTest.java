package com.hotel;

import com.hotel.domain.Guest;
import com.hotel.domain.Role;
import com.hotel.repository.JdbcGuestRepository;
import com.hotel.service.GuestService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Accounts: sign-up, sign-in, roles. Uses the real repository on an in-memory database. */
class GuestServiceTest {

    private Connection connection;
    private GuestService service;

    @BeforeEach
    void setUp() throws Exception {
        connection = TestDb.newConnection();
        service = new GuestService(new JdbcGuestRepository(connection));
    }

    @AfterEach
    void tearDown() throws Exception {
        connection.close();
    }

    @Test
    void registeredUserCanSignInAndPasswordIsNotStoredInPlainText() {
        Guest ann = service.register("Ann", "Ann@Example.com", "123", "secret123");

        assertEquals("ann@example.com", ann.getEmail());
        assertEquals(Role.USER, ann.getRole());
        assertNotEquals("secret123", ann.getPasswordHash());
        assertTrue(service.authenticate("ANN@example.com", "secret123").isPresent());
    }

    @Test
    void wrongPasswordOrUnknownEmailCannotSignIn() {
        service.register("Ann", "ann@example.com", "", "secret123");

        assertTrue(service.authenticate("ann@example.com", "wrong-pass").isEmpty());
        assertTrue(service.authenticate("nobody@example.com", "secret123").isEmpty());
    }

    @Test
    void duplicateEmailAndShortPasswordAreRejected() {
        service.register("Ann", "ann@example.com", "", "secret123");

        assertThrows(IllegalArgumentException.class, () -> service.register("Other", "ANN@example.com", "", "secret123"));
        assertThrows(IllegalArgumentException.class, () -> service.register("Bob", "bob@example.com", "", "123"));
    }

    @Test
    void ensureAdminCreatesOneAdministratorAndIsRepeatable() {
        service.ensureAdmin("admin@hotel.com", "admin123");
        service.ensureAdmin("admin@hotel.com", "admin123");

        assertEquals(1, service.list().size());
        assertEquals(Role.ADMIN, service.authenticate("admin@hotel.com", "admin123").orElseThrow().getRole());
    }
}
