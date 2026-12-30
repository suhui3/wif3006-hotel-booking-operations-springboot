package edu.sabanciuniv.hotelbookingapp.service.impl;

import edu.sabanciuniv.hotelbookingapp.model.Customer;
import edu.sabanciuniv.hotelbookingapp.model.Booking;
import edu.sabanciuniv.hotelbookingapp.model.Review;
import edu.sabanciuniv.hotelbookingapp.model.User;
import edu.sabanciuniv.hotelbookingapp.model.dto.HotelReviewSummaryDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.ReviewDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.ReviewEligibilityDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.ReviewSubmissionDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;
import edu.sabanciuniv.hotelbookingapp.repository.BookingRepository;
import edu.sabanciuniv.hotelbookingapp.repository.ReviewRepository;
import edu.sabanciuniv.hotelbookingapp.service.ReviewService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class ReviewServiceImpl implements ReviewService {

    private final ReviewRepository reviewRepository;
    private final BookingRepository bookingRepository;

    private static final int REVIEW_PERIOD_DAYS = 30;

    @Override
    @Transactional(readOnly = true)
    public HotelReviewSummaryDTO getHotelReviewSummary(Long hotelId) {
        List<Review> reviews = reviewRepository.findByHotelIdOrderByCreatedAtDesc(hotelId);
        List<Review> validReviews = reviews.stream()
                .filter(review -> {
                    boolean valid = isValidReview(review);
                    if (!valid) {
                        log.warn("Ignoring invalid review {} for hotel {}", review == null ? null : review.getId(), hotelId);
                    }
                    return valid;
                })
                .toList();

        double averageRating = validReviews.stream()
                .mapToInt(Review::getRating)
                .average()
                .orElse(0.0);

        return HotelReviewSummaryDTO.builder()
                .averageRating(averageRating)
                .reviewCount(validReviews.size())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReviewDTO> getHotelReviews(Long hotelId) {
        return reviewRepository.findByHotelIdOrderByCreatedAtDesc(hotelId).stream()
                .filter(review -> {
                    boolean valid = isValidReview(review);
                    if (!valid) {
                        log.warn("Ignoring invalid review {} for hotel {}",
                                review == null ? null : review.getId(), hotelId);
                    }
                    return valid;
                })
                .map(this::mapToDto)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ReviewEligibilityDTO getReviewEligibility(Long bookingId, Long customerId) {
        Booking booking = findOwnedBooking(bookingId, customerId);
        Review existingReview = reviewRepository.findByBookingId(bookingId).orElse(null);

        if (existingReview != null) {
            if (!isValidReview(existingReview)) {
                log.warn("Ignoring invalid existing review {} for booking {}", existingReview.getId(), bookingId);
                existingReview = null;
            }
        }

        if (existingReview != null) {
            return ReviewEligibilityDTO.builder()
                    .eligible(false)
                    .alreadyReviewed(true)
                    .existingReview(mapToDto(existingReview))
                    .message("You have already reviewed this stay.")
                    .build();
        }

        if (booking.getStatus() != BookingStatus.CHECKED_OUT) {
            return ReviewEligibilityDTO.builder()
                    .eligible(false)
                    .alreadyReviewed(false)
                    .message("Reviews can be submitted after the booking has been checked out.")
                    .build();
        }

        LocalDate lastEligibleDate = reviewLastEligibleDate(booking);
        if (LocalDate.now().isAfter(lastEligibleDate)) {
            return ReviewEligibilityDTO.builder()
                    .eligible(false)
                    .alreadyReviewed(false)
                    .message("The 30-day review period for this stay has ended.")
                    .build();
        }

        return ReviewEligibilityDTO.builder()
                .eligible(true)
                .alreadyReviewed(false)
                .build();
    }

    @Override
    @Transactional
    public ReviewDTO submitReview(Long bookingId, Long customerId, ReviewSubmissionDTO submission) {
        if (submission == null) {
            throw new IllegalArgumentException("Review details are required.");
        }
        if (submission.getRating() == null
                || submission.getRating() < 1
                || submission.getRating() > 5) {
            throw new IllegalArgumentException("Rating must be between 1 and 5.");
        }
        if (submission.getComment() == null || submission.getComment().isBlank()) {
            throw new IllegalArgumentException("Review text cannot be empty.");
        }
        if (submission.getComment().length() > 2000) {
            throw new IllegalArgumentException("Review text cannot exceed 2000 characters.");
        }

        Booking booking = findOwnedBooking(bookingId, customerId);
        if (booking.getStatus() != BookingStatus.CHECKED_OUT) {
            throw new IllegalStateException("Reviews can be submitted only after check-out.");
        }
        if (LocalDate.now().isAfter(reviewLastEligibleDate(booking))) {
            throw new IllegalStateException("The 30-day review period for this stay has ended.");
        }
        if (reviewRepository.existsByBookingId(bookingId)) {
            throw new IllegalStateException("A review has already been submitted for this booking.");
        }

        Review review = Review.builder()
                .booking(booking)
                .customer(booking.getCustomer())
                .hotel(booking.getHotel())
                .rating(submission.getRating())
                .comment(submission.getComment().trim())
                .build();
        Review savedReview = reviewRepository.saveAndFlush(review);
        return mapToDto(savedReview);
    }

    private Booking findOwnedBooking(Long bookingId, Long customerId) {
        return bookingRepository.findBookingByIdAndCustomerId(bookingId, customerId)
                .orElseThrow(() -> new jakarta.persistence.EntityNotFoundException(
                        "Booking not found or does not belong to the customer."));
    }

    private LocalDate reviewLastEligibleDate(Booking booking) {
        LocalDateTime checkedOutAt = booking.getCheckedOutAt();
        LocalDate checkoutDate = checkedOutAt == null
                ? booking.getCheckoutDate()
                : checkedOutAt.toLocalDate();
        return checkoutDate.plusDays(REVIEW_PERIOD_DAYS);
    }

    private boolean isValidReview(Review review) {
        if (review == null
                || review.getRating() < 1
                || review.getRating() > 5
                || review.getComment() == null
                || review.getComment().isBlank()
                || review.getComment().length() > 2000
                || review.getCreatedAt() == null) {
            return false;
        }

        Customer customer = review.getCustomer();
        if (customer == null || customer.getUser() == null) {
            return false;
        }

        User user = customer.getUser();
        return user.getName() != null
                && !user.getName().isBlank()
                && user.getLastName() != null
                && !user.getLastName().isBlank();
    }

    private ReviewDTO mapToDto(Review review) {
        User user = review.getCustomer().getUser();
        String reviewerName = (user.getName().trim() + " " + user.getLastName().trim()).trim();

        return ReviewDTO.builder()
                .id(review.getId())
                .rating(review.getRating())
                .comment(review.getComment())
                .reviewerName(reviewerName)
                .createdAt(review.getCreatedAt())
                .build();
    }
}
