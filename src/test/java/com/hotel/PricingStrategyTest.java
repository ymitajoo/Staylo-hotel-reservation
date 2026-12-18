package com.hotel;

import com.hotel.domain.RoomType;
import com.hotel.pricing.PricingStrategy;
import com.hotel.pricing.RegularPricing;
import com.hotel.pricing.SeasonalPricing;
import com.hotel.pricing.WeekendPricing;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Pattern: Strategy. */
class PricingStrategyTest {

    private final RoomType type = new RoomType("STANDARD", new BigDecimal("100.00"), 2);

    private BigDecimal cost(PricingStrategy strategy, LocalDate in, LocalDate out) {
        return strategy.calculateRoomCost(type, in, out);
    }

    @Test
    void regularPricingChargesBasePriceEveryNight() {
        // Mon 9 Nov -> Thu 12 Nov = 3 nights
        assertEquals(new BigDecimal("300.00"),
                cost(new RegularPricing(), LocalDate.of(2026, 11, 9), LocalDate.of(2026, 11, 12)));
    }

    @Test
    void weekendPricingAddsTwentyPercentOnFridayAndSaturdayOnly() {
        // Fri 13 Nov, Sat 14 Nov, Sun 15 Nov nights: 120 + 120 + 100
        assertEquals(new BigDecimal("340.00"),
                cost(new WeekendPricing(), LocalDate.of(2026, 11, 13), LocalDate.of(2026, 11, 16)));
    }

    @Test
    void seasonalPricingAddsThirtyPercentInSummerOnly() {
        assertEquals(new BigDecimal("260.00"),
                cost(new SeasonalPricing(), LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 3)));
        assertEquals(new BigDecimal("200.00"),
                cost(new SeasonalPricing(), LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 3)));
    }
}
