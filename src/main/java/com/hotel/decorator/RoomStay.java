package com.hotel.decorator;

import java.math.BigDecimal;

/** Pattern: Decorator (Concrete Component). The undecorated room stay. */
public class RoomStay implements PricedItem {

    private final String description;
    private final BigDecimal cost;

    public RoomStay(String description, BigDecimal cost) {
        this.description = description;
        this.cost = cost;
    }

    @Override public BigDecimal getCost() { return cost; }

    @Override public String getDescription() { return description; }
}
