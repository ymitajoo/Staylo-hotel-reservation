package com.hotel.service;

import com.hotel.domain.Guest;
import com.hotel.domain.Role;
import com.hotel.repository.GuestRepository;
import com.hotel.security.PasswordHasher;

import java.util.List;
import java.util.Optional;

/** Accounts: sign-up, sign-in and basic management. Depends on the GuestRepository interface, not on JDBC. */
public class GuestService {

    private final GuestRepository guests;

    public GuestService(GuestRepository guests) {
        this.guests = guests;
    }

    public Guest register(String name, String email, String phone, String password) {
        if (password == null || password.length() < 6) {
            throw new IllegalArgumentException("Password must be at least 6 characters");
        }
        Guest guest = new Guest(name, email, phone); // validates name and email
        if (guests.findByEmail(guest.getEmail()).isPresent()) {
            throw new IllegalArgumentException("An account with this email already exists");
        }
        guest.setPasswordHash(PasswordHasher.hash(password));
        return guests.create(guest);
    }

    /** Empty result means "wrong email or password" (the caller must not say which one). */
    public Optional<Guest> authenticate(String email, String password) {
        return guests.findByEmail(email.trim().toLowerCase())
                .filter(g -> PasswordHasher.matches(password, g.getPasswordHash()));
    }

    /** Creates the first administrator if there is none with this email. */
    public void ensureAdmin(String email, String password) {
        if (guests.findByEmail(email).isEmpty()) {
            Guest admin = register("Administrator", email, "", password);
            admin.setRole(Role.ADMIN);
            guests.update(admin);
        }
    }

    public Optional<Guest> find(long id) { return guests.findById(id); }

    public Guest get(long id) {
        return find(id).orElseThrow(() -> new IllegalArgumentException("Guest not found: " + id));
    }

    public List<Guest> list() { return guests.findAll(); }

    public Guest update(long id, String name, String email, String phone) {
        Guest guest = get(id);
        guest.setName(name);
        guest.setEmail(email);
        guest.setPhone(phone);
        guests.update(guest);
        return guest;
    }

    public void delete(long id) {
        if (!guests.deleteById(id)) throw new IllegalArgumentException("Guest not found: " + id);
    }
}
