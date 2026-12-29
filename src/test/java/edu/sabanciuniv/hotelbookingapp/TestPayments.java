package edu.sabanciuniv.hotelbookingapp;

import edu.sabanciuniv.hotelbookingapp.model.dto.PaymentDetailsDTO;

/**
 * Payment details for tests that need a paid booking.
 */
public final class TestPayments {

    private TestPayments() {
    }

    public static PaymentDetailsDTO card() {
        return PaymentDetailsDTO.builder().cardholderName("Test User").cardNumber("4111111111111111")
                .expirationDate("12/40").cvc("123").build();
    }

}
