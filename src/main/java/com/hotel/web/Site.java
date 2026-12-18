package com.hotel.web;

import com.hotel.db.DataAccessException;
import com.hotel.decorator.PricedItem;
import com.hotel.domain.BillingType;
import com.hotel.domain.Guest;
import com.hotel.domain.Reservation;
import com.hotel.domain.ReservationStatus;
import com.hotel.domain.Role;
import com.hotel.domain.Room;
import com.hotel.domain.RoomType;
import com.hotel.observer.NotificationFeed;
import com.hotel.pricing.PricingStrategy;
import com.hotel.pricing.RegularPricing;
import com.hotel.pricing.SeasonalPricing;
import com.hotel.pricing.WeekendPricing;
import com.hotel.service.BookingService;
import com.hotel.service.GuestService;
import com.hotel.service.RoomService;
import com.hotel.repository.FeatureRepository;
import com.hotel.repository.FeatureRepository.Review;
import com.hotel.web.WebServer.Req;
import com.hotel.web.WebServer.Res;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Every page of the site: public search, sign-in, booking, "My trips" and the admin area.
 * The HTML lives in resources/templates.html; this class only decides what to show and
 * talks to services (never to SQL).
 */
final class Site {

    private static final Map<String, String> BLURBS = Map.of(
            "STANDARD", "Cozy room with a queen bed, work desk and city view.",
            "DELUXE", "Spacious room with a king bed, seating area and balcony.",
            "SUITE", "Separate living room, king bed and panoramic views.");
    private static final Pattern SLOT = Pattern.compile("\\{\\{\\{(\\w+)\\}\\}\\}|\\{\\{(\\w+)\\}\\}");

    private final WebServer server;
    private final GuestService users;
    private final RoomService rooms;
    private final BookingService bookings;
    private final NotificationFeed feed;
    private final FeatureRepository features;
    private final Map<String, String> templates = new HashMap<>();
    /** Pricing options the admin can pick (Pattern: Strategy). */
    private final Map<String, PricingStrategy> modes = new LinkedHashMap<>();

    Site(WebServer server, GuestService users, RoomService rooms, BookingService bookings, NotificationFeed feed, FeatureRepository features) {
        this.server = server;
        this.users = users;
        this.rooms = rooms;
        this.bookings = bookings;
        this.feed = feed;
        this.features = features;
        loadTemplates();
        modes.put("regular", new RegularPricing());
        modes.put("weekend", new WeekendPricing());
        modes.put("season", new SeasonalPricing());

        server.get("/static/rooms/(101|102|103|201|202|301)\\.jpg",
                r -> Res.jpeg(resource("/static/rooms/" + r.id(0) + ".jpg")));
        server.get("/static/style\\.css", r -> Res.css(resource("/static/style.css")));
        server.get("/", this::home);
        server.get("/reviews", this::reviewsPage);
        server.get("/faq", r -> page(r, "FAQ", t("faq")));
        server.post("/reviews", member(this::addReview));
        server.get("/payment/(\\d+)", member(this::paymentPage));
        server.post("/payment/(\\d+)", member(this::payDemo));
        server.get("/login", r -> page(r, "Sign in", t("login", "next", r.get("next"))));
        server.post("/login", this::login);
        server.get("/register", r -> page(r, "Register", t("register")));
        server.post("/register", this::register);
        server.post("/logout", r -> redirect("/").withCookie(server.endSession(r.sid())));

        server.get("/book", member(this::bookPage));
        server.post("/book", member(this::book));
        server.get("/trips", member(this::trips));
        server.post("/trips/(\\d+)/cancel", member(this::cancelTrip));

        server.get("/admin", admin(this::adminHome));
        server.post("/admin/pricing", admin(this::setPricing));
        server.get("/admin/reservations", admin(this::adminReservations));
        server.post("/admin/reservations/(\\d+)/(confirm|check-in|check-out|cancel|delete)", admin(this::reservationAction));
        server.get("/admin/rooms", admin(this::adminRooms));
        server.post("/admin/rooms", admin(r -> act("/admin/rooms", () -> {
            Room room = rooms.addRoom(r.need("type"), Integer.parseInt(r.need("number")));
            return "Room " + room.getNumber() + " added";
        })));
        server.post("/admin/rooms/(\\d+)/delete", admin(r -> act("/admin/rooms", () -> {
            rooms.delete(r.id(0));
            return "Room deleted";
        })));
        server.get("/admin/users", admin(this::adminUsers));
        server.post("/admin/users/(\\d+)/delete", admin(r -> act("/admin/users", () -> {
            if (r.id(0) == r.user().getId()) throw new IllegalArgumentException("You cannot delete your own account");
            users.delete(r.id(0));
            return "User deleted";
        })));
    }

