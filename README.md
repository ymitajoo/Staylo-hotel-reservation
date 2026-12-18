# Staylo - Hotel Reservation System

A small "mini Booking" site: guests search rooms, book them and manage their trips; an administrator runs the hotel.
Java 17 back end, server-rendered HTML + CSS, SQLite (JDBC), JUnit 5 + Mockito. No web framework.

## Run

```bash
mvn test                 # run all tests
mvn compile exec:java    # start the site, then open http://localhost:8080
```

Another port: `-Dhotel.port=9090`. The database file `hotel.db` is created next to the project on first start
(delete it to start from scratch). In IntelliJ IDEA just run `Main.main()`.


## Added features
 
- Seasonal pricing is active at startup. June through August nights cost 30% more. Search shows the average nightly rate and full room total. Admin pricing overrides last until restart.
- Six generated room images are bundled in src/main/resources/static/rooms. Replace the matching JPEG to use an actual photo.

- **Room details:** each room card shows a fuller description of Standard, Deluxe and Suite categories. Descriptions are sample content for this academic demo.
- **Guest reviews:** signed-in guests can publish one rating and comment after their reservation reaches `CHECKED_OUT`. Reviews are stored in SQLite and displayed on `/reviews`.
- **Online payment demo:** a booking opens `/payment/{id}`. The guest can select a demo bank-card or Kaspi option; payment status is stored in the `payments` table. **This is a simulator only: it does not connect to a bank and does not charge real money.** A real payment gateway requires a merchant account, provider SDK/API credentials, HTTPS and verified payment callbacks.
- **Hotel address and map:** the location section shows Bayzak Business Center, 52V Abay Avenue, Almaty, with an embedded Google map.
- **FAQ:** `/faq` contains answers about booking, payment, cancellation, reviews and location.

New database tables are created automatically on next startup: `reviews` and `payments`. Existing hotel.db data is preserved.

## Accounts

| Role | Sign in with | Can do |
|------|--------------|--------|
| Administrator | `admin@hotel.com` / `admin123` (created on first start) | everything below plus the **Admin** area: overview, all reservations (confirm, check in, check out, cancel, delete), rooms (add, delete), users, pricing mode, notifications |
| Guest | any account made on the **Register** page | search rooms, see the price breakdown, book, make a demo payment, see **My trips**, cancel own bookings, and review completed stays |
| Visitor | no account | browse and search rooms |

