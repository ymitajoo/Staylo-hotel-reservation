package com.hotel.domain;

import com.hotel.state.ReservationState;
import com.hotel.state.ReservationStates;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * A booking of one room by one guest.
 *
 * Pattern: State (Context). The reservation does not contain if/else on its status;
 * it delegates every transition to the current ReservationState object.
 *
 * The constructor is package-private on purpose: use ReservationBuilder.
 */
public class Reservation {

    private Long id;
    private final long guestId;
    private final long roomId;
    private final LocalDate checkIn;
    private final LocalDate checkOut;
    private final BigDecimal totalPrice;
    private final List<ExtraService> services;
    private ReservationState state; // Pattern: State (current state)

    Reservation(Long id, long guestId, long roomId, LocalDate checkIn, LocalDate checkOut,
                BigDecimal totalPrice, List<ExtraService> services, ReservationStatus status) {
        this.id = id;
        this.guestId = guestId;
        this.roomId = roomId;
        this.checkIn = checkIn;
        this.checkOut = checkOut;
        this.totalPrice = totalPrice;
        this.services = List.copyOf(services);
        this.state = ReservationStates.of(status);
    }

    // ---- Pattern: State (delegation to the current state) ----
    public void confirm()  { state.confirm(this); }
    public void checkIn()  { state.checkIn(this); }
    public void checkOut() { state.checkOut(this); }
    public void cancel()   { state.cancel(this); }

    /** Called by ReservationState implementations only. */
    public void setState(ReservationState newState) {
        this.state = newState;
    }

    public ReservationStatus getStatus() { return state.status(); }

    public long getNights() { return ChronoUnit.DAYS.between(checkIn, checkOut); }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public long getGuestId() { return guestId; }
    public long getRoomId() { return roomId; }
    public LocalDate getCheckIn() { return checkIn; }
    public LocalDate getCheckOut() { return checkOut; }
    public BigDecimal getTotalPrice() { return totalPrice; }
    public List<ExtraService> getServices() { return services; }

    @Override
    public String toString() {
        return "Reservation{id=" + id + ", guestId=" + guestId + ", roomId=" + roomId
                + ", " + checkIn + " -> " + checkOut + ", status=" + getStatus()
                + ", total=" + totalPrice + "}";
    }
}
