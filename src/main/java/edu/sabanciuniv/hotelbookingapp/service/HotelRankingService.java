package edu.sabanciuniv.hotelbookingapp.service;

import edu.sabanciuniv.hotelbookingapp.model.dto.HotelAvailabilityDTO;

import java.util.List;

public interface HotelRankingService {

    void enrichWithReviewData(List<HotelAvailabilityDTO> hotels);

    List<HotelAvailabilityDTO> rankRecommended(List<HotelAvailabilityDTO> hotels);

    double calculateWeightedScore(double averageRating, long reviewCount, double globalAverageRating);
}
