package edu.sabanciuniv.hotelbookingapp.service.impl;

import edu.sabanciuniv.hotelbookingapp.domain.RankingCalculator;
import edu.sabanciuniv.hotelbookingapp.model.dto.HotelAvailabilityDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.HotelReviewAggregateDTO;
import edu.sabanciuniv.hotelbookingapp.repository.ReviewRepository;
import edu.sabanciuniv.hotelbookingapp.service.HotelRankingService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Slf4j
public class HotelRankingServiceImpl implements HotelRankingService {

    private final ReviewRepository reviewRepository;
    private final RankingCalculator rankingCalculator;

    public HotelRankingServiceImpl(
            ReviewRepository reviewRepository,
            @Value("${hotel.ranking.confidence-threshold:10}") double confidenceThreshold,
            @Value("${hotel.ranking.global-average:4.0}") double globalAverageRating) {
        this.reviewRepository = reviewRepository;
        this.rankingCalculator = new RankingCalculator(confidenceThreshold, globalAverageRating);
    }

    @Override
    public void enrichWithReviewData(List<HotelAvailabilityDTO> hotels) {
        if (hotels.isEmpty()) {
            return;
        }

        Map<Long, HotelReviewAggregateDTO> aggregates;
        try {
            aggregates = reviewRepository.findHotelReviewAggregates().stream()
                    .collect(Collectors.toMap(HotelReviewAggregateDTO::getHotelId, Function.identity()));
        } catch (RuntimeException e) {
            // Customers can still search and book without the reviews
            log.error("Could not load the hotel reviews; showing the hotels without them", e);
            return;
        }

        boolean canScore = rankingCalculator.hasValidConfiguration();
        if (!canScore) {
            log.error("The hotel.ranking settings are not valid; hotels get no recommended score");
        }

        for (HotelAvailabilityDTO hotel : hotels) {
            HotelReviewAggregateDTO aggregate = aggregates.get(hotel.getId());
            if (aggregate != null) {
                hotel.setAverageRating(aggregate.getAverageRating());
                hotel.setReviewCount(aggregate.getReviewCount());
            }
            if (canScore) {
                hotel.setWeightedRecommendedScore(
                        rankingCalculator.weightedScore(hotel.getAverageRating(), hotel.getReviewCount()));
            }
        }
    }

    @Override
    public void rankRecommended(List<HotelAvailabilityDTO> hotels) {
        if (hotels.stream().anyMatch(hotel -> hotel.getWeightedRecommendedScore() == null)) {
            log.warn("Recommended ranking is not available; keeping the existing search order");
            return;
        }
        hotels.sort(RankingCalculator.RECOMMENDED_ORDER);
    }

    @Override
    public boolean hasValidConfiguration() {
        return rankingCalculator.hasValidConfiguration();
    }

}
