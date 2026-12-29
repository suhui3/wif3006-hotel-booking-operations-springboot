package edu.sabanciuniv.hotelbookingapp.model.dto;

import edu.sabanciuniv.hotelbookingapp.model.enums.PaymentMethod;

import java.util.UUID;

/**
 * The answer of a payment gateway. The decline reason is null if the payment succeeded.
 */
public record PaymentResult(PaymentMethod method, String transactionId, String declineReason) {

    public static PaymentResult approved(PaymentMethod method) {
        return new PaymentResult(method, UUID.randomUUID().toString(), null);
    }

    public static PaymentResult declined(PaymentMethod method, String reason) {
        return new PaymentResult(method, UUID.randomUUID().toString(), reason);
    }

    public boolean isApproved() {
        return declineReason == null;
    }

}
