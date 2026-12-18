package com.hotel.service;

import com.hotel.domain.Room;
import com.hotel.factory.DeluxeRoomCreator;
import com.hotel.factory.RoomCreator;
import com.hotel.factory.StandardRoomCreator;
import com.hotel.factory.SuiteRoomCreator;
import com.hotel.repository.RoomRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Business rules for rooms. New rooms are made by a RoomCreator (Pattern: Factory Method client). */
public class RoomService {

    private final RoomRepository rooms;
    private final Map<String, RoomCreator> creators = new TreeMap<>();

    public RoomService(RoomRepository rooms) {
        this.rooms = rooms;
        creators.put("STANDARD", new StandardRoomCreator());
        creators.put("DELUXE", new DeluxeRoomCreator());
        creators.put("SUITE", new SuiteRoomCreator());
    }

    public List<String> availableTypes() {
        return List.copyOf(creators.keySet());
    }

    public Room addRoom(String typeName, int number) {
        RoomCreator creator = creators.get(typeName.trim().toUpperCase());
        if (creator == null) {
            throw new IllegalArgumentException("Unknown room type: " + typeName + ". Use " + availableTypes());
        }
        return rooms.create(creator.createRoom(number));
    }

    public List<Room> list() {
        return rooms.findAll();
    }

    public List<Room> findAvailable(LocalDate checkIn, LocalDate checkOut) {
        if (!checkOut.isAfter(checkIn)) {
            throw new IllegalArgumentException("Check-out must be after check-in");
        }
        return rooms.findAvailable(checkIn, checkOut);
    }

    public void delete(long id) {
        if (!rooms.deleteById(id)) {
            throw new IllegalArgumentException("Room not found: " + id);
        }
    }
}
