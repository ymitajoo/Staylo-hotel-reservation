package com.hotel.decorator;

import java.math.BigDecimal;

/**
 * Pattern: Decorator (Component).
 *
 * Problem: a stay can have any combination of extras (breakfast, transfer, SPA...).
 * Subclasses for every combination would explode; instead each extra wraps the price
 * object and adds its own cost and description.
 */
public interface PricedItem {

    BigDecimal getCost();

    String getDescription();
}
