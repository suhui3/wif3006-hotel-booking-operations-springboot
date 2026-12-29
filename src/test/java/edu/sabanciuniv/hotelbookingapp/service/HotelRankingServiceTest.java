package edu.sabanciuniv.hotelbookingapp.service;

import edu.sabanciuniv.hotelbookingapp.model.dto.HotelAvailabilityDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.HotelReviewAggregateDTO;
import edu.sabanciuniv.hotelbookingapp.repository.ReviewRepository;
import edu.sabanciuniv.hotelbookingapp.service.impl.HotelRankingServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class HotelRankingServiceTest {

    private final ReviewRepository repository = mock(ReviewRepository.class);
    private final HotelAvailabilityDTO fewReviews = hotel(1L, "Few Reviews");
    private final HotelAvailabilityDTO unreviewed = hotel(2L, "Unreviewed");
    private final HotelAvailabilityDTO established = hotel(3L, "Established");
    private final List<HotelAvailabilityDTO> hotels = new ArrayList<>(List.of(fewReviews, unreviewed, established));

    @Test
    void enrichesHotelsWithRatingCountAndScore() {
        reviewsExist();

        service(10).enrichWithReviewData(hotels);

        assertEquals(4.8, established.getAverageRating());
        assertEquals(200, established.getReviewCount());
        assertEquals(4.76, established.getWeightedRecommendedScore(), 0.005);
        assertNull(unreviewed.getAverageRating());
        assertEquals(0, unreviewed.getReviewCount());
        assertEquals(4.0, unreviewed.getWeightedRecommendedScore());
    }

    @Test
    void ranksAllHotelsByTheirScore() {
        reviewsExist();

        enrichAndRank(service(10));

        assertEquals(List.of(established, fewReviews, unreviewed), hotels);
    }

    @Test
    void invalidSettingsKeepTheRatingsAndTheOrderWithoutAScore() {
        reviewsExist();

        enrichAndRank(service(-5));

        assertEquals(List.of(fewReviews, unreviewed, established), hotels);
        assertEquals(4.8, established.getAverageRating());
        hotels.forEach(hotel -> assertNull(hotel.getWeightedRecommendedScore()));
    }

    @Test
    void reviewsThatCannotBeLoadedKeepTheHotelsAndTheOrder() {
        when(repository.findHotelReviewAggregates()).thenThrow(new DataAccessResourceFailureException("No connection"));

        enrichAndRank(service(10));

        assertEquals(List.of(fewReviews, unreviewed, established), hotels);
        hotels.forEach(hotel -> assertNull(hotel.getWeightedRecommendedScore()));
    }

    private void enrichAndRank(HotelRankingService service) {
        service.enrichWithReviewData(hotels);
        service.rankRecommended(hotels);
    }

    private void reviewsExist() {
        when(repository.findHotelReviewAggregates()).thenReturn(List.of(
                new HotelReviewAggregateDTO(1L, 5.0, 1L),
                new HotelReviewAggregateDTO(3L, 4.8, 200L)));
    }

    private HotelRankingService service(double confidenceThreshold) {
        return new HotelRankingServiceImpl(repository, confidenceThreshold, 4.0);
    }

    private HotelAvailabilityDTO hotel(Long id, String name) {
        return HotelAvailabilityDTO.builder().id(id).name(name).build();
    }

}
