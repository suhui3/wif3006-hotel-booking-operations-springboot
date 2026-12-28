package edu.sabanciuniv.hotelbookingapp.domain;

import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatusTrigger;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

/**
 * Who may change a booking status, and when (design section 3.1). BookingStatus.canChangeTo has the allowed
 * changes. Plain Java, so the same class can be used in the OSGi version.
 */
public class BookingStatusRules {

    /**
     * @throws IllegalStateException if the change is not allowed. The message can be shown to the user.
     */
    public void checkChange(BookingStatus from, BookingStatus to, BookingStatusTrigger trigger,
                            LocalDate checkinDate, LocalDate checkoutDate, LocalDate today) {
        String error = findError(from, to, trigger, checkinDate, checkoutDate, today);
        if (error != null) {
            throw new IllegalStateException(error);
        }
    }

    public List<BookingStatus> allowedNextStatuses(BookingStatus from, BookingStatusTrigger trigger,
                                                   LocalDate checkinDate, LocalDate checkoutDate, LocalDate today) {
        return Arrays.stream(BookingStatus.values())
                .filter(to -> findError(from, to, trigger, checkinDate, checkoutDate, today) == null)
                .toList();
    }

    private String findError(BookingStatus from, BookingStatus to, BookingStatusTrigger trigger,
                             LocalDate checkinDate, LocalDate checkoutDate, LocalDate today) {
        if (from == to) {
            return "This booking is already " + label(to);
        }
        if (!from.canChangeTo(to)) {
            return "A " + label(from) + " booking cannot be changed to " + label(to);
        }
        if (!isAllowedFor(trigger, to)) {
            return "You are not allowed to change a booking to " + label(to);
        }
        return switch (to) {
            case CHECKED_IN -> today.isBefore(checkinDate) || !today.isBefore(checkoutDate)
                    ? "Check-in is possible only from the check-in date until the day before check-out" : null;
            case CANCELLED -> !today.isBefore(checkinDate)
                    ? "A booking can be cancelled only before its check-in date" : null;
            case NO_SHOW -> noShowError(trigger, checkinDate, today);
            default -> null;
        };
    }

    private boolean isAllowedFor(BookingStatusTrigger trigger, BookingStatus to) {
        return switch (trigger) {
            case CUSTOMER -> to == BookingStatus.CANCELLED;
            case STAFF -> to == BookingStatus.CHECKED_IN || to == BookingStatus.CHECKED_OUT;
            // Not CANCELLED: the guest would get no refund or points back. Add it with the refund of UC-13, if the
            // team decides that managers can cancel.
            case MANAGER -> to == BookingStatus.NO_SHOW;
            case SCHEDULER -> to == BookingStatus.NO_SHOW;
        };
    }

    // The manager can decide on the check-in date itself. The daily job waits until that date has passed.
    private String noShowError(BookingStatusTrigger trigger, LocalDate checkinDate, LocalDate today) {
        if (trigger == BookingStatusTrigger.SCHEDULER) {
            return today.isAfter(checkinDate) ? null : "The check-in date has not passed yet";
        }
        return today.isBefore(checkinDate) ? "A booking can be marked as no-show only from its check-in date" : null;
    }

    private String label(BookingStatus status) {
        return status.name().toLowerCase().replace('_', '-');
    }

}
