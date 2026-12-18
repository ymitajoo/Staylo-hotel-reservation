package com.hotel.decorator;

import com.hotel.domain.ExtraService;

import java.math.BigDecimal;

/** Pattern: Decorator (Concrete Decorator). Charged once per stay (transfer, SPA). */
public class PerStayServiceDecorator extends ServiceDecorator {

    public PerStayServiceDecorator(PricedItem wrapped, ExtraService service) {
        super(wrapped, service);
    }

    @Override
    protected BigDecimal extraCost() {
        return service.price();
    }
}
