package edu.sabanciuniv.hotelbookingapp.service;

import edu.sabanciuniv.hotelbookingapp.model.dto.HotelReviewSummaryDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.ReviewDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.ReviewEligibilityDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.ReviewSubmissionDTO;

import java.util.List;

public interface ReviewService {

    HotelReviewSummaryDTO getHotelReviewSummary(Long hotelId);

    List<ReviewDTO> getHotelReviews(Long hotelId);

    ReviewEligibilityDTO getReviewEligibility(Long bookingId, Long customerId);

    ReviewDTO submitReview(Long bookingId, Long customerId, ReviewSubmissionDTO submission);
}
