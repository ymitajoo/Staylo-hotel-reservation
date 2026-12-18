package com.hotel.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Pattern: Builder.
 *
 * Problem: a Reservation has many fields, some optional (services, id, status) and some
 * that must be consistent (check-out after check-in). A telescoping constructor would be
 * unreadable, and a half-built object must never escape. build() validates everything.
 *
 * The same builder is used by BookingService (new bookings) and by the repository
 * (rebuilding a Reservation from a database row, hence id() and status()).
 */
public class ReservationBuilder {

    private Long id;
    private Long guestId;
    private Long roomId;
    private LocalDate checkIn;
    private LocalDate checkOut;
    private BigDecimal totalPrice = BigDecimal.ZERO;
    private final List<ExtraService> services = new ArrayList<>();
    private ReservationStatus status = ReservationStatus.PENDING;

    public ReservationBuilder id(Long id) { this.id = id; return this; }
    public ReservationBuilder guestId(long guestId) { this.guestId = guestId; return this; }
    public ReservationBuilder roomId(long roomId) { this.roomId = roomId; return this; }

    public ReservationBuilder dates(LocalDate checkIn, LocalDate checkOut) {
        this.checkIn = checkIn;
        this.checkOut = checkOut;
        return this;
    }

    public ReservationBuilder totalPrice(BigDecimal totalPrice) { this.totalPrice = totalPrice; return this; }
    public ReservationBuilder status(ReservationStatus status) { this.status = status; return this; }
    public ReservationBuilder addService(ExtraService service) { this.services.add(service); return this; }

    public ReservationBuilder services(List<ExtraService> services) {
        this.services.clear();
        this.services.addAll(services);
        return this;
    }

    public Reservation build() {
        if (guestId == null) throw new IllegalStateException("Guest is required");
        if (roomId == null) throw new IllegalStateException("Room is required");
        if (checkIn == null || checkOut == null) throw new IllegalStateException("Check-in and check-out dates are required");
        if (!checkOut.isAfter(checkIn)) throw new IllegalStateException("Check-out must be after check-in");
        return new Reservation(id, guestId, roomId, checkIn, checkOut, totalPrice, services, status);
    }
}
