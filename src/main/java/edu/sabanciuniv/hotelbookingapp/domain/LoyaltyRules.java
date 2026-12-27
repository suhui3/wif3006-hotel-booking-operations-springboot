package edu.sabanciuniv.hotelbookingapp.domain;

import edu.sabanciuniv.hotelbookingapp.exception.InvalidRedemptionException;
import edu.sabanciuniv.hotelbookingapp.model.enums.LoyaltyTier;
import java.math.BigDecimal;
import java.math.RoundingMode;

public final class LoyaltyRules {
    public static final int REDEMPTION_INCREMENT = 100;
    private static final BigDecimal DISCOUNT_PER_INCREMENT = new BigDecimal("5.00");
    private static final BigDecimal MAX_DISCOUNT_RATE = new BigDecimal("0.20");

    private LoyaltyRules() {
    }

    public static long pointsForStay(long nightsStayed) {
        if (nightsStayed < 0) {
            throw new IllegalArgumentException("Actual nights stayed cannot be negative.");
        }
        return Math.multiplyExact(nightsStayed, 100);
    }

    public static LoyaltyTier tierFor(long lifetimePoints) {
        if (lifetimePoints >= 1000) {
            return LoyaltyTier.GOLD;
        }
        return lifetimePoints >= 500 ? LoyaltyTier.SILVER : LoyaltyTier.STANDARD;
    }

    public static long maxRedeemablePoints(long balance, BigDecimal bookingTotal) {
        BigDecimal allowedIncrements = cap(bookingTotal).divide(DISCOUNT_PER_INCREMENT, 0, RoundingMode.DOWN);
        long increments = allowedIncrements.min(BigDecimal.valueOf(balance / REDEMPTION_INCREMENT)).longValueExact();
        return increments * REDEMPTION_INCREMENT;
    }

    public static BigDecimal discountFor(long balance, long points, BigDecimal bookingTotal) {
        if (points < 0 || points % REDEMPTION_INCREMENT != 0) {
            throw new InvalidRedemptionException("Choose points in increments of 100.");
        }
        if (points > balance) {
            throw new InvalidRedemptionException("You do not have enough loyalty points.");
        }
        BigDecimal discount = DISCOUNT_PER_INCREMENT.multiply(BigDecimal.valueOf(points / REDEMPTION_INCREMENT));
        if (discount.compareTo(cap(bookingTotal)) > 0) {
            throw new InvalidRedemptionException("The loyalty discount cannot exceed 20% of the booking total.");
        }
        return discount;
    }

    private static BigDecimal cap(BigDecimal bookingTotal) {
        if (bookingTotal == null || bookingTotal.signum() < 0) {
            throw new IllegalArgumentException("A valid booking total is required.");
        }
        return bookingTotal.multiply(MAX_DISCOUNT_RATE);
    }
}
