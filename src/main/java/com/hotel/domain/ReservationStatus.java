package com.hotel.domain;

/** Persisted form of a reservation's state. The behaviour lives in the state package. */
public enum ReservationStatus {
    PENDING,
    CONFIRMED,
    CHECKED_IN,
    CHECKED_OUT,
    CANCELLED
}
