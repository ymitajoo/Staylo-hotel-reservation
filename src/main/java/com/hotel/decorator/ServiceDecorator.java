package com.hotel.decorator;

import com.hotel.domain.ExtraService;

import java.math.BigDecimal;

/** Pattern: Decorator (base Decorator). Wraps a PricedItem and adds one extra service. */
public abstract class ServiceDecorator implements PricedItem {

    protected final PricedItem wrapped;
    protected final ExtraService service;

    protected ServiceDecorator(PricedItem wrapped, ExtraService service) {
        this.wrapped = wrapped;
        this.service = service;
    }

    /** Cost this particular extra adds on top of the wrapped item. */
    protected abstract BigDecimal extraCost();

    @Override
    public BigDecimal getCost() {
        return wrapped.getCost().add(extraCost());
    }

    @Override
    public String getDescription() {
        return wrapped.getDescription() + " + " + service.name();
    }
}
