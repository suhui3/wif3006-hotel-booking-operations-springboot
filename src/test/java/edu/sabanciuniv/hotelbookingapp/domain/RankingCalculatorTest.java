package edu.sabanciuniv.hotelbookingapp.domain;

import edu.sabanciuniv.hotelbookingapp.model.dto.HotelAvailabilityDTO;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RankingCalculatorTest {

    private final RankingCalculator calculator = new RankingCalculator(10, 4.0);

    @Test
    void oneFiveStarReviewStaysCloseToTheGlobalAverage() {
        assertEquals(4.09, calculator.weightedScore(5.0, 1), 0.005);
    }

    @Test
    void manyReviewsStayCloseToTheHotelsOwnAverage() {
        assertEquals(4.76, calculator.weightedScore(4.8, 200), 0.005);
    }

    @Test
    void hotelWithNoReviewsGetsTheGlobalAverage() {
        assertEquals(4.0, calculator.weightedScore(null, 0));
    }

    @Test
    void oneFiveStarReviewDoesNotOutrankManyGoodReviews() {
        assertEquals(List.of("Established", "New", "Unreviewed"), ranked(
                hotel(1L, "New", 5.0, 1),
                hotel(2L, "Unreviewed", null, 0),
                hotel(3L, "Established", 4.8, 200)));
    }

    @Test
    void equalScoresAreOrderedByAverageThenCountThenName() {
        // Every hotel scores exactly 4.0
        assertEquals(List.of("Most reviews", "Alpha", "beta", "Unreviewed"), ranked(
                hotel(1L, "Unreviewed", null, 0),
                hotel(2L, "beta", 4.0, 7),
                hotel(3L, "Alpha", 4.0, 7),
                hotel(4L, "Most reviews", 4.0, 13)));
    }

    @Test
    void invalidSettingsGiveNoScore() {
        assertTrue(calculator.hasValidConfiguration());
        for (RankingCalculator invalid : List.of(
                new RankingCalculator(0, 4.0),
                new RankingCalculator(-5, 4.0),
                new RankingCalculator(Double.NaN, 4.0),
                new RankingCalculator(10, 0),
                new RankingCalculator(10, 5.1),
                new RankingCalculator(10, Double.NaN))) {
            assertFalse(invalid.hasValidConfiguration());
            assertThrows(IllegalStateException.class, () -> invalid.weightedScore(4.0, 5));
        }
    }

    private List<String> ranked(HotelAvailabilityDTO... hotels) {
        return Stream.of(hotels).sorted(RankingCalculator.RECOMMENDED_ORDER).map(HotelAvailabilityDTO::getName).toList();
    }

    private HotelAvailabilityDTO hotel(Long id, String name, Double averageRating, long reviewCount) {
        return HotelAvailabilityDTO.builder()
                .id(id)
                .name(name)
                .averageRating(averageRating)
                .reviewCount(reviewCount)
                .weightedRecommendedScore(calculator.weightedScore(averageRating, reviewCount))
                .build();
    }

}