    // ------------------------------------------------------------ public pages

    private Res home(Req r) {
        try {
            String in = r.get("checkIn"), out = r.get("checkOut");
            boolean dated = !in.isEmpty() && !out.isEmpty();
            LocalDate from = dated ? LocalDate.parse(in) : null, to = dated ? LocalDate.parse(out) : null;
            int guests = r.get("guests").isEmpty() ? 1 : Integer.parseInt(r.get("guests"));

            String cards = (dated ? rooms.findAvailable(from, to) : rooms.list()).stream()
                    .filter(x -> x.getType().capacity() >= guests)
                    .map(x -> card(x, from, to)).collect(Collectors.joining());
            String options = IntStream.rangeClosed(1, 4).mapToObj(n -> "<option value=\"" + n + "\""
                    + (n == guests ? " selected" : "") + ">" + n + (n == 1 ? " guest" : " guests") + "</option>")
                    .collect(Collectors.joining());
            String content = t("home", "heading", dated ? "Available rooms" : "Our rooms",
                    "cards", cards.isEmpty() ? t("empty", "text", "No rooms match your search.") : cards)
                    + t("location") + t("home-reviews","items", features.reviews().stream().limit(3).map(x ->
                    "<article class=\"card review-preview\"><b>" + esc(x.guest()) + "</b> <span class=\"stars\">"
                    + "★".repeat(x.rating()) + "</span><p>" + esc(x.comment()) + "</p></article>").collect(Collectors.joining()));
            return Res.html(200, render(r, "Find your stay", content, t("hero", "checkIn", in, "checkOut", out, "options", options)));
        } catch (RuntimeException e) {
            return redirect("/", "error", message(e));
        }
    }

    private static int photo(Room room) {
        if (room == null) return 101;
        int number = room.getNumber();
        return switch (room.getType().name()) {
            case "SUITE" -> 301;
            case "DELUXE" -> number == 202 ? 202 : 201;
            default -> number == 102 || number == 103 ? number : 101;
        };
    }

    private String seasonNote(LocalDate in, LocalDate out) {
        if (in == null || !(bookings.getPricingStrategy() instanceof SeasonalPricing)) return "";
        return in.datesUntil(out).anyMatch(SeasonalPricing::isHighSeason)
                ? "High season · +30% on Jun–Aug nights" : "";
    }

