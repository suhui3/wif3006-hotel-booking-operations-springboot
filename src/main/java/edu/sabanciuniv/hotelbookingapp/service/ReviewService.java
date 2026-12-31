package edu.sabanciuniv.hotelbookingapp.service;

import edu.sabanciuniv.hotelbookingapp.model.dto.HotelReviewSummaryDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.ReviewDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.ReviewEligibilityDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.ReviewPageDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.ReviewSubmissionDTO;

public interface ReviewService {

    HotelReviewSummaryDTO getHotelReviewSummary(Long hotelId);

    /**
     * @param page the first page is 1. A page that does not exist gives the nearest one.
     */
    ReviewPageDTO getHotelReviews(Long hotelId, int page);

    ReviewEligibilityDTO getReviewEligibility(Long bookingId, Long customerId);

    ReviewDTO submitReview(Long bookingId, Long customerId, ReviewSubmissionDTO submission);
}
