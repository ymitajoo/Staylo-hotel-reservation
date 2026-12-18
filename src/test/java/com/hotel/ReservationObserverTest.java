package com.hotel;

import com.hotel.domain.Guest;
import com.hotel.domain.Reservation;
import com.hotel.domain.ReservationBuilder;
import com.hotel.domain.ReservationStatus;
import com.hotel.observer.AuditLogObserver;
import com.hotel.observer.EmailNotificationObserver;
import com.hotel.observer.ReservationEvent;
import com.hotel.observer.ReservationEventPublisher;
import com.hotel.observer.ReservationObserver;
import com.hotel.repository.GuestRepository;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Pattern: Observer. */
class ReservationObserverTest {

    private ReservationEvent newEvent() {
        Reservation reservation = new ReservationBuilder()
                .id(5L).guestId(1).roomId(1)
                .dates(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 3))
                .build();
        return new ReservationEvent(reservation, ReservationStatus.PENDING, ReservationStatus.CONFIRMED);
    }

    @Test
    void publisherNotifiesEveryAttachedObserver() {
        ReservationEventPublisher publisher = new ReservationEventPublisher();
        ReservationObserver first = mock(ReservationObserver.class);
        ReservationObserver second = mock(ReservationObserver.class);
        publisher.attach(first);
        publisher.attach(second);
        ReservationEvent event = newEvent();

        publisher.publish(event);

        verify(first).onReservationChanged(event);
        verify(second).onReservationChanged(event);
    }

    @Test
    void detachedObserverIsNotNotifiedAnymore() {
        ReservationEventPublisher publisher = new ReservationEventPublisher();
        ReservationObserver observer = mock(ReservationObserver.class);
        publisher.attach(observer);
        publisher.publish(newEvent());

        publisher.detach(observer);
        publisher.publish(newEvent());

        verify(observer, times(1)).onReservationChanged(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void emailObserverMessagesTheGuestOfTheReservation() {
        GuestRepository guests = mock(GuestRepository.class);
        when(guests.findById(1L)).thenReturn(Optional.of(new Guest(1L, "Ann", "ann@example.com", "123")));
        List<String> sent = new ArrayList<>();

        new EmailNotificationObserver(guests, sent::add).onReservationChanged(newEvent());

        assertEquals(1, sent.size());
        assertTrue(sent.get(0).contains("ann@example.com"));
        assertTrue(sent.get(0).contains("CONFIRMED"));
    }

    @Test
    void auditObserverMarksNewReservationsInsteadOfPrintingNull() {
        AuditLogObserver audit = new AuditLogObserver(line -> { });
        Reservation reservation = newEvent().reservation();

        audit.onReservationChanged(new ReservationEvent(reservation, null, ReservationStatus.PENDING));

        assertEquals(List.of("[AUDIT] Reservation #5: NEW -> PENDING"), audit.getEntries());
    }

    @Test
    void auditObserverRecordsTheTransition() {
        AuditLogObserver audit = new AuditLogObserver(line -> { });

        audit.onReservationChanged(newEvent());

        assertEquals(List.of("[AUDIT] Reservation #5: PENDING -> CONFIRMED"), audit.getEntries());
    }
}
