package com.hotel.domain;

import java.math.BigDecimal;

/** An optional paid service attached to a reservation (breakfast, transfer, SPA...). */
public record ExtraService(Long id, String name, BigDecimal price, BillingType billing) {
}
