package com.hotel.pricing;

import com.hotel.domain.RoomType;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Pattern: Strategy (Concrete Strategy). +30% in high season (June - August). */
public class SeasonalPricing implements PricingStrategy {

    private static final BigDecimal HIGH_SEASON_MULTIPLIER = new BigDecimal("1.30");

    @Override public String name() { return "High season (+30% Jun-Aug)"; }

    public static boolean isHighSeason(LocalDate night) {
        int month = night.getMonthValue();
        return month >= 6 && month <= 8;
    }

    @Override
    public BigDecimal nightlyRate(RoomType type, LocalDate night) {
        return isHighSeason(night) ? type.basePrice().multiply(HIGH_SEASON_MULTIPLIER) : type.basePrice();
    }
}
