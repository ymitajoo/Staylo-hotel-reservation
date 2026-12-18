package com.hotel.decorator;

import com.hotel.domain.ExtraService;

import java.math.BigDecimal;

/** Pattern: Decorator (Concrete Decorator). Charged for every night (breakfast). */
public class PerNightServiceDecorator extends ServiceDecorator {

    private final long nights;

    public PerNightServiceDecorator(PricedItem wrapped, ExtraService service, long nights) {
        super(wrapped, service);
        this.nights = nights;
    }

    @Override
    protected BigDecimal extraCost() {
        return service.price().multiply(BigDecimal.valueOf(nights));
    }
}
