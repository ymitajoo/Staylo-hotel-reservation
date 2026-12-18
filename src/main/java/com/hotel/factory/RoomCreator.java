package com.hotel.factory;

import com.hotel.domain.Room;
import com.hotel.domain.RoomType;

/**
 * Pattern: Factory Method (Creator).
 *
 * Problem: each kind of room has its own price and capacity. Callers should not know
 * those details or use "new RoomType(...)" with magic numbers; they pick a creator and
 * get a correctly configured Room. A new room type = a new subclass, no changes here.
 */
public abstract class RoomCreator {

    /** Template: common validation, then the subclass decides the room type. */
    public Room createRoom(int number) {
        if (number <= 0) {
            throw new IllegalArgumentException("Room number must be positive");
        }
        return new Room(number, createRoomType());
    }

    /** Pattern: Factory Method. Subclasses return their own room type. */
    protected abstract RoomType createRoomType();
}
