package edu.sabanciuniv.hotelbookingapp.domain;

import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatusTrigger;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus.*;
import static edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatusTrigger.*;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * A stay of two nights. The day numbers count from the check-in date, so check-out is on day 2.
 */
class BookingStatusRulesTest {

    private static final LocalDate CHECKIN = LocalDate.of(2027, 1, 11);
    private static final LocalDate CHECKOUT = CHECKIN.plusDays(2);

    private final BookingStatusRules rules = new BookingStatusRules();

    @Test
    void finalStatusesCannotChange() {
        assertEquals("A checked-out booking cannot be changed to confirmed", error(CHECKED_OUT, CONFIRMED, MANAGER, 2));
        assertEquals("A cancelled booking cannot be changed to checked-in", error(CANCELLED, CHECKED_IN, STAFF, 0));
        assertEquals("This booking is already no-show", error(NO_SHOW, NO_SHOW, MANAGER, 0));
    }

    @Test
    void staffCheckInFromTheCheckinDateUntilTheDayBeforeCheckout() {
        String message = "Check-in is possible only from the check-in date until the day before check-out";
        assertEquals(message, error(CONFIRMED, CHECKED_IN, STAFF, -1));
        assertAllowed(CONFIRMED, CHECKED_IN, STAFF, 0);
        assertAllowed(CONFIRMED, CHECKED_IN, STAFF, 1);
        assertEquals(message, error(CONFIRMED, CHECKED_IN, STAFF, 2));
    }

    @Test
    void staffCheckOutOnAnyDay() {
        for (int day : new int[]{0, 1, 2, 3}) {
            assertAllowed(CHECKED_IN, CHECKED_OUT, STAFF, day);
        }
    }

    @Test
    void customerCancelsOnlyBeforeTheCheckinDate() {
        assertAllowed(CONFIRMED, CANCELLED, CUSTOMER, -1);
        assertEquals("A booking can be cancelled only before its check-in date", error(CONFIRMED, CANCELLED, CUSTOMER, 0));
    }

    @Test
    void managerMarksNoShowFromTheCheckinDateAndTheJobADayLater() {
        assertEquals("A booking can be marked as no-show only from its check-in date", error(CONFIRMED, NO_SHOW, MANAGER, -1));
        assertAllowed(CONFIRMED, NO_SHOW, MANAGER, 0);

        assertEquals("The check-in date has not passed yet", error(CONFIRMED, NO_SHOW, SCHEDULER, 0));
        assertAllowed(CONFIRMED, NO_SHOW, SCHEDULER, 1);
    }

    @Test
    void nobodyCanMakeTheChangesOfAnotherRole() {
        assertEquals("You are not allowed to change a booking to checked-in", error(CONFIRMED, CHECKED_IN, MANAGER, 0));
        assertEquals("You are not allowed to change a booking to checked-out", error(CHECKED_IN, CHECKED_OUT, MANAGER, 1));
        assertEquals("You are not allowed to change a booking to checked-in", error(CONFIRMED, CHECKED_IN, CUSTOMER, 0));
        assertEquals("You are not allowed to change a booking to no-show", error(CONFIRMED, NO_SHOW, CUSTOMER, 0));
        assertEquals("You are not allowed to change a booking to cancelled", error(CONFIRMED, CANCELLED, STAFF, -1));
        assertEquals("You are not allowed to change a booking to cancelled", error(CONFIRMED, CANCELLED, MANAGER, -1));
        assertEquals("You are not allowed to change a booking to cancelled", error(CONFIRMED, CANCELLED, SCHEDULER, -1));
    }

    @Test
    void managerSeesOnlyTheStatusesAllowedToday() {
        assertEquals(List.of(), allowedForManager(CONFIRMED, -1));
        assertEquals(List.of(NO_SHOW), allowedForManager(CONFIRMED, 0));
        for (BookingStatus status : List.of(CHECKED_IN, CHECKED_OUT, CANCELLED, NO_SHOW)) {
            assertEquals(List.of(), allowedForManager(status, 0));
        }
    }

    private List<BookingStatus> allowedForManager(BookingStatus from, int day) {
        return rules.allowedNextStatuses(from, MANAGER, CHECKIN, CHECKOUT, CHECKIN.plusDays(day));
    }

    private void assertAllowed(BookingStatus from, BookingStatus to, BookingStatusTrigger trigger, int day) {
        assertDoesNotThrow(() -> rules.checkChange(from, to, trigger, CHECKIN, CHECKOUT, CHECKIN.plusDays(day)));
    }

    private String error(BookingStatus from, BookingStatus to, BookingStatusTrigger trigger, int day) {
        return assertThrows(IllegalStateException.class,
                () -> rules.checkChange(from, to, trigger, CHECKIN, CHECKOUT, CHECKIN.plusDays(day))).getMessage();
    }

}
