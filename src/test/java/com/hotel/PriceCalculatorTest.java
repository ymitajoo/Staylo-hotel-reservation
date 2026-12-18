package com.hotel;

import com.hotel.decorator.PricedItem;
import com.hotel.decorator.RoomStay;
import com.hotel.decorator.PerNightServiceDecorator;
import com.hotel.decorator.PerStayServiceDecorator;
import com.hotel.domain.BillingType;
import com.hotel.domain.ExtraService;
import com.hotel.domain.RoomType;
import com.hotel.pricing.PriceCalculator;
import com.hotel.pricing.RegularPricing;
import com.hotel.pricing.WeekendPricing;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Pattern: Decorator (chain of wrappers) and Strategy (context swaps the strategy at runtime). */
class PriceCalculatorTest {

    private final ExtraService breakfast =
            new ExtraService(1L, "Breakfast", new BigDecimal("15"), BillingType.PER_NIGHT);
    private final ExtraService transfer =
            new ExtraService(2L, "Airport transfer", new BigDecimal("30"), BillingType.PER_STAY);

    @Test
    void decoratorsAddTheirCostAndDescriptionOnTopOfTheWrappedItem() {
        PricedItem item = new RoomStay("Room", new BigDecimal("200.00"));
        item = new PerNightServiceDecorator(item, breakfast, 3);
        item = new PerStayServiceDecorator(item, transfer);

        assertEquals(0, new BigDecimal("275.00").compareTo(item.getCost())); // 200 + 3*15 + 30
        assertEquals("Room + Breakfast + Airport transfer", item.getDescription());
    }

    @Test
    void calculatorBuildsTheDecoratorChainFromTheServiceList() {
        RoomType type = new RoomType("STANDARD", new BigDecimal("50.00"), 2);
        PriceCalculator calculator = new PriceCalculator(new RegularPricing());

        PricedItem quote = calculator.quote(type, LocalDate.of(2026, 11, 9), LocalDate.of(2026, 11, 12),
                List.of(breakfast, transfer));

        assertEquals(0, new BigDecimal("225.00").compareTo(quote.getCost())); // 150 + 45 + 30
    }

    @Test
    void changingTheStrategyChangesThePrice() {
        RoomType type = new RoomType("STANDARD", new BigDecimal("100.00"), 2);
        LocalDate friday = LocalDate.of(2026, 11, 13);
        PriceCalculator calculator = new PriceCalculator(new RegularPricing());

        BigDecimal regular = calculator.quote(type, friday, friday.plusDays(1), List.of()).getCost();
        calculator.setStrategy(new WeekendPricing());
        BigDecimal weekend = calculator.quote(type, friday, friday.plusDays(1), List.of()).getCost();

        assertEquals(0, new BigDecimal("100.00").compareTo(regular));
        assertEquals(0, new BigDecimal("120.00").compareTo(weekend));
    }
}
