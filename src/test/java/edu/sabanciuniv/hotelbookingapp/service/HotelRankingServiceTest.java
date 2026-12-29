package edu.sabanciuniv.hotelbookingapp.service;

import edu.sabanciuniv.hotelbookingapp.model.dto.HotelAvailabilityDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.HotelReviewAggregateDTO;
import edu.sabanciuniv.hotelbookingapp.repository.ReviewRepository;
import edu.sabanciuniv.hotelbookingapp.service.impl.HotelRankingServiceImpl;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class HotelRankingServiceTest {

    @Test
    void calculatesTheWeightedScore() {
        HotelRankingService service = service(mock(ReviewRepository.class), 10, 3.0);

        double score = service.calculateWeightedScore(5.0, 10, 3.0);

        assertEquals(4.0, score);
    }

    @Test
    void aHotelWithNoReviewsUsesTheGlobalAverage() {
        HotelRankingService service = service(mock(ReviewRepository.class), 10, 3.5);

        assertEquals(3.5, service.calculateWeightedScore(5.0, 0, 3.5));
    }

    @Test
    void enrichesHotelsWithRatingAndReviewCount() {
        ReviewRepository repository = mock(ReviewRepository.class);
        when(repository.findHotelReviewAggregates()).thenReturn(List.of(
                aggregate(1L, 4.5, 12)));

        HotelRankingService service = service(repository, 10, 3.0);
        HotelAvailabilityDTO reviewed = hotel(1L, "Reviewed");
        HotelAvailabilityDTO unreviewed = hotel(2L, "Unreviewed");

        service.enrichWithReviewData(List.of(reviewed, unreviewed));

        assertEquals(4.5, reviewed.getAverageRating());
        assertEquals(12L, reviewed.getReviewCount());
        assertEquals(4.5, reviewed.getWeightedRecommendedScore());
        assertEquals(0L, unreviewed.getReviewCount());
        assertEquals(4.5, unreviewed.getWeightedRecommendedScore());
    }

    @Test
    void recommendedRankingKeepsFewReviewsFromOutrankingAnEstablishedHotel() {
        ReviewRepository repository = mock(ReviewRepository.class);
        when(repository.findHotelReviewAggregates()).thenReturn(List.of(
                aggregate(1L, 5.0, 1),
                aggregate(2L, 4.0, 100),
                aggregate(3L, 1.0, 100)));

        HotelRankingService service = service(repository, 10, 3.0);
        HotelAvailabilityDTO fewReviews = hotel(1L, "Few Reviews");
        fewReviews.setAverageRating(5.0);
        fewReviews.setReviewCount(1);
        HotelAvailabilityDTO established = hotel(2L, "Established");
        established.setAverageRating(4.0);
        established.setReviewCount(100);
        HotelAvailabilityDTO lowRated = hotel(3L, "Low Rated");
        lowRated.setAverageRating(1.0);
        lowRated.setReviewCount(100);

        List<HotelAvailabilityDTO> hotels = new ArrayList<>(List.of(fewReviews, lowRated, established));
        service.rankRecommended(hotels);

        assertEquals(List.of(2L, 1L, 3L),
                hotels.stream().map(HotelAvailabilityDTO::getId).toList());
    }

    @Test
    void recommendedRankingUsesStableTieBreakers() {
        ReviewRepository repository = mock(ReviewRepository.class);
        when(repository.findHotelReviewAggregates()).thenReturn(List.of(
                aggregate(1L, 4.0, 100),
                aggregate(2L, 4.0, 100)));

        HotelRankingService service = service(repository, 10, 3.0);
        HotelAvailabilityDTO second = hotel(2L, "Second");
        second.setAverageRating(4.0);
        second.setReviewCount(100);
        HotelAvailabilityDTO first = hotel(1L, "First");
        first.setAverageRating(4.0);
        first.setReviewCount(100);
        List<HotelAvailabilityDTO> hotels = new ArrayList<>(List.of(second, first));

        service.rankRecommended(hotels);

        assertEquals(List.of(1L, 2L), hotels.stream().map(HotelAvailabilityDTO::getId).toList());
    }

    @Test
    void invalidRankingConfigurationKeepsTheExistingOrder() {
        ReviewRepository repository = mock(ReviewRepository.class);
        HotelRankingService service = service(repository, 0, 3.0);
        HotelAvailabilityDTO first = hotel(1L, "First");
        HotelAvailabilityDTO second = hotel(2L, "Second");
        List<HotelAvailabilityDTO> hotels = new ArrayList<>(List.of(first, second));

        List<HotelAvailabilityDTO> ranked = service.rankRecommended(hotels);

        assertEquals(List.of(first, second), ranked);
    }

    @Test
    void rankingDoesNotChangeTheAvailableHotelSet() {
        ReviewRepository repository = mock(ReviewRepository.class);
        when(repository.findHotelReviewAggregates()).thenReturn(List.of(
                aggregate(1L, 5.0, 20),
                aggregate(2L, 3.0, 20)));

        HotelRankingService service = service(repository, 10, 3.0);
        HotelAvailabilityDTO first = hotel(1L, "First");
        first.setAverageRating(5.0);
        first.setReviewCount(20);
        HotelAvailabilityDTO second = hotel(2L, "Second");
        second.setAverageRating(3.0);
        second.setReviewCount(20);
        List<HotelAvailabilityDTO> hotels = new ArrayList<>(List.of(first, second));

        service.rankRecommended(hotels);

        assertEquals(2, hotels.size());
        assertTrue(hotels.contains(first));
        assertTrue(hotels.contains(second));
    }

    private HotelRankingService service(ReviewRepository repository, double threshold, double defaultAverage) {
        return new HotelRankingServiceImpl(repository, threshold, defaultAverage);
    }

    private HotelAvailabilityDTO hotel(Long id, String name) {
        return HotelAvailabilityDTO.builder()
                .id(id)
                .name(name)
                .reviewCount(0)
                .build();
    }

    private HotelReviewAggregateDTO aggregate(Long hotelId, double averageRating, long reviewCount) {
        return HotelReviewAggregateDTO.builder()
                .hotelId(hotelId)
                .averageRating(averageRating)
                .reviewCount(reviewCount)
                .build();
    }
}
