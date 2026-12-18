package com.hotel.repository;

import com.hotel.domain.Room;

import java.time.LocalDate;
import java.util.List;

/** Pattern: Repository (Room-specific queries on top of CRUD). */
public interface RoomRepository extends Repository<Room, Long> {

    /** Rooms with no active reservation overlapping [checkIn, checkOut). */
    List<Room> findAvailable(LocalDate checkIn, LocalDate checkOut);
}