    private String card(Room room, LocalDate in, LocalDate out) {
        RoomType type = room.getType();
        String link = "/book?room=" + room.getId() + (in == null ? "" : "&checkIn=" + in + "&checkOut=" + out);
        long nights = in == null ? 0 : ChronoUnit.DAYS.between(in, out);
        BigDecimal cost = in == null ? type.basePrice() : bookings.quote(room, in, out, List.of()).getCost();
        BigDecimal rate = in == null ? cost : cost.divide(BigDecimal.valueOf(nights), 2, RoundingMode.HALF_UP);
        String total = in == null ? "" : money(cost)
                + " for " + nights + (nights == 1 ? " night" : " nights");
        return t("room-card", "photo", photo(room), "type", title(type.name()), "number", room.getNumber(),
                "blurb", BLURBS.getOrDefault(type.name(), "Comfortable room."),
                "description", switch (type.name()) {
                    case "STANDARD" -> "Уютный номер с кроватью queen-size, рабочим столом и видом на город. Подходит для спокойного отдыха или короткой деловой поездки.";
                    case "DELUXE" -> "Просторный номер с кроватью king-size, отдельной зоной отдыха и балконом. Подойдёт гостям, которым нужно больше пространства.";
                    default -> "Номер повышенной категории с отдельной гостиной, кроватью king-size и панорамным видом. Хороший вариант для длительного проживания.";
                }, "capacity", type.capacity(),
                "rateLabel", in == null ? "from" : nights > 1 ? "average" : "nightly rate",
                "season", seasonNote(in, out), "price", money(rate), "total", total, "link", link);
    }

    private Res login(Req r) {
        String next = r.get("next").startsWith("/") && !r.get("next").startsWith("//") ? r.get("next") : "";
        return users.authenticate(r.get("email"), r.raw("password"))
                .map(u -> redirect(!next.isEmpty() ? next : u.getRole() == Role.ADMIN ? "/admin" : "/")
                        .withCookie(server.startSession(u.getId())))
                .orElseGet(() -> redirect("/login?next=" + enc(next), "error", "Wrong email or password"));
    }

    private Res register(Req r) {
        try {
            Guest user = users.register(r.need("name"), r.need("email"), r.get("phone"), r.raw("password"));
            return redirect("/", "ok", "Welcome to Staylo, " + user.getName() + "!").withCookie(server.startSession(user.getId()));
        } catch (RuntimeException e) {
            return redirect("/register", "error", message(e));
        }
    }

    // -------------------------------------------------------------- guest pages

    private Res bookPage(Req r) {
        try {
            Room room = findRoom(r.need("room"));
            LocalDate in = r.get("checkIn").isEmpty() ? LocalDate.now().plusDays(1) : LocalDate.parse(r.get("checkIn"));
            LocalDate out = r.get("checkOut").isEmpty() ? in.plusDays(2) : LocalDate.parse(r.get("checkOut"));
            List<Long> picked = r.all("service").stream().map(Long::parseLong).toList();
            PricedItem quote = bookings.quote(room, in, out, picked); // Pattern: Decorator chain
            boolean free = rooms.findAvailable(in, out).stream().anyMatch(x -> x.getId().equals(room.getId()));
            long nights = ChronoUnit.DAYS.between(in, out);

            String extras = bookings.listServices().stream().map(s -> t("extra", "id", s.id(), "name", s.name(),
                    "price", money(s.price()) + (s.billing() == BillingType.PER_NIGHT ? " / night" : " / stay"),
                    "checked", picked.contains(s.id()) ? "checked" : "")).collect(Collectors.joining());
            return page(r, "Booking", t("book", "room", room.getId(), "checkIn", in, "checkOut", out, "extras", extras,
                    "photo", photo(room), "type", title(room.getType().name()),
                    "number", room.getNumber(), "nights", nights + (nights == 1 ? " night" : " nights"),
                    "season", seasonNote(in, out), "details", quote.getDescription(), "total", money(quote.getCost()),
                    "warning", free ? "" : t("flash", "kind", "error", "text", "This room is not available for these dates."),
                    "disabled", free ? "" : "disabled"));
        } catch (RuntimeException e) {
            boolean retry = r.get("error").isEmpty() && !r.get("room").isEmpty(); // never redirect in a loop
            return redirect(retry ? "/book?room=" + enc(r.get("room")) : "/", "error", message(e));
        }
    }

