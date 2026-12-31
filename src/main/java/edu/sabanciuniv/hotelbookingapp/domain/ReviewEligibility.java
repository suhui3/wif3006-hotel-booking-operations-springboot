package edu.sabanciuniv.hotelbookingapp.domain;

import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Whether a stay can be reviewed (UC-23): only after check-out, once, and at most 30 days after the actual check-out.
 * Plain Java, so the same class can be used in the OSGi version.
 */
public class ReviewEligibility {

    private static final int REVIEW_PERIOD_DAYS = 30;

    /**
     * Why the stay cannot be reviewed, or null if it can. The message can be shown to the user.
     *
     * @param checkedOutAt the actual check-out, or null for a booking from before it was recorded. The booked
     *                     check-out date is used then.
     */
    public String findProblem(BookingStatus status, LocalDate checkoutDate, LocalDateTime checkedOutAt,
                              boolean alreadyReviewed, LocalDate today) {
        if (alreadyReviewed) {
            return "You have already reviewed this stay.";
        }
        if (status != BookingStatus.CHECKED_OUT) {
            return "Reviews can be submitted after the booking has been checked out.";
        }
        if (today.isAfter(lastReviewDay(checkoutDate, checkedOutAt))) {
            return "The 30-day review period for this stay has ended.";
        }
        return null;
    }

    private LocalDate lastReviewDay(LocalDate checkoutDate, LocalDateTime checkedOutAt) {
        LocalDate checkedOutOn = checkedOutAt == null ? checkoutDate : checkedOutAt.toLocalDate();
        return checkedOutOn.plusDays(REVIEW_PERIOD_DAYS);
    }

}
