package edu.sabanciuniv.hotelbookingapp.domain;

import edu.sabanciuniv.hotelbookingapp.model.dto.BillDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.BookingDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.NightPriceDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.PaymentDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BillCalculatorTest {

    private static final LocalDate CHECKIN = LocalDate.of(2027, 3, 1);

    @Test
    void addsTheNightsAndShowsTheDiscount() {
        BillDTO bill = calculate(BookingStatus.CHECKED_OUT, "0.00");

        assertEquals(2, bill.getNights());
        assertEquals(new BigDecimal("300.00"), bill.getSubtotal());
        assertEquals(bill.getTotalPaid(), bill.getSubtotal().subtract(bill.getDiscountAmount()));
        assertEquals(new BigDecimal("290.00"), bill.getNetBalance());
        assertFalse(bill.isCancelled());
    }

    @Test
    void theRefundIsTheRecordedAmount() {
        BillDTO bill = calculate(BookingStatus.CANCELLED, "100.00");

        assertEquals(new BigDecimal("100.00"), bill.getRefundAmount());
        assertEquals(new BigDecimal("190.00"), bill.getNetBalance());
        assertTrue(bill.isCancelled());
    }

    @Test
    void withoutStoredNightPricesTheSubtotalIsThePriceBeforeTheDiscount() {
        BillDTO bill = calculate(BookingStatus.CHECKED_OUT, "0.00", List.of());

        assertEquals(new BigDecimal("300.00"), bill.getSubtotal());
        assertEquals(new BigDecimal("290.00"), bill.getTotalPaid());
    }

    private BillDTO calculate(BookingStatus status, String refund) {
        return calculate(status, refund, List.of(night("120.00"), night("180.00")));
    }

    private BillDTO calculate(BookingStatus status, String refund, List<NightPriceDTO> nights) {
        return new BillCalculator().calculateBill(
                BookingDTO.builder().checkinDate(CHECKIN).checkoutDate(CHECKIN.plusDays(2)).status(status).build(), null, null,
                PaymentDTO.builder().totalPrice(new BigDecimal("290.00")).discountAmount(new BigDecimal("10.00"))
                        .refundAmount(new BigDecimal(refund)).build(),
                nights);
    }

    private NightPriceDTO night(String amount) {
        return NightPriceDTO.builder().amount(new BigDecimal(amount)).build();
    }

}
