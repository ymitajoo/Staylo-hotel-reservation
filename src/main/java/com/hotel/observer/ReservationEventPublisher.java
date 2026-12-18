package com.hotel.observer;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Pattern: Observer (Subject). Keeps the list of observers and notifies them. */
public class ReservationEventPublisher {

    private final List<ReservationObserver> observers = new CopyOnWriteArrayList<>();

    public void attach(ReservationObserver observer) { observers.add(observer); }

    public void detach(ReservationObserver observer) { observers.remove(observer); }

    public void publish(ReservationEvent event) {
        for (ReservationObserver observer : observers) {
            observer.onReservationChanged(event);
        }
    }
}