Passwords are stored as salted PBKDF2 hashes, sessions are random ids in an HttpOnly cookie, and every guest/admin page
is checked on the server (a guest gets 403 on admin pages and cannot touch someone else's reservation).

## Project layout

```
domain/      Guest (account + role), Room, Reservation, ReservationBuilder ...
state/       reservation life cycle                 pricing/    Strategy + PriceCalculator
decorator/   price of extras                        factory/    room creators
observer/    events + notification feed             security/   PasswordHasher
repository/  interfaces + JDBC implementations      db/         Singleton connection, schema loader
service/     GuestService, RoomService, BookingService (business rules)
web/         WebServer (HTTP, routing, sessions) + Site (all pages)
resources/   schema.sql, templates.html (all page HTML), static/style.css
```

## Design patterns (8)

| # | Type | Pattern | Where | Real problem it solves |
|---|------|---------|-------|------------------------|
| 1 | Creational | Factory Method | `factory/RoomCreator` + `Standard/Deluxe/SuiteRoomCreator` | Each room type has its own price and capacity; callers must not hard-code them. New type = new subclass. |
| 2 | Creational | Builder | `domain/ReservationBuilder` | Reservation has required and optional parts and must be consistent (dates). Also rebuilds objects from DB rows. |
| 3 | Creational | Singleton | `db/DatabaseConnection` | One shared SQLite connection (see below). |
| 4 | Structural | Decorator | `decorator/*` | Any combination of extras (breakfast, transfer, SPA) adds cost and description to the price without subclass explosion; the booking page shows the chain. |
| 5 | Structural | Repository | `repository/*` | All SQL is isolated; services depend on interfaces only. |
| 6 | Behavioral | Strategy | `pricing/*` | Price rules (regular, weekend, high season) are swappable at runtime by the admin. |
| 7 | Behavioral | State | `state/*`, `domain/Reservation` | Reservation life cycle; illegal transitions are impossible by construction. |
| 8 | Behavioral | Observer | `observer/*` | Email and audit log react to status changes without `BookingService` knowing them; the admin overview shows them live. |

Small labels in the UI (STRATEGY, OBSERVER, DECORATOR, FACTORY METHOD) point at where a pattern is used. Every pattern is also marked in the code with a `Pattern: ...` comment.

## SOLID: where to point

- **S**: services own business rules, `Jdbc*Repository` only persistence, `Site` only pages, `PriceCalculator` only prices.
- **O**: new pricing rule = new `PricingStrategy`; new room type = new `RoomCreator`; new reaction to events = new `ReservationObserver`; a new page = a new route in `Site`.
- **L**: any `PricingStrategy`, `ReservationState`, `PricedItem` or `ReservationObserver` can replace another.
- **I**: small interfaces (`ReservationObserver` has one method; repositories are split per entity).
- **D**: services receive repository *interfaces* through constructors; `Main` is the only place that knows the `Jdbc*` classes.

## Database

SQLite, schema in `src/main/resources/schema.sql`, 8 tables:

```
guests(id PK, name, email UNIQUE, phone, password_hash, role)         -- the accounts
room_types(id PK, name UNIQUE, base_price, capacity)
rooms(id PK, number UNIQUE, room_type_id FK -> room_types)
services(id PK, name UNIQUE, price, billing)
reservations(id PK, guest_id FK, room_id FK, check_in, check_out, status, total_price)
reservation_services(reservation_id FK, service_id FK, PK(reservation_id, service_id))\nreviews(id PK, reservation_id UNIQUE FK, guest_id FK, rating, comment, created_at)\npayments(id PK, reservation_id UNIQUE FK, guest_id FK, status, method, paid_at)
```

3NF: price and capacity depend on the room *type*, so they live in `room_types`; the many-to-many link between reservations and services has its own table. CRUD exists for guests, rooms, reservations and services. No SQL outside `repository/` and `db/`.

## Why a Singleton for the connection (and not a pool)

SQLite allows one writer at a time, so more connections give no speed-up and only cause "database is locked"; the site handles one request at a time on purpose. A pool (HikariCP) is the better choice with PostgreSQL/MySQL and concurrent users, but here it would add a dependency for no benefit. Only `Main` calls `getInstance()`; repositories get the `Connection` through their constructor and tests use their own in-memory connections.

## Tests

| Test class | Proves |
|------------|--------|
| `PricingStrategyTest`, `PriceCalculatorTest` | Strategy, Decorator |
| `ReservationStateTest` | State |
| `ReservationBuilderTest` | Builder |
| `RoomCreatorTest` | Factory Method |
| `ReservationObserverTest`, `NotificationFeedTest` | Observer |
| `DatabaseConnectionTest` | Singleton |
| `GuestRepositoryTest`, `ReservationRepositoryTest` | Repository (CRUD, joins, overlap query, cascade) |
| `PasswordHasherTest`, `GuestServiceTest` | Passwords, sign-up, sign-in, roles |
| `BookingServiceTest` | all patterns together |
| `WebServerTest` | the whole site over real HTTP: sign-in rules, booking, admin actions, escaping |

Every test gets a fresh in-memory database (`TestDb`).

## Limitations

- Money is shown in `$`; there is no payment step (guests "pay at the hotel").
- Sessions live in memory: restarting the server signs everybody out.
- No CSRF tokens (the session cookie is `SameSite=Lax`, which blocks cross-site form posts in modern browsers).
- Room photos are CSS gradients, not real pictures.
