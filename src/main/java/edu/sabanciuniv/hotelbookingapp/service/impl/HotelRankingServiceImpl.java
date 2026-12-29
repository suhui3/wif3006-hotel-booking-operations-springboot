package edu.sabanciuniv.hotelbookingapp.service.impl;

import edu.sabanciuniv.hotelbookingapp.model.dto.HotelAvailabilityDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.HotelReviewAggregateDTO;
import edu.sabanciuniv.hotelbookingapp.repository.ReviewRepository;
import edu.sabanciuniv.hotelbookingapp.service.HotelRankingService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@Slf4j
public class HotelRankingServiceImpl implements HotelRankingService {

    private final ReviewRepository reviewRepository;
    private final double confidenceThreshold;
    private final double defaultGlobalAverageRating;

    public HotelRankingServiceImpl(
            ReviewRepository reviewRepository,
            @Value("${hotel.ranking.confidence-threshold:10}") double confidenceThreshold,
            @Value("${hotel.ranking.default-global-average:3.0}") double defaultGlobalAverageRating) {
        this.reviewRepository = reviewRepository;
        this.confidenceThreshold = confidenceThreshold;
        this.defaultGlobalAverageRating = defaultGlobalAverageRating;
    }

    @Override
    public void enrichWithReviewData(List<HotelAvailabilityDTO> hotels) {
        if (hotels.isEmpty()) {
            return;
        }

        List<HotelReviewAggregateDTO> aggregates = reviewRepository.findHotelReviewAggregates();
        Map<Long, HotelReviewAggregateDTO> aggregateByHotelId = new HashMap<>();
        aggregates.forEach(aggregate -> aggregateByHotelId.put(aggregate.getHotelId(), aggregate));

        double globalAverageRating = globalAverageRating(aggregates);
        for (HotelAvailabilityDTO hotel : hotels) {
            HotelReviewAggregateDTO aggregate = aggregateByHotelId.get(hotel.getId());
            long reviewCount = aggregate == null ? 0 : aggregate.getReviewCount();
            Double averageRating = aggregate == null ? null : aggregate.getAverageRating();

            hotel.setReviewCount(reviewCount);
            hotel.setAverageRating(averageRating);
            hotel.setWeightedRecommendedScore(calculateWeightedScore(
                    averageRating == null ? globalAverageRating : averageRating,
                    reviewCount,
                    globalAverageRating));
        }
    }

    @Override
    public List<HotelAvailabilityDTO> rankRecommended(List<HotelAvailabilityDTO> hotels) {
        if (!hasValidConfiguration()) {
            log.error("Invalid recommended-ranking configuration; returning the existing search order");
            return new ArrayList<>(hotels);
        }

        List<HotelReviewAggregateDTO> aggregates = reviewRepository.findHotelReviewAggregates();
        double globalAverageRating = globalAverageRating(aggregates);

        for (HotelAvailabilityDTO hotel : hotels) {
            double averageRating = hotel.getAverageRating() == null
                    ? globalAverageRating
                    : hotel.getAverageRating();
            hotel.setWeightedRecommendedScore(calculateWeightedScore(
                    averageRating,
                    hotel.getReviewCount(),
                    globalAverageRating));
        }

        hotels.sort(Comparator
                .comparing(HotelAvailabilityDTO::getWeightedRecommendedScore,
                        Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(HotelAvailabilityDTO::getAverageRating,
                        Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(HotelAvailabilityDTO::getReviewCount,
                        Comparator.reverseOrder())
                .thenComparing(HotelAvailabilityDTO::getName,
                        Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))
                .thenComparing(HotelAvailabilityDTO::getId,
                        Comparator.nullsLast(Comparator.naturalOrder())));
        return hotels;
    }

    @Override
    public double calculateWeightedScore(double averageRating, long reviewCount, double globalAverageRating) {
        if (reviewCount == 0) {
            return globalAverageRating;
        }
        return ((double) reviewCount / (reviewCount + confidenceThreshold)) * averageRating
                + (confidenceThreshold / (reviewCount + confidenceThreshold)) * globalAverageRating;
    }

    private double globalAverageRating(List<HotelReviewAggregateDTO> aggregates) {
        double average = aggregates.stream()
                .filter(aggregate -> aggregate.getAverageRating() != null)
                .mapToDouble(HotelReviewAggregateDTO::getAverageRating)
                .average()
                .orElse(defaultGlobalAverageRating);
        return isUsableRating(average) ? average : defaultGlobalAverageRating;
    }

    private boolean hasValidConfiguration() {
        return isFinite(confidenceThreshold)
                && confidenceThreshold > 0
                && isUsableRating(defaultGlobalAverageRating);
    }

    private boolean isUsableRating(double rating) {
        return isFinite(rating) && rating >= 1 && rating <= 5;
    }

    private boolean isFinite(double value) {
        return !Double.isNaN(value) && !Double.isInfinite(value);
    }
}
