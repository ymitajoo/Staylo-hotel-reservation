package com.hotel.factory;

import com.hotel.domain.RoomType;

import java.math.BigDecimal;

/** Pattern: Factory Method (Concrete Creator). */
public class StandardRoomCreator extends RoomCreator {

    @Override
    protected RoomType createRoomType() {
        return new RoomType("STANDARD", new BigDecimal("50.00"), 2);
    }
}
