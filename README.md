# Hotel Booking & Operations System

A group project for WIF3006 Component Based Software Engineering. It extends [HotelBookingApp](https://github.com/kayaalpkoker/spring-mvc-hotel-booking), a Java and Spring Boot hotel booking web app with a Thymeleaf frontend that follows the Model-View-Controller (MVC) pattern.

The project is built twice: first in Spring Boot, then as OSGi bundles.

## Existing Features (Base Application)

- **User Registration & Management**: Users can register, login, and manage their profiles. Various data validations (e.g. strong password requirement) have been implemented.
- **Hotel Management**: Hotel managers can add/edit hotels, specifying details (e.g. name, address, room counts, prices) in a single interface.
- **Hotel Search**: Enables customers to search for available hotels based on location and check-in/check-out dates.
- **Hotel Listing**: Displays a list of available hotels with relevant details such as name, available room counts, and prices.
- **Hotel Details**: Provides in-depth information on hotels, including name, address, room availability, pricing, and an interactive map leveraging the Nominatim geocoding API and Leaflet library.
- **Room Booking**: Customers can select the desired number of rooms and get redirected to payment for finalizing the reservation.
- **Payment Processing**: Secure credit card payment with validations like Luhn checks and custom validators for expiry dates and CVV. (No third-party payment gateways are implemented.)
- **Booking Management**: Customers and hotel managers can view their bookings through the dashboard.
- **Admin Panel**: Allows administrators to manage users, hotels, rooms, and bookings.
- **Responsive Design**: The app is optimized for various devices including desktops, tablets, and smartphones.

## Proposed Modifications

These are **planned**. Module 2 is built; the others are not all built yet. **Modified** changes an existing feature; **New** adds one.

### Module 1: Guest Accounts & Loyalty

- **Modified:** deactivate or reactivate an account instead of permanently deleting it.
- **New:** reset a forgotten password (simulated email).
- **New:** earn loyalty points for each completed stay.
- **New:** redeem points for a discount at payment.
- **New:** automatic loyalty tier upgrade (Silver, Gold) based on points.

### Module 2: Room Inventory & Dynamic Pricing

- **Modified:** numbered rooms, with availability calculated per night as total rooms minus out-of-order rooms minus booked rooms.
- **Modified:** dynamic pricing (peak-season rate, weekend surcharge, long-stay discount for 7 or more nights) with a per-night price breakdown.
- **New:** block a room as out of order for a date range, rejecting blocks that clash with existing bookings or a checked-in guest.
- **New:** suggest a higher room type, with the price difference, when the requested type is sold out.
- **New:** monthly occupancy report with occupancy rate, average daily rate (ADR) and revenue per available room (RevPAR).

### Module 3: Reservation & Billing

- **Modified:** booking status (Confirmed, Checked-in, Checked-out, Cancelled, No-show).
- **Modified:** simulated FPX and e-wallet payment alongside card payment.
- **New:** cancel a booking with a refund rule.
- **New:** itemised bill and receipt.
- **New:** mark bookings as no-show when the guest does not check in.

### Module 4: Front Desk & Housekeeping

- **Modified:** a front-desk view of today's arrivals and departures, for a new Hotel Staff role.
- **New:** check in a guest and assign a room number.
- **New:** check out a guest, settle the bill and mark the room Dirty.
- **New:** room status board (Clean, Dirty, Occupied, Out of Order).
- **New:** mark rooms as cleaned.

### Module 5: Guest Experience & Reviews

- **Modified:** sort and filter search results by price and rating.
- **Modified:** show reviews and the average rating on the hotel details page.
- **New:** post-stay review, one per stay, within 30 days of check-out.
- **New:** guest service requests (towels, repairs) with status tracking.
- **New:** "Recommended" ranking using a rating weighted by the number of reviews.

## Technology Stack

- **Backend**:
  - Java 17
  - Spring Boot 3.1.1
  - MVC Architecture (Spring Web MVC 6.0.10)
- **Frontend**:
  - Thymeleaf 3.1.1
  - Bootstrap 5.3.0
  - Bootstrap Icons 1.10.5
  - jQuery 3.7.0
  - jQuery-UI 1.13.2
  - Leaflet 1.9.4 (interactive maps)
- **Database**:
  - MySQL
- **Security**:
  - Spring Security 6.1.1 (authentication and authorization)
- **Other Tools**:
  - Lombok (boilerplate code reduction)
  - Thymeleaf extras and layout dialect (enhanced UI functionality)

## Getting Started

We use MySQL. Each team member runs their own local database with the same settings, not a shared one.

### Prerequisites

- JDK 17
- Docker Desktop (running)

Maven does not need to be installed, because the project includes the Maven wrapper.

### 1. Clone the repository

```sh
git clone https://github.com/suhui3/wif3006-hotel-booking-operations-springboot.git
cd wif3006-hotel-booking-operations-springboot
```

### 2. Create the database (first time only)

```sh
docker run --name hotel-mysql -e MYSQL_ROOT_PASSWORD=root1234 -p 3306:3306 -d mysql:8.4
```

Wait about 30 seconds for MySQL to initialise. Next time, run `docker start hotel-mysql` instead.

### 3. Run the application

macOS:

```sh
export JAVA_HOME=$(/usr/libexec/java_home -v 17)
./mvnw spring-boot:run
```

Windows (PowerShell, with `JAVA_HOME` pointing to JDK 17):

```sh
.\mvnw.cmd spring-boot:run
```

### 4. Open the application

Go to http://localhost:8080 and log in with one of these test accounts. The password is `1` except for `loyalty@hotel.com`, which uses `demo123`.

| Role | Email |
|---|---|
| Admin | `admin@hotel.com` |
| Customer | `customer1@hotel.com` |
| Customer with demo bookings | `customer2@hotel.com` |
| Silver customer with 500 points | `loyalty@hotel.com` |
| Hotel manager (Istanbul hotels) | `manager1@hotel.com` |
| Hotel manager (Berlin hotels) | `manager2@hotel.com` |
| Hotel staff (Camel Boutique Hotel Berlin) | `staff1@hotel.com`, `staff2@hotel.com` |
| Hotel staff (Hotel Adlon Kempinski Berlin) | `staff3@hotel.com` |
| Hotel staff (The Ritz-Carlton Berlin) | `staff4@hotel.com` |
| Hotel staff (InterContinental Berlin) | `staff5@hotel.com` |
| Hotel staff (Swissotel The Bosphorus Istanbul) | `staff6@hotel.com` |
| Hotel staff (Four Seasons Hotel Istanbul) | `staff7@hotel.com` |
| Hotel staff (Ciragan Palace Kempinski Istanbul) | `staff8@hotel.com` |

### 5. Demo data for Module 2

Log in as `manager2@hotel.com` and use **Camel Boutique Hotel Berlin**, a small hotel made for the demo. "Next month" and "last month" are counted from the day the database was created, so reset the database shortly before a demo.

| When | What is there | Shows |
|---|---|---|
| Always | 20% weekend surcharge, 10% long-stay discount | UC-07 |
| 10th to 13th of next month | Single rooms sold out, room 201 out of order, 2 double rooms left | UC-06, UC-08, UC-09 |
| 16th to 18th of next month | Both deluxe rooms booked, so blocking room 301 or 302 is rejected | UC-08 |
| 18th to 24th of next month | Peak season, +30% | UC-07 |
| Last month and next month | Bookings with stored night prices | UC-10 |

### 6. Demo data for Module 4

Log in as `staff1@hotel.com` or `staff2@hotel.com`. Both work at **Camel Boutique Hotel Berlin**, where rooms 102, 203 and 301 start as Dirty (UC-19 and UC-20). To show a room as Out of Order, log in as `manager2@hotel.com` and block it from today.

For arrivals and departures (UC-16 to UC-18), log in as `staff8@hotel.com`, who works at **Ciragan Palace Kempinski Istanbul**. The dates are counted from the day the database was created, so reset the database on the day of a demo.

| When | What is there | Shows |
|---|---|---|
| Today | Aisha Rahman arrives (1 room), Daniel Lee arrives (2 rooms) | UC-16, UC-17 |
| Today | Priya Nair leaves room 205 | UC-16, UC-18 |
| Yesterday | Marco Rossi should have left room 301 | UC-16 (Overdue), UC-18 |
| Tomorrow | Aisha Rahman arrives again (1 suite) | UC-16 (another date) |

### 7. Demo data for Module 3

At checkout, choose card, FPX or e-wallet (UC-12). Nothing is really charged. These values show each result:

| Method | Accepted | Declined |
|---|---|---|
| Card | `4111 1111 1111 1111`, any future expiry date and CVC | `4000 0000 0000 0002` |
| FPX | Any bank in the list | Test bank (always declines) |
| E-wallet | A phone number such as `0123456789` | `0100000000` |

A declined payment is saved as Failed in the `payment` table, without a booking.

Log in as `manager1@hotel.com`. `customer1@hotel.com` has one booking in each status at **Swissotel The Bosphorus Istanbul** (UC-11). The dates are counted from the day the database was created.

To cancel a booking as a customer (UC-13), log in as `customer1@hotel.com`, open a Confirmed booking and choose Cancel booking. The one with check-in in 5 days gives a full refund. The one with check-in tomorrow can be cancelled without a refund, because free cancellation ends 2 days before check-in. A manager can also cancel before the check-in date, always with a full refund.

One more Confirmed booking had its check-in yesterday. Mark it as no-show on its page, or let the daily job do it (UC-15). The job runs at 12:00. To run it every minute for a demo, start the app with this environment variable:

```sh
BOOKING_NOSHOW_CRON="0 * * * * ?" ./mvnw spring-boot:run
```

## Team Rules

- After pulling changes to models, enums or seed data, check the PR for any database reset requirements. Module 1 upgrades existing schemas in place. Use a fresh database if you want the new loyalty demo account, which is seeded only on first startup.
- FPX and e-wallet payments (UC-12) need a database reset, because MySQL does not update these two columns by itself. To keep your data instead, run this once in the `hotel_booking` database:

  ```sql
  ALTER TABLE payment MODIFY booking_id BIGINT NULL,
    MODIFY payment_method ENUM('CREDIT_CARD','DEBIT_CARD','PAYPAL','FPX','E_WALLET') NOT NULL;
  ```

- To reset a disposable demo database, run `docker rm -f hotel-mysql` and create it again using step 2. This deletes your local database.
- Put any data needed for testing or the demo in `TestDataInitializer`, not only in your own database.
- Don't commit personal settings in `application.properties`. If your password or port differs, use the `SPRING_DATASOURCE_PASSWORD` or `SPRING_DATASOURCE_URL` environment variables.
- Follow the "Proposed Design Spring Boot" tab in the team's project document.
- Pull `main` every day or two and keep pull requests small.

## Screenshots

tbd

## Contribution

Pull requests are welcome. For significant changes, kindly open an issue first to discuss the proposed modification.

## License

MIT License. Refer to `LICENSE` for more details.
