package edu.sabanciuniv.hotelbookingapp.domain;

import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReviewEligibilityTest {

    private static final LocalDate TODAY = LocalDate.of(2027, 1, 31);

    private final ReviewEligibility reviewEligibility = new ReviewEligibility();

    @Test
    void thirtyDaysAfterCheckOutIsAcceptedAndThirtyOneIsRejected() {
        assertNull(problem(BookingStatus.CHECKED_OUT, TODAY, TODAY.minusDays(30).atTime(23, 59), false));
        assertTrue(problem(BookingStatus.CHECKED_OUT, TODAY, TODAY.minusDays(31).atTime(0, 0), false).contains("30-day"));
    }

    @Test
    void theBookedCheckOutDateIsUsedOnlyWithoutAnActualOne() {
        // Left early: the booked date is recent, but the actual one is too long ago
        assertNotNull(problem(BookingStatus.CHECKED_OUT, TODAY.minusDays(20), TODAY.minusDays(40).atTime(11, 0), false));
        assertNull(problem(BookingStatus.CHECKED_OUT, TODAY.minusDays(30), null, false));
        assertNotNull(problem(BookingStatus.CHECKED_OUT, TODAY.minusDays(31), null, false));
    }

    @ParameterizedTest
    @EnumSource(value = BookingStatus.class, mode = EnumSource.Mode.EXCLUDE, names = "CHECKED_OUT")
    void onlyACheckedOutStayCanBeReviewed(BookingStatus status) {
        assertTrue(problem(status, TODAY, null, false).contains("after"));
    }

    @Test
    void aStayCanBeReviewedOnce() {
        assertTrue(problem(BookingStatus.CHECKED_OUT, TODAY, null, true).contains("already"));
    }

    private String problem(BookingStatus status, LocalDate checkoutDate, LocalDateTime checkedOutAt, boolean alreadyReviewed) {
        return reviewEligibility.findProblem(status, checkoutDate, checkedOutAt, alreadyReviewed, TODAY);
    }

}