    private Res book(Req r) {
        String back = "/book?room=" + enc(r.get("room")) + "&checkIn=" + enc(r.get("checkIn"))
                + "&checkOut=" + enc(r.get("checkOut"))
                + r.all("service").stream().map(s -> "&service=" + enc(s)).collect(Collectors.joining());
        try {
            Reservation res = bookings.book(r.user().getId(), Long.parseLong(r.need("room")),
                    LocalDate.parse(r.need("checkIn")), LocalDate.parse(r.need("checkOut")),
                    r.all("service").stream().map(Long::parseLong).toList());
            return redirect("/payment/" + res.getId(), "ok", "Reservation created. Complete the demo payment below.");
        } catch (RuntimeException e) {
            return redirect(back, "error", message(e));
        }
    }

    private Res trips(Req r) {
        Map<Long, Room> byId = rooms.list().stream().collect(Collectors.toMap(Room::getId, x -> x));
        List<Reservation> mine = new ArrayList<>(bookings.listByGuest(r.user().getId()));
        Collections.reverse(mine);
        String items = mine.stream().map(x -> {
            Room room = byId.get(x.getRoomId());
            boolean open = x.getStatus() == ReservationStatus.PENDING || x.getStatus() == ReservationStatus.CONFIRMED;
            return t("trip", "photo", photo(room), "id", x.getId(),
                    "type", room == null ? "Room" : title(room.getType().name()), "number", room == null ? "?" : room.getNumber(),
                    "badge", badge(x.getStatus()), "checkIn", x.getCheckIn(), "checkOut", x.getCheckOut(), "nights", x.getNights(),
                    "extras", x.getServices().isEmpty() ? "none" : x.getServices().stream().map(s -> s.name()).collect(Collectors.joining(", ")),
                    "total", money(x.getTotalPrice()), "payment", features.paymentStatus(x.getId()),
                    "action", (open ? button("/trips/" + x.getId() + "/cancel", "Cancel booking", "danger") : "")
                    + (features.paymentStatus(x.getId()).equals("PAID") ? "" :
                    "<a class=\"btn sm\" href=\"/payment/" + x.getId() + "\">Pay</a>")
                    + (x.getStatus() == ReservationStatus.CHECKED_OUT && !features.hasReview(x.getId(), r.user().getId())
                    ? "<a class=\"btn sm\" href=\"/reviews?reservation=" + x.getId() + "\">Leave a review</a>" : ""));
        }).collect(Collectors.joining());
        return page(r, "My trips", t("trips", "items", items.isEmpty()
                ? t("empty", "text", "No trips yet. Pick a room on the home page and it will show up here.") : items));
    }

    private Res paymentPage(Req r) {
        long id = r.id(0);
        Reservation reservation = bookings.get(id);
        if (reservation.getGuestId() != r.user().getId()) return error(r,403,"This is not your reservation.");
        String status = features.paymentStatus(id);
        String content = t("payment", "id", id, "total", money(reservation.getTotalPrice()),
                "status", status, "paid", status.equals("PAID") ? "disabled" : "");
        return page(r,"Online payment",content);
    }

    private Res payDemo(Req r) {
        long id = r.id(0);
        return act("/payment/" + id, () -> {
            String method = r.get("method");
            if (!List.of("Bank card (demo)", "Kaspi (demo)").contains(method))
                throw new IllegalArgumentException("Choose a payment method");
            features.markPaid(id,r.user().getId(),method);
            return "Demo payment completed. No real money was charged.";
        });
    }

    private Res reviewsPage(Req r) {
        String form = "";
        if (!r.get("reservation").isEmpty() && r.user()!=null) {
            long id = Long.parseLong(r.get("reservation"));
            Reservation reservation = bookings.get(id);
            if (reservation.getGuestId()!=r.user().getId()) return error(r,403,"This is not your reservation.");
            if (reservation.getStatus()!=ReservationStatus.CHECKED_OUT) return error(r,400,"Reviews are available after check-out.");
            if (features.hasReview(id,r.user().getId())) return error(r,400,"You have already reviewed this stay.");
            form = t("review-form","id",id);
        }
        String rows = features.reviews().stream().map(x -> t("review-item","name",x.guest(),
                "stars","★".repeat(x.rating())+"☆".repeat(5-x.rating()),"comment",x.comment(),"date",x.date())).collect(Collectors.joining());
        return page(r,"Guest reviews",form + t("reviews","items",rows.isEmpty()?t("empty","text","No reviews yet. Be the first to share your experience.") : rows));
    }

