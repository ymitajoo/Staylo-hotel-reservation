package com.hotel.factory;

import com.hotel.domain.RoomType;

import java.math.BigDecimal;

/** Pattern: Factory Method (Concrete Creator). */
public class DeluxeRoomCreator extends RoomCreator {

    @Override
    protected RoomType createRoomType() {
        return new RoomType("DELUXE", new BigDecimal("90.00"), 3);
    }
}
