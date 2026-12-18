package com.hotel;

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
import com.hotel.service.BookingService;
import com.hotel.service.GuestService;
import com.hotel.service.RoomService;
import com.hotel.web.WebServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.sql.Connection;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The whole site over real HTTP: server on a free port, in-memory database, one cookie jar per "browser". */
class WebServerTest {

    /** A browser: follows redirects like a real one and keeps its own cookies (its own session). */
    private final class Browser {
        private final HttpClient http = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL)
                .cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL)).build();
        private HttpResponse<String> last;

        String get(String path) throws Exception {
            return send(HttpRequest.newBuilder(URI.create(base + path)).GET().build());
        }

        String post(String path, String form) throws Exception {
            return send(HttpRequest.newBuilder(URI.create(base + path))
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(form)).build());
        }

        int lastStatus() { return last.statusCode(); }

        private String send(HttpRequest request) throws Exception {
            last = http.send(request, HttpResponse.BodyHandlers.ofString());
            return last.body();
        }
    }

    private Connection connection;
    private WebServer server;
    private String base;

    @BeforeEach
    void setUp() throws Exception {
        connection = TestDb.newConnection();
        JdbcGuestRepository guests = new JdbcGuestRepository(connection);
        JdbcRoomRepository rooms = new JdbcRoomRepository(connection);

        NotificationFeed feed = new NotificationFeed();
        ReservationEventPublisher publisher = new ReservationEventPublisher();
        publisher.attach(new EmailNotificationObserver(guests, feed::add));
        publisher.attach(new AuditLogObserver(feed::add));
        BookingService booking = new BookingService(new JdbcReservationRepository(connection), guests, rooms,
                new JdbcExtraServiceRepository(connection), new PriceCalculator(new SeasonalPricing()), publisher);

        GuestService users = new GuestService(guests);
        RoomService roomService = new RoomService(rooms);
        users.ensureAdmin("admin@hotel.com", "admin123");
        roomService.addRoom("STANDARD", 101); // 50.00 per night, room id 1
        roomService.addRoom("DELUXE", 201);

        server = new WebServer(0, users, roomService, booking, feed, new com.hotel.repository.FeatureRepository(connection));
        server.start();
        base = "http://localhost:" + server.getPort();
    }

    @AfterEach
    void tearDown() throws Exception {
        server.stop();
        connection.close();
    }

    private Browser signedUpGuest(String name, String email) throws Exception {
        Browser guest = new Browser();
        guest.post("/register", "name=" + name + "&email=" + email + "&phone=&password=secret123");
        return guest;
    }

    private Browser admin() throws Exception {
        Browser admin = new Browser();
        admin.post("/login", "email=admin%40hotel.com&password=admin123&next=");
        return admin;
    }

    @Test
    void publicPagesShowRoomsAndTheStylesheetIsServed() throws Exception {
        Browser visitor = new Browser();

        String home = visitor.get("/");
        assertTrue(home.contains("Standard room") && home.contains("Deluxe room") && home.contains("Sign in"));
        visitor.get("/static/style.css");
        assertEquals(200, visitor.lastStatus());
        visitor.get("/does-not-exist");
        assertEquals(404, visitor.lastStatus());
    }

    @Test
    void seasonalPricesAndPhotosFollowTheGuestThroughBooking() throws Exception {
        Browser guest = signedUpGuest("Sam", "sam%40example.com");
        for (int n : new int[]{101, 102, 103, 201, 202, 301}) {
            guest.get("/static/rooms/" + n + ".jpg");
            assertEquals(200, guest.lastStatus());
            assertEquals("image/jpeg", guest.last.headers().firstValue("Content-Type").orElseThrow());
        }
        String summer = guest.get("/?checkIn=2027-07-01&checkOut=2027-07-04");
        assertTrue(summer.contains("$65.00") && summer.contains("$195.00") && summer.contains("+30%"));
        assertTrue(summer.contains("$117.00") && summer.contains("/static/rooms/201.jpg"));
        String fall = guest.get("/?checkIn=2027-09-01&checkOut=2027-09-04");
        assertTrue(fall.contains("$50.00") && fall.contains("$150.00") && !fall.contains("+30%"));
        for (String dates : new String[]{"checkIn=2027-05-31&checkOut=2027-06-02",
                                         "checkIn=2027-08-31&checkOut=2027-09-02"}) {
            String result = guest.get("/?" + dates);
            assertTrue(result.contains("$57.50") && result.contains("$115.00"));
            String query = "room=1&" + dates;
            assertTrue(guest.get("/book?" + query).contains("$115.00"));
            assertTrue(guest.post("/book", query).contains("$115.00"));
            assertTrue(guest.get("/trips").contains("$115.00"));
        }
    }

    @Test
    void searchHidesRoomsThatAreTooSmallForTheParty() throws Exception {
        String page = new Browser().get("/?checkIn=2026-12-01&checkOut=2026-12-04&guests=3");

        assertTrue(page.contains("Deluxe room"));
        assertFalse(page.contains("Standard room"));
    }

    @Test
    void bookingAndTripsRequireSignIn() throws Exception {
        Browser visitor = new Browser();

        assertTrue(visitor.get("/book?room=1").contains("Please sign in first"));
        assertTrue(visitor.get("/trips").contains("Please sign in first"));
        assertTrue(visitor.get("/admin").contains("Please sign in first"));
    }

    @Test
    void registeringSignsTheUserInAndWrongPasswordIsRejected() throws Exception {
        Browser ann = new Browser();
        String page = ann.post("/register", "name=Ann+Lee&email=ann%40example.com&phone=&password=secret123");
        assertTrue(page.contains("Welcome to Staylo, Ann Lee!") && page.contains("My trips"));

        assertTrue(new Browser().post("/login", "email=ann%40example.com&password=wrong&next=")
                .contains("Wrong email or password"));
        assertTrue(new Browser().post("/register", "name=X&email=ann%40example.com&phone=&password=secret123")
                .contains("already exists"));
    }

    @Test
    void guestSeesPriceBreakdownBooksAndFindsTheTripInMyTrips() throws Exception {
        Browser ann = signedUpGuest("Ann+Lee", "ann%40example.com");
        String query = "room=1&checkIn=2026-12-01&checkOut=2026-12-04&service=1&service=2";

        assertTrue(ann.get("/book?" + query).contains("$225.00")); // 3 * 50 + 3 * 15 + 30

        String payment = ann.post("/book", query);
        assertTrue(payment.contains("Reservation created") && payment.contains("$225.00"));
        String trips = ann.get("/trips");
        assertTrue(trips.contains("PENDING") && trips.contains("$225.00"));
    }

    @Test
    void overlappingBookingIsRejected() throws Exception {
        Browser ann = signedUpGuest("Ann", "ann%40example.com");
        ann.post("/book", "room=1&checkIn=2026-12-01&checkOut=2026-12-04");

        String page = ann.post("/book", "room=1&checkIn=2026-12-02&checkOut=2026-12-05");

        assertTrue(page.contains("is not available"));
    }

    @Test
    void guestsCannotOpenTheAdminAreaOrCancelOthersBookings() throws Exception {
        Browser ann = signedUpGuest("Ann", "ann%40example.com");
        ann.post("/book", "room=1&checkIn=2026-12-01&checkOut=2026-12-04");
        Browser bob = signedUpGuest("Bob", "bob%40example.com");

        bob.get("/admin");
        assertEquals(403, bob.lastStatus());
        assertTrue(bob.post("/trips/1/cancel", "").contains("This is not your reservation"));
        assertTrue(ann.post("/trips/1/cancel", "").contains("CANCELLED"));
    }

    @Test
    void adminManagesReservationsAndSeesNotifications() throws Exception {
        Browser ann = signedUpGuest("Ann", "ann%40example.com");
        ann.post("/book", "room=1&checkIn=2026-12-01&checkOut=2026-12-04");
        Browser admin = admin();

        assertTrue(admin.post("/admin/reservations/1/confirm", "").contains("CONFIRMED"));
        assertTrue(admin.post("/admin/reservations/1/confirm", "").contains("Cannot confirm a reservation that is CONFIRMED"));
        assertTrue(admin.get("/admin").contains("[EMAIL to ann@example.com]"));
        assertTrue(ann.get("/trips").contains("CONFIRMED"));
    }

    @Test
    void adminCanSwitchPricingModeAndManageRoomsAndUsers() throws Exception {
        Browser admin = admin();

        admin.post("/admin/pricing", "mode=weekend");
        Browser ann = signedUpGuest("Ann", "ann%40example.com");
        assertTrue(ann.get("/book?room=1&checkIn=2026-12-04&checkOut=2026-12-05").contains("$60.00")); // Friday, 50 * 1.2

        assertTrue(admin.post("/admin/rooms", "type=SUITE&number=301").contains("Room 301 added"));
        assertTrue(admin.post("/admin/rooms", "type=SUITE&number=301").contains("already exists"));
        assertTrue(admin.get("/admin/users").contains("ann@example.com"));
        assertTrue(admin.post("/admin/users/1/delete", "").contains("cannot delete your own account"));
    }

    @Test
    void userInputIsHtmlEscaped() throws Exception {
        String page = new Browser().post("/register",
                "name=%3Cscript%3Ealert(1)%3C%2Fscript%3E&email=x%40example.com&phone=&password=secret123");

        assertTrue(page.contains("&lt;script&gt;"));
        assertFalse(page.contains("<script>alert"));
    }
}
