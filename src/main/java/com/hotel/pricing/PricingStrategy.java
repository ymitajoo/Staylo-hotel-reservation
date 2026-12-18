package com.hotel.pricing;

import com.hotel.domain.RoomType;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

/**
 * Pattern: Strategy (Strategy interface).
 *
 * Problem: the price of a night depends on rules that change (weekends, high season, ...).
 * Each rule is a separate class, so adding a new rule never touches existing code (Open/Closed).
 */
public interface PricingStrategy {

    String name();

    /** Price of one night starting on the given date. */
    BigDecimal nightlyRate(RoomType type, LocalDate night);

    /** Total room cost for [checkIn, checkOut). Shared by all strategies. */
    default BigDecimal calculateRoomCost(RoomType type, LocalDate checkIn, LocalDate checkOut) {
        BigDecimal total = BigDecimal.ZERO;
        for (LocalDate night = checkIn; night.isBefore(checkOut); night = night.plusDays(1)) {
            total = total.add(nightlyRate(type, night));
        }
        return total.setScale(2, RoundingMode.HALF_UP);
    }
}
