package com.hotel.domain;

import java.math.BigDecimal;

/** Immutable description of a kind of room (price per night and capacity). */
public record RoomType(String name, BigDecimal basePrice, int capacity) {
}
