package com.hotel;

import com.hotel.db.DatabaseConnection;
import com.hotel.observer.AuditLogObserver;
import com.hotel.observer.EmailNotificationObserver;
import com.hotel.observer.NotificationFeed;
import com.hotel.observer.ReservationEventPublisher;
import com.hotel.pricing.PriceCalculator;
import com.hotel.pricing.SeasonalPricing;
import com.hotel.repository.JdbcExtraServiceRepository;
import com.hotel.repository.JdbcGuestRepository;
import com.hotel.repository.JdbcReservationRepository;
import com.hotel.repository.JdbcRoomRepository;
import com.hotel.repository.FeatureRepository;
import com.hotel.service.BookingService;
import com.hotel.service.GuestService;
import com.hotel.service.RoomService;
import com.hotel.web.WebServer;

import java.io.IOException;
import java.sql.Connection;

/**
 * Composition root: the only place that knows concrete classes and wires them together.
 * The only call to the Singleton happens here. Opens the site on http://localhost:8080
 * (another port: -Dhotel.port=9090).
 */
public class Main {

    public static void main(String[] args) throws IOException {
        Connection connection = DatabaseConnection.getInstance().getConnection(); // Pattern: Singleton (client)

        JdbcGuestRepository guestRepository = new JdbcGuestRepository(connection);
        JdbcRoomRepository roomRepository = new JdbcRoomRepository(connection);

        // Pattern: Observer. Both observers write into a feed that the admin page shows.
        NotificationFeed feed = new NotificationFeed();
        ReservationEventPublisher publisher = new ReservationEventPublisher();
        publisher.attach(new EmailNotificationObserver(guestRepository, feed::add));
        publisher.attach(new AuditLogObserver(feed::add));

        BookingService bookingService = new BookingService(new JdbcReservationRepository(connection), guestRepository,
                roomRepository, new JdbcExtraServiceRepository(connection), new PriceCalculator(new SeasonalPricing()), publisher);
        GuestService guestService = new GuestService(guestRepository);
        RoomService roomService = new RoomService(roomRepository);

        guestService.ensureAdmin("admin@hotel.com", "admin123"); // first start only
        if (roomService.list().isEmpty()) {                       // demo rooms on a fresh database
            for (int number : new int[] {101, 102, 103}) roomService.addRoom("STANDARD", number);
            for (int number : new int[] {201, 202}) roomService.addRoom("DELUXE", number);
            roomService.addRoom("SUITE", 301);
        }

        int port = Integer.getInteger("hotel.port", 8080);
        WebServer server = new WebServer(port, guestService, roomService, bookingService, feed, new FeatureRepository(connection));
        server.start();
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            server.stop();
            DatabaseConnection.closeInstance();
        }));
        System.out.println("Staylo is running: http://localhost:" + port + "  (Ctrl+C to stop)");
    }
}
