package com.hotel.pricing;

import com.hotel.decorator.PerNightServiceDecorator;
import com.hotel.decorator.PerStayServiceDecorator;
import com.hotel.decorator.PricedItem;
import com.hotel.decorator.RoomStay;
import com.hotel.domain.ExtraService;
import com.hotel.domain.RoomType;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Pattern: Strategy (Context) + client of the Decorator chain.
 *
 * The strategy can be swapped at runtime. The room cost comes from the strategy,
 * then every extra service wraps the price with one more decorator.
 */
public class PriceCalculator {

    private PricingStrategy strategy; // Pattern: Strategy (current strategy)

    public PriceCalculator(PricingStrategy strategy) {
        this.strategy = strategy;
    }

    public void setStrategy(PricingStrategy strategy) { this.strategy = strategy; }

    public PricingStrategy getStrategy() { return strategy; }

    public PricedItem quote(RoomType type, LocalDate checkIn, LocalDate checkOut, List<ExtraService> services) {
        long nights = ChronoUnit.DAYS.between(checkIn, checkOut);
        PricedItem item = new RoomStay(
                type.name().charAt(0) + type.name().substring(1).toLowerCase() + " room, " + nights + " night(s)",
                strategy.calculateRoomCost(type, checkIn, checkOut));

        for (ExtraService service : services) {
            item = switch (service.billing()) {
                case PER_STAY -> new PerStayServiceDecorator(item, service);
                case PER_NIGHT -> new PerNightServiceDecorator(item, service, nights);
            };
        }
        return item;
    }
}
