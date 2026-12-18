package com.hotel;

import com.hotel.db.DataAccessException;
import com.hotel.domain.Guest;
import com.hotel.repository.GuestRepository;
import com.hotel.repository.JdbcGuestRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pattern: Repository. Full CRUD for the Guest entity. */
class GuestRepositoryTest {

    private Connection connection;
    private GuestRepository repository;

    @BeforeEach
    void setUp() throws Exception {
        connection = TestDb.newConnection();
        repository = new JdbcGuestRepository(connection);
    }

    @AfterEach
    void tearDown() throws Exception {
        connection.close();
    }

    @Test
    void createAssignsAnId() {
        Guest guest = repository.create(new Guest("Ann", "ann@example.com", "123"));

        assertNotNull(guest.getId());
    }

    @Test
    void readByIdAndByEmail() {
        Guest created = repository.create(new Guest("Ann", "ann@example.com", "123"));

        assertEquals("Ann", repository.findById(created.getId()).orElseThrow().getName());
        assertEquals(created.getId(), repository.findByEmail("ann@example.com").orElseThrow().getId());
        assertTrue(repository.findById(999L).isEmpty());
        assertEquals(1, repository.findAll().size());
    }

    @Test
    void updateChangesStoredValues() {
        Guest guest = repository.create(new Guest("Ann", "ann@example.com", "123"));

        guest.setName("Anna");
        guest.setPhone("555");
        repository.update(guest);

        Guest reloaded = repository.findById(guest.getId()).orElseThrow();
        assertEquals("Anna", reloaded.getName());
        assertEquals("555", reloaded.getPhone());
    }

    @Test
    void deleteRemovesTheRow() {
        Guest guest = repository.create(new Guest("Ann", "ann@example.com", "123"));

        assertTrue(repository.deleteById(guest.getId()));
        assertFalse(repository.deleteById(guest.getId()));
        assertTrue(repository.findAll().isEmpty());
    }

    @Test
    void duplicateEmailIsRejectedByTheDatabase() {
        repository.create(new Guest("Ann", "ann@example.com", "123"));

        assertThrows(DataAccessException.class,
                () -> repository.create(new Guest("Other", "ann@example.com", "999")));
    }
}