    private Res addReview(Req r) {
        long id=Long.parseLong(r.need("reservation"));
        return act("/reviews",()->{
            features.addReview(id,r.user().getId(),Integer.parseInt(r.need("rating")),r.need("comment"));
            return "Thank you! Your review has been published.";
        });
    }

    private Res cancelTrip(Req r) {
        return act("/trips", () -> {
            if (bookings.get(r.id(0)).getGuestId() != r.user().getId()) {
                throw new IllegalArgumentException("This is not your reservation");
            }
            bookings.cancel(r.id(0)); // Pattern: State (illegal transitions throw)
            return "Reservation #" + r.id(0) + " cancelled";
        });
    }

    // -------------------------------------------------------------- admin pages

    private Res adminHome(Req r) {
        List<Reservation> all = bookings.list();
        BigDecimal revenue = all.stream().filter(x -> x.getStatus() != ReservationStatus.CANCELLED)
                .map(Reservation::getTotalPrice).reduce(BigDecimal.ZERO, BigDecimal::add);
        long active = all.stream().filter(x -> x.getStatus() == ReservationStatus.CONFIRMED
                || x.getStatus() == ReservationStatus.CHECKED_IN).count();
        String options = modes.entrySet().stream().map(e -> "<option value=\"" + e.getKey() + "\""
                + (e.getValue().getClass() == bookings.getPricingStrategy().getClass() ? " selected" : "") + ">"
                + esc(e.getValue().name()) + "</option>").collect(Collectors.joining());
        String lines = feed.latest(10).stream().map(s -> "<li>" + esc(s) + "</li>").collect(Collectors.joining());
        return adminPage(r, 0, t("admin-home", "users", users.list().size(), "rooms", rooms.list().size(),
                "reservations", all.size(), "active", active, "revenue", money(revenue), "modes", options,
                "feed", lines.isEmpty() ? "<li class=\"muted\">Nothing yet.</li>" : lines));
    }

    private Res setPricing(Req r) {
        return act("/admin", () -> {
            PricingStrategy strategy = modes.get(r.get("mode"));
            if (strategy == null) throw new IllegalArgumentException("Unknown pricing mode");
            bookings.setPricingStrategy(strategy);
            return "Pricing mode: " + strategy.name();
        });
    }

    private Res adminReservations(Req r) {
        Map<Long, Guest> guests = users.list().stream().collect(Collectors.toMap(Guest::getId, g -> g));
        List<Reservation> all = new ArrayList<>(bookings.list());
        Collections.reverse(all);
        String rows = all.stream().map(x -> t("res-row", "id", x.getId(),
                "guest", guests.containsKey(x.getGuestId()) ? guests.get(x.getGuestId()).getName() : "(deleted)",
                "room", x.getRoomId(), "checkIn", x.getCheckIn(), "checkOut", x.getCheckOut(),
                "total", money(x.getTotalPrice()), "badge", badge(x.getStatus()), "actions", actions(x)))
                .collect(Collectors.joining());
        return adminPage(r, 1, table(rows, "#", "Guest", "Room", "Stay", "Total", "Status", "Actions"));
    }

    /** Buttons mirror the transitions allowed by the State classes. */
    private String actions(Reservation x) {
        String base = "/admin/reservations/" + x.getId() + "/";
        String cancel = button(base + "cancel", "Cancel", "danger");
        return switch (x.getStatus()) {
            case PENDING -> button(base + "confirm", "Confirm", "primary") + cancel;
            case CONFIRMED -> button(base + "check-in", "Check in", "primary") + cancel;
            case CHECKED_IN -> button(base + "check-out", "Check out", "primary");
            default -> button(base + "delete", "Delete", "danger");
        };
    }

