package com.hotel.pricing;

import com.hotel.domain.RoomType;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;

/** Pattern: Strategy (Concrete Strategy). +20% for Friday and Saturday nights. */
public class WeekendPricing implements PricingStrategy {

    private static final BigDecimal WEEKEND_MULTIPLIER = new BigDecimal("1.20");

    @Override public String name() { return "Weekend (+20% Fri/Sat)"; }

    @Override
    public BigDecimal nightlyRate(RoomType type, LocalDate night) {
        DayOfWeek day = night.getDayOfWeek();
        boolean weekend = day == DayOfWeek.FRIDAY || day == DayOfWeek.SATURDAY;
        return weekend ? type.basePrice().multiply(WEEKEND_MULTIPLIER) : type.basePrice();
    }
}
