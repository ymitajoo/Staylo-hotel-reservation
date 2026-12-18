package com.hotel;

import com.hotel.security.PasswordHasher;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordHasherTest {

    @Test
    void correctPasswordMatchesAndWrongOneDoesNot() {
        String hash = PasswordHasher.hash("secret123");

        assertTrue(PasswordHasher.matches("secret123", hash));
        assertFalse(PasswordHasher.matches("Secret123", hash));
    }

    @Test
    void samePasswordGetsADifferentSaltEveryTime() {
        assertNotEquals(PasswordHasher.hash("secret123"), PasswordHasher.hash("secret123"));
    }

    @Test
    void emptyOrMalformedStoredHashNeverMatches() {
        assertFalse(PasswordHasher.matches("secret123", ""));
        assertFalse(PasswordHasher.matches("secret123", "not-a-hash"));
    }
}
