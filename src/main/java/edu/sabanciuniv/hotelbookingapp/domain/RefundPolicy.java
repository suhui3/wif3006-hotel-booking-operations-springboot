package edu.sabanciuniv.hotelbookingapp.domain;

import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatusTrigger;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * What a guest gets back when a booking is cancelled (UC-13). A customer gets a full refund until 2 days before
 * check-in, and nothing after that. A cancellation by the hotel always gives a full refund. Whether a booking can still
 * be cancelled is in {@link BookingStatusRules}. Plain Java, so the same class can be used in the OSGi version.
 */
public class RefundPolicy {

    private static final int FREE_CANCELLATION_DAYS = 2;

    public LocalDate lastFreeDay(LocalDate checkinDate) {
        return checkinDate.minusDays(FREE_CANCELLATION_DAYS);
    }

    public boolean isFree(LocalDate checkinDate, LocalDate today) {
        return !today.isAfter(lastFreeDay(checkinDate));
    }

    public BigDecimal refundFor(BigDecimal amountPaid, BookingStatusTrigger cancelledBy, LocalDate checkinDate, LocalDate today) {
        boolean free = cancelledBy == BookingStatusTrigger.MANAGER || isFree(checkinDate, today);
        return free ? amountPaid : BigDecimal.ZERO;
    }

}
