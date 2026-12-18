package com.hotel.repository;

import com.hotel.domain.Guest;

import java.util.Optional;

/** Pattern: Repository (Guest-specific queries on top of CRUD). */
public interface GuestRepository extends Repository<Guest, Long> {

    Optional<Guest> findByEmail(String email);
}
