# Staylo · Hotel Reservation System

Staylo is a Java web application for a single hotel. Guests search by date and party size, compare rates and book a room with optional services. Staff manage availability, pricing and the reservation lifecycle from an admin dashboard.

**Java 17** · **Maven** · **SQLite via JDBC** · **Server-rendered HTML and CSS** · **JUnit 5 and Mockito**

| Standard · up to 2 guests | Deluxe · up to 3 guests | Suite · up to 4 guests |
| :---: | :---: | :---: |
| ![Standard room with a desk and mountain view](src/main/resources/static/rooms/102.jpg) | ![Deluxe room with a balcony and seating area](src/main/resources/static/rooms/201.jpg) | ![Suite with a separate living area](src/main/resources/static/rooms/301.jpg) |
| **$50** base · **$65** summer | **$90** base · **$117** summer | **$150** base · **$195** summer |

Rates are per night in USD. The six rooms use locally stored, generated images for this academic demo.

[Quick start](#quick-start) · [Booking demo](#booking-demo) · [Design patterns](#design-patterns) · [Database](#database) · [Tests](#tests)

## Quick start

Use **JDK 17 or 21** and **Maven 3.9.x**. The first build needs internet access to download dependencies. SQLite runs inside the application.

1. [Download the ZIP](https://github.com/ymitajoo/staylo-hotel-reservation/archive/refs/heads/main.zip) and extract it, or clone the repository.
2. Open the directory containing [pom.xml](pom.xml). In IntelliJ IDEA, load the Maven project, select the JDK and run [Main.java](src/main/java/com/hotel/Main.java). From a terminal, run the following command instead.

   ```bash
   mvn compile exec:java
   ```

3. Open [localhost:8080](http://localhost:8080). On a fresh start, Staylo creates `hotel.db` in the working directory, initializes the schema and adds six rooms, three extra services and a demo administrator.

**Port already in use?** Stop the previous instance or run the command below and open [localhost:9090](http://localhost:9090). In IntelliJ, the equivalent VM option is `-Dhotel.port=9090`.

```bash
mvn "-Dhotel.port=9090" compile exec:java
```

| Role | Access | Actions |
| --- | --- | --- |
| Visitor | Open the home page | Search for rooms, read reviews and view the map and FAQ |
| Guest | Choose **Register** and create a test account | Reserve a room, simulate payment, manage trips and review a completed stay |
| Administrator | `admin@hotel.com` / `admin123` on a fresh database | Manage reservations, rooms and users, switch pricing rules and view notifications |

Use the demo credentials only in a local development environment.

## Booking demo

**Can one reservation include both regular and summer rates?** Yes. The system prices each night separately and excludes the check-out date.

1. Sign in as a guest. Search for **May 31 to June 2** in a year with an available Standard room. Keep the default seasonal pricing mode.
2. The search result shows **$57.50 per night on average** and **$115 for two nights**. Select **Reserve**, then add breakfast and an airport transfer.

   | Charge | Calculation | Amount |
   | --- | --- | ---: |
   | May 31 | Standard base rate | $50.00 |
   | June 1 | $50 × 1.30 | $65.00 |
   | Breakfast | $15 × 2 nights | $30.00 |
   | Airport transfer | $30 once per stay | $30.00 |
   | **Booking total** | | **$175.00** |

3. Confirm the booking and try the simulated payment. **My trips** shows payment status separately from reservation status. A payment leaves the reservation pending until an administrator confirms it.
4. In a private browser window, sign in as the administrator. Confirm the reservation, check the guest in and then check the guest out. Return to the guest window and refresh **My trips** to leave a review.

### Pricing rules

The administrator selects **one** active strategy. Seasonal and weekend surcharges do not stack. A change affects new quotes and bookings. Existing reservations retain their saved totals.

| Mode | Rule |
| --- | --- |
| Seasonal (startup default) | Add 30% for nights starting June 1 through August 31 |
| Weekend | Add 20% for Friday and Saturday nights |
| Regular | Use the base rate every night |

The [price calculator](src/main/java/com/hotel/pricing/PriceCalculator.java) applies extras after calculating the room charge. Breakfast is billed per night. The airport transfer ($30) and SPA ($60) are billed once per stay.

### Reservation lifecycle

```mermaid
stateDiagram-v2
    [*] --> PENDING
    PENDING --> CONFIRMED : Confirm
    CONFIRMED --> CHECKED_IN : Check in
    CHECKED_IN --> CHECKED_OUT : Check out
    PENDING --> CANCELLED : Cancel
    CONFIRMED --> CANCELLED : Cancel
    CHECKED_OUT --> [*]
    CANCELLED --> [*]
```

Each [state class](src/main/java/com/hotel/state) permits only its valid actions. For example, checking in a pending reservation raises an error and leaves the reservation unchanged.

## Design patterns

The project uses **seven Gang of Four (GoF) patterns** and the **Repository** pattern for data access.

| Pattern | Category | Implementation and purpose |
| --- | --- | --- |
| [Factory Method](src/main/java/com/hotel/factory/RoomCreator.java) | Creational | `createRoom()` validates the room number. Subclasses implement `createRoomType()` to supply the price and capacity. |
| [Builder](src/main/java/com/hotel/domain/ReservationBuilder.java) | Creational | Collects guest, room, dates, selected services and total before building a reservation. |
| [Singleton](src/main/java/com/hotel/db/DatabaseConnection.java) | Creational | Gives the application one shared SQLite connection. The entry point passes it to the repositories. |
| [Decorator](src/main/java/com/hotel/decorator) | Structural | Wraps a room stay with per-night or per-stay services. Each wrapper extends the description and price. |
| [Strategy](src/main/java/com/hotel/pricing) | Behavioral | Lets the administrator change the nightly pricing algorithm without changing the booking workflow. |
| [State](src/main/java/com/hotel/state) | Behavioral | Delegates reservation actions to the current state and rejects invalid transitions. |
| [Observer](src/main/java/com/hotel/observer) | Behavioral | Sends reservation events to the audit and simulated email observers. Both write to the admin feed. |

[Repository](src/main/java/com/hotel/repository) is a separate data access pattern. For example, [BookingService](src/main/java/com/hotel/service/BookingService.java) asks `ReservationRepository` whether dates overlap. [JdbcReservationRepository](src/main/java/com/hotel/repository/JdbcReservationRepository.java) implements the SQL query.

### How a booking moves through the application

[Site](src/main/java/com/hotel/web/Site.java) reads the form and calls `BookingService.book()`. The service checks the dates and room availability, calculates the total, builds the reservation and saves it. Only after the save does it publish the event to observers.

The [HTML templates](src/main/resources/templates.html) and [stylesheet](src/main/resources/static/style.css) define the interface. [WebServer](src/main/java/com/hotel/web/WebServer.java) handles HTTP routing and sessions using the JDK HTTP server.

### SOLID principles

| Principle | Example in Staylo |
| --- | --- |
| Single responsibility | `PriceCalculator` calculates quotes. `BookingService` coordinates bookings. JDBC repositories persist records. |
| Open/closed | A new rate rule can implement `PricingStrategy` and be registered in the admin selector without changing the calculator. |
| Liskov substitution | All pricing strategies accept a room type and a night and return a monetary rate under the same contract. |
| Interface segregation | Observers implement one callback. Room, guest and reservation repositories expose separate operations. |
| Dependency inversion | `BookingService` receives repository interfaces through its constructor. `Main` supplies the JDBC implementations. |

## Database

The [SQLite schema](src/main/resources/schema.sql) defines eight tables.

| Tables | Responsibility |
| --- | --- |
| `guests` | Guest and administrator accounts, roles and password hashes |
| `room_types`, `rooms` | Shared price and capacity for each type, plus numbered rooms |
| `reservations` | Guest, room, dates, lifecycle status and the total recorded at booking |
| `services`, `reservation_services` | Service prices, billing rules and the many-to-many link to reservations |
| `payments`, `reviews` | At most one demo payment record and one review per reservation |

## Tests

Run the suite from the project root.

```bash
mvn test
```

The current suite contains **62 tests**. Three useful starting points are listed below.

| Test | What it checks |
| --- | --- |
| [WebServerTest](src/test/java/com/hotel/WebServerTest.java) | HTTP requests, access control, room images and totals across both summer boundaries |
| [PriceCalculatorTest](src/test/java/com/hotel/PriceCalculatorTest.java) | Combining pricing strategies with per-night and per-stay extras |
| [BookingServiceTest](src/test/java/com/hotel/BookingServiceTest.java) | Overlapping reservations, status changes and observer events |

## Demo limitations

- The payment page simulates a card or Kaspi payment. It never transfers money. Email notifications appear in the admin feed.
- Sessions and the selected pricing mode are held in memory. Restarting signs users out and restores seasonal pricing. SQLite preserves bookings.
- The server processes requests sequentially and shares a single SQLite connection. This design suits a local classroom demo. Public deployment would require separate security and concurrency work.
