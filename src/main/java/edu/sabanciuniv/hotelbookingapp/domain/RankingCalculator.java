package edu.sabanciuniv.hotelbookingapp.domain;

import edu.sabanciuniv.hotelbookingapp.model.dto.HotelAvailabilityDTO;

import java.util.Comparator;

/**
 * The Recommended ranking (UC-25). Plain Java, so the same class can be used in the OSGi version.
 * <p>
 * Weighted score = v / (v + m) x R + m / (v + m) x C, where R is the hotel's average rating, v its number of reviews,
 * C the global average rating and m the confidence threshold. A hotel with few reviews stays close to C, so one 5-star
 * review does not beat 200 reviews averaging 4.8.
 */
public class RankingCalculator {

    /**
     * Highest score first. Equal scores are ordered by average rating, review count and name. The id keeps the order
     * the same on every search.
     */
    public static final Comparator<HotelAvailabilityDTO> RECOMMENDED_ORDER = Comparator
            .comparing(HotelAvailabilityDTO::getWeightedRecommendedScore, Comparator.reverseOrder())
            .thenComparing(HotelAvailabilityDTO::getAverageRating, Comparator.nullsLast(Comparator.reverseOrder()))
            .thenComparing(HotelAvailabilityDTO::getReviewCount, Comparator.reverseOrder())
            .thenComparing(HotelAvailabilityDTO::getName, String.CASE_INSENSITIVE_ORDER)
            .thenComparing(HotelAvailabilityDTO::getId);

    private final double confidenceThreshold;
    private final double globalAverageRating;

    public RankingCalculator(double confidenceThreshold, double globalAverageRating) {
        this.confidenceThreshold = confidenceThreshold;
        this.globalAverageRating = globalAverageRating;
    }

    public boolean hasValidConfiguration() {
        return Double.isFinite(confidenceThreshold) && confidenceThreshold > 0
                && globalAverageRating >= 1 && globalAverageRating <= 5;
    }

    /**
     * A hotel with no reviews has no average rating and gets the global average.
     */
    public double weightedScore(Double averageRating, long reviewCount) {
        if (!hasValidConfiguration()) {
            throw new IllegalStateException("The ranking settings are not valid");
        }
        if (averageRating == null || reviewCount == 0) {
            return globalAverageRating;
        }
        // The same formula with one division, so that rounding does not separate hotels with equal scores
        return (reviewCount * averageRating + confidenceThreshold * globalAverageRating)
                / (reviewCount + confidenceThreshold);
    }

}
