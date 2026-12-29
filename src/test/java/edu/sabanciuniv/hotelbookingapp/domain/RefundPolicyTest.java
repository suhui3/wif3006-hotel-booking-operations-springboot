package edu.sabanciuniv.hotelbookingapp.domain;

import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatusTrigger;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatusTrigger.CUSTOMER;
import static edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatusTrigger.MANAGER;
import static org.junit.jupiter.api.Assertions.assertEquals;

class RefundPolicyTest {

    private static final LocalDate CHECKIN = LocalDate.of(2027, 3, 1);
    private static final BigDecimal PAID = new BigDecimal("300.00");

    private final RefundPolicy policy = new RefundPolicy();

    @Test
    void customerGetsAFullRefundUntilTwoDaysBeforeCheckin() {
        assertEquals(LocalDate.of(2027, 2, 27), policy.lastFreeDay(CHECKIN));
        assertEquals(PAID, refund(CUSTOMER, 5));
        assertEquals(PAID, refund(CUSTOMER, 2));
        assertEquals(BigDecimal.ZERO, refund(CUSTOMER, 1));
    }

    @Test
    void cancellationByTheHotelIsAlwaysRefunded() {
        assertEquals(PAID, refund(MANAGER, 5));
        assertEquals(PAID, refund(MANAGER, 1));
    }

    private BigDecimal refund(BookingStatusTrigger cancelledBy, int daysBeforeCheckin) {
        return policy.refundFor(PAID, cancelledBy, CHECKIN, CHECKIN.minusDays(daysBeforeCheckin));
    }

}
