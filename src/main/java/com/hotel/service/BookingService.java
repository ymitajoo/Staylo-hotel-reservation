package com.hotel.service;

import com.hotel.decorator.PricedItem;
import com.hotel.domain.ExtraService;
import com.hotel.domain.Guest;
import com.hotel.domain.Reservation;
import com.hotel.domain.ReservationBuilder;
import com.hotel.domain.ReservationStatus;
import com.hotel.domain.Room;
import com.hotel.observer.ReservationEvent;
import com.hotel.observer.ReservationEventPublisher;
import com.hotel.pricing.PriceCalculator;
import com.hotel.pricing.PricingStrategy;
import com.hotel.repository.ExtraServiceRepository;
import com.hotel.repository.GuestRepository;
import com.hotel.repository.ReservationRepository;
import com.hotel.repository.RoomRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.function.Consumer;

/**
 * Core use cases: book a room and move a reservation through its life cycle.
 *
 * Brings the patterns together:
 *  - Strategy + Decorator: PriceCalculator
 *  - Builder: ReservationBuilder
 *  - State: Reservation.confirm()/checkIn()/...
 *  - Observer: ReservationEventPublisher
 *  - Repository: the four repository interfaces (all dependencies are abstractions)
 */
public class BookingService {

    private final ReservationRepository reservations;
    private final GuestRepository guests;
    private final RoomRepository rooms;
    private final ExtraServiceRepository extras;
    private final PriceCalculator priceCalculator;
    private final ReservationEventPublisher publisher;

    public BookingService(ReservationRepository reservations, GuestRepository guests, RoomRepository rooms,
                          ExtraServiceRepository extras, PriceCalculator priceCalculator,
                          ReservationEventPublisher publisher) {
        this.reservations = reservations;
        this.guests = guests;
        this.rooms = rooms;
        this.extras = extras;
        this.priceCalculator = priceCalculator;
        this.publisher = publisher;
    }

    public Reservation book(long guestId, long roomId, LocalDate checkIn, LocalDate checkOut, List<Long> serviceIds) {
        Guest guest = guests.findById(guestId)
                .orElseThrow(() -> new IllegalArgumentException("Guest not found: " + guestId));
        Room room = rooms.findById(roomId)
                .orElseThrow(() -> new IllegalArgumentException("Room not found: " + roomId));
        if (!checkOut.isAfter(checkIn)) {
            throw new IllegalArgumentException("Check-out must be after check-in");
        }
        if (reservations.existsOverlap(roomId, checkIn, checkOut)) {
            throw new IllegalStateException("Room " + room.getNumber() + " is not available for these dates");
        }

        List<ExtraService> services = findServices(serviceIds);

        BigDecimal total = priceCalculator.quote(room.getType(), checkIn, checkOut, services).getCost();

        Reservation reservation = new ReservationBuilder() // Pattern: Builder (client)
                .guestId(guest.getId())
                .roomId(room.getId())
                .dates(checkIn, checkOut)
                .services(services)
                .totalPrice(total)
                .build();

        reservations.create(reservation);
        publisher.publish(new ReservationEvent(reservation, null, reservation.getStatus())); // Pattern: Observer
        return reservation;
    }

    /** Price breakdown (Decorator chain) shown to the guest before booking. */
    public PricedItem quote(Room room, LocalDate checkIn, LocalDate checkOut, List<Long> serviceIds) {
        if (!checkOut.isAfter(checkIn)) {
            throw new IllegalArgumentException("Check-out must be after check-in");
        }
        return priceCalculator.quote(room.getType(), checkIn, checkOut, findServices(serviceIds));
    }

    private List<ExtraService> findServices(List<Long> ids) {
        return ids.stream()
                .map(id -> extras.findById(id).orElseThrow(() -> new IllegalArgumentException("Service not found: " + id)))
                .toList();
    }

    // ---- life cycle: each call is a State transition followed by a notification ----
    public Reservation confirm(long id)  { return transition(id, Reservation::confirm); }
    public Reservation checkIn(long id)  { return transition(id, Reservation::checkIn); }
    public Reservation checkOut(long id) { return transition(id, Reservation::checkOut); }
    public Reservation cancel(long id)   { return transition(id, Reservation::cancel); }

    private Reservation transition(long id, Consumer<Reservation> action) {
        Reservation reservation = get(id);
        ReservationStatus before = reservation.getStatus();
        action.accept(reservation); // Pattern: State (throws if the transition is illegal)
        reservations.update(reservation);
        publisher.publish(new ReservationEvent(reservation, before, reservation.getStatus())); // Pattern: Observer
        return reservation;
    }

    public Reservation get(long id) {
        return reservations.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Reservation not found: " + id));
    }

    public List<Reservation> list() {
        return reservations.findAll();
    }

    public List<Reservation> listByGuest(long guestId) {
        return reservations.findByGuestId(guestId);
    }

    public List<ExtraService> listServices() {
        return extras.findAll();
    }

    public void delete(long id) {
        if (!reservations.deleteById(id)) {
            throw new IllegalArgumentException("Reservation not found: " + id);
        }
    }

    public void setPricingStrategy(PricingStrategy strategy) { // Pattern: Strategy (swap at runtime)
        priceCalculator.setStrategy(strategy);
    }

    public PricingStrategy getPricingStrategy() {
        return priceCalculator.getStrategy();
    }
}
