package com.hotel.factory;

import com.hotel.domain.RoomType;

import java.math.BigDecimal;

/** Pattern: Factory Method (Concrete Creator). */
public class SuiteRoomCreator extends RoomCreator {

    @Override
    protected RoomType createRoomType() {
        return new RoomType("SUITE", new BigDecimal("150.00"), 4);
    }
}
