package com.hotel.pricing;

import com.hotel.domain.RoomType;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Pattern: Strategy (Concrete Strategy). Base price every night. */
public class RegularPricing implements PricingStrategy {

    @Override public String name() { return "Regular"; }

    @Override
    public BigDecimal nightlyRate(RoomType type, LocalDate night) {
        return type.basePrice();
    }
}
