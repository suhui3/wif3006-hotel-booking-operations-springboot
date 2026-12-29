package edu.sabanciuniv.hotelbookingapp.service;

import edu.sabanciuniv.hotelbookingapp.model.dto.LoyaltySummary;
import edu.sabanciuniv.hotelbookingapp.model.enums.LoyaltyTier;
import java.math.BigDecimal;

public interface LoyaltyService {
    LoyaltySummary getSummary(Long customerId);

    default LoyaltyTier getTier(Long customerId) {
        return getSummary(customerId).tier();
    }

    BigDecimal previewDiscount(Long customerId, long points, BigDecimal bookingTotal);

    // Call in the booking/payment transaction after successful simulated payment.
    BigDecimal redeem(Long customerId, Long bookingId, long points, BigDecimal bookingTotal);

    // Call in the cancellation transaction when the points should be restored.
    void returnPoints(Long bookingId);

    // Call after the checkout transaction commits. Pass the nights actually stayed.
    // Returns the points for the stay. A retry returns the same award without adding points.
    long awardForStay(Long customerId, Long bookingId, long nightsStayed);
}
