package com.hotel.repository;

import com.hotel.domain.Reservation;

import java.time.LocalDate;
import java.util.List;

/** Pattern: Repository (Reservation-specific queries on top of CRUD). */
public interface ReservationRepository extends Repository<Reservation, Long> {

    List<Reservation> findByGuestId(long guestId);

    /** True if a non-cancelled reservation of this room overlaps [checkIn, checkOut). */
    boolean existsOverlap(long roomId, LocalDate checkIn, LocalDate checkOut);
}