    private Res reservationAction(Req r) {
        return act("/admin/reservations", () -> {
            switch (r.vars().get(1)) {
                case "confirm" -> bookings.confirm(r.id(0)); // each call is a State transition
                case "check-in" -> bookings.checkIn(r.id(0));
                case "check-out" -> bookings.checkOut(r.id(0));
                case "cancel" -> bookings.cancel(r.id(0));
                default -> bookings.delete(r.id(0));
            }
            return "Reservation #" + r.id(0) + ": " + r.vars().get(1) + " done";
        });
    }

    private Res adminRooms(Req r) {
        String types = rooms.availableTypes().stream().map(s -> "<option>" + esc(s) + "</option>").collect(Collectors.joining());
        String rows = rooms.list().stream().map(x -> t("room-row", "number", x.getNumber(), "type", title(x.getType().name()),
                "capacity", x.getType().capacity(), "price", money(x.getType().basePrice()),
                "actions", button("/admin/rooms/" + x.getId() + "/delete", "Delete", "danger"))).collect(Collectors.joining());
        return adminPage(r, 2, t("room-form", "types", types) + table(rows, "Number", "Type", "Capacity", "Price / night", "Actions"));
    }

    private Res adminUsers(Req r) {
        String rows = users.list().stream().map(u -> t("user-row", "name", u.getName(), "email", u.getEmail(), "phone", u.getPhone(),
                "badge", t("badge", "cls", "role-" + u.getRole().name().toLowerCase(), "text", u.getRole()),
                "actions", u.getId().equals(r.user().getId()) ? "" : button("/admin/users/" + u.getId() + "/delete", "Delete", "danger")))
                .collect(Collectors.joining());
        return adminPage(r, 3, table(rows, "Name", "Email", "Phone", "Role", "Actions"));
    }

    private Res adminPage(Req r, int active, String content) {
        String[][] tabs = {{"Overview", "/admin"}, {"Reservations", "/admin/reservations"}, {"Rooms", "/admin/rooms"}, {"Users", "/admin/users"}};
        String nav = IntStream.range(0, tabs.length).mapToObj(i -> t("tab", "url", tabs[i][1], "label", tabs[i][0],
                "cls", i == active ? "active" : "")).collect(Collectors.joining());
        return page(r, "Admin", "<nav class=\"tabs\">" + nav + "</nav>" + content);
    }

    private String table(String rows, String... columns) {
        String head = Arrays.stream(columns).map(c -> "<th>" + esc(c) + "</th>").collect(Collectors.joining());
        return t("table", "head", head, "rows", rows.isEmpty() ? "<tr><td class=\"muted\">Nothing here yet.</td></tr>" : rows);
    }

    // ------------------------------------------------------------------ helpers

    Res error(Req r, int status, String message) {
        return Res.html(status, render(r, "Oops", t("error", "status", status, "message", message), ""));
    }

    private Res page(Req r, String title, String content) {
        return Res.html(200, render(r, title, content, ""));
    }

    private String render(Req r, String title, String content, String hero) {
        String nav = r.user() == null ? t("nav-anon") : t("nav-user", "name", r.user().getName(),
                "admin", r.user().getRole() == Role.ADMIN ? t("nav-admin") : "");
        return t("layout", "title", title, "nav", nav, "hero", hero, "content", content,
                "flash", flash(r, "ok") + flash(r, "error"));
    }

    private String flash(Req r, String kind) {
        return r.get(kind).isEmpty() ? "" : t("flash", "kind", kind, "text", r.get(kind));
    }

    private Function<Req, Res> member(Function<Req, Res> handler) {
        return r -> r.user() == null ? redirect("/login?next=" + enc(r.url()), "error", "Please sign in first") : handler.apply(r);
    }

    private Function<Req, Res> admin(Function<Req, Res> handler) {
        return member(r -> r.user().getRole() == Role.ADMIN ? handler.apply(r)
                : error(r, 403, "This area is for administrators only."));
    }

    /** Runs an action, then redirects with a green or red message (Post/Redirect/Get). */
    private Res act(String back, Supplier<String> action) {
        try {
            return redirect(back, "ok", action.get());
        } catch (RuntimeException e) {
            return redirect(back, "error", message(e));
        }
    }

    private Room findRoom(String id) {
        return rooms.list().stream().filter(x -> String.valueOf(x.getId()).equals(id)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Room not found"));
    }

    private String button(String url, String label, String style) {
        return t("btn", "url", url, "label", label, "style", style,
                "confirm", style.equals("danger") ? "return confirm('Are you sure?')" : "return true");
    }

    private String badge(ReservationStatus status) {
        return t("badge", "cls", "s-" + status.name().toLowerCase().replace('_', '-'), "text", status.name().replace('_', ' '));
    }

    private static Res redirect(String url) { return Res.redirect(url); }

    private static Res redirect(String url, String key, String text) {
        return Res.redirect(url + (url.contains("?") ? "&" : "?") + key + "=" + enc(text));
    }

    private static String message(RuntimeException e) {
        if (e instanceof DateTimeParseException) return "Please enter valid dates";
        if (e instanceof NumberFormatException) return "Please enter a valid number";
        if (e instanceof DataAccessException && e.getCause() != null) {
            String cause = String.valueOf(e.getCause().getMessage()).toUpperCase();
            if (cause.contains("FOREIGN KEY")) return e.getMessage() + ": it is still used by other records";
            if (cause.contains("UNIQUE")) return e.getMessage() + ": this value already exists";
        }
        return e.getMessage() == null ? "Something went wrong" : e.getMessage();
    }

    private static String money(BigDecimal value) { return "$" + value.setScale(2, RoundingMode.HALF_UP); }

    private static String title(String s) { return s.isEmpty() ? s : s.charAt(0) + s.substring(1).toLowerCase(); }

    private static String enc(String s) { return URLEncoder.encode(s, StandardCharsets.UTF_8); }

    /** HTML-escapes text for element content and quoted attribute values. */
    static String esc(Object value) {
        return String.valueOf(value).replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }

    // ---------------------------------------------------------------- templates

    /** Fills a template: {{x}} is escaped, {{{x}}} is inserted as is. Arguments are name, value pairs. */
    private String t(String name, Object... pairs) {
        Map<String, String> vars = new HashMap<>();
        for (int i = 0; i < pairs.length; i += 2) vars.put((String) pairs[i], String.valueOf(pairs[i + 1]));
        Matcher m = SLOT.matcher(templates.get(name));
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            boolean raw = m.group(1) != null;
            String value = vars.getOrDefault(raw ? m.group(1) : m.group(2), "");
            m.appendReplacement(out, Matcher.quoteReplacement(raw ? value : esc(value)));
        }
        return m.appendTail(out).toString();
    }

    private void loadTemplates() {
        String all = new String(resource("/templates.html"), StandardCharsets.UTF_8);
        Matcher m = Pattern.compile("<!--@([\\w-]+)-->").matcher(all);
        String name = null;
        int start = 0;
        while (m.find()) {
            if (name != null) templates.put(name, all.substring(start, m.start()).strip());
            name = m.group(1);
            start = m.end();
        }
        if (name != null) templates.put(name, all.substring(start).strip());
    }

    private static byte[] resource(String path) {
        try (InputStream in = Site.class.getResourceAsStream(path)) {
            if (in == null) throw new IllegalStateException(path + " not found on the classpath");
            return in.readAllBytes();
        } catch (IOException e) {
            throw new IllegalStateException("Could not read " + path, e);
        }
    }
}
