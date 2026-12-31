package edu.sabanciuniv.hotelbookingapp.service.impl;

import edu.sabanciuniv.hotelbookingapp.domain.ReviewEligibility;
import edu.sabanciuniv.hotelbookingapp.model.Booking;
import edu.sabanciuniv.hotelbookingapp.model.Customer;
import edu.sabanciuniv.hotelbookingapp.model.Hotel;
import edu.sabanciuniv.hotelbookingapp.model.Review;
import edu.sabanciuniv.hotelbookingapp.model.User;
import edu.sabanciuniv.hotelbookingapp.model.dto.BookingDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.HotelReviewSummaryDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.ReviewDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.ReviewEligibilityDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.ReviewPageDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.ReviewSubmissionDTO;
import edu.sabanciuniv.hotelbookingapp.repository.ReviewRepository;
import edu.sabanciuniv.hotelbookingapp.service.BookingService;
import edu.sabanciuniv.hotelbookingapp.service.ReviewService;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

@Service
@RequiredArgsConstructor
@Slf4j
public class ReviewServiceImpl implements ReviewService {

    private static final int REVIEWS_PER_PAGE = 5;

    private final ReviewRepository reviewRepository;
    private final BookingService bookingService;
    private final EntityManager entityManager;

    private final ReviewEligibility reviewEligibility = new ReviewEligibility();

    @Override
    @Transactional(readOnly = true)
    public HotelReviewSummaryDTO getHotelReviewSummary(Long hotelId) {
        return reviewRepository.findHotelReviewAggregate(hotelId)
                .map(aggregate -> HotelReviewSummaryDTO.builder()
                        .averageRating(aggregate.getAverageRating())
                        .reviewCount(aggregate.getReviewCount())
                        .build())
                .orElseGet(HotelReviewSummaryDTO::new);
    }

    @Override
    @Transactional(readOnly = true)
    public ReviewPageDTO getHotelReviews(Long hotelId, int page) {
        Page<Review> reviews = findPage(hotelId, Math.max(page, 1));
        if (reviews.isEmpty() && reviews.getTotalPages() > 0) {
            reviews = findPage(hotelId, reviews.getTotalPages());
        }
        return ReviewPageDTO.builder()
                .reviews(reviews.stream()
                        .filter(review -> {
                            boolean valid = isValidReview(review);
                            if (!valid) {
                                log.warn("Ignoring invalid review {} for hotel {}", review.getId(), hotelId);
                            }
                            return valid;
                        })
                        .map(this::mapToDto)
                        .toList())
                .page(reviews.getNumber() + 1)
                .totalPages(reviews.getTotalPages())
                .build();
    }

    private Page<Review> findPage(Long hotelId, int page) {
        return reviewRepository.findByHotelIdOrderByCreatedAtDescIdDesc(hotelId, PageRequest.of(page - 1, REVIEWS_PER_PAGE));
    }

    @Override
    @Transactional(readOnly = true)
    public ReviewEligibilityDTO getReviewEligibility(Long bookingId, Long customerId) {
        BookingDTO booking = bookingService.findBookingByIdAndCustomerId(bookingId, customerId);
        Review existingReview = reviewRepository.findByBookingId(bookingId).orElse(null);
        String problem = findProblem(booking, existingReview != null);

        return ReviewEligibilityDTO.builder()
                .eligible(problem == null)
                .alreadyReviewed(existingReview != null)
                .existingReview(isValidReview(existingReview) ? mapToDto(existingReview) : null)
                .message(problem)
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

        BookingDTO booking = bookingService.findBookingByIdAndCustomerId(bookingId, customerId);
        String problem = findProblem(booking, reviewRepository.existsByBookingId(bookingId));
        if (problem != null) {
            throw new IllegalStateException(problem);
        }

        Review review = Review.builder()
                .booking(entityManager.getReference(Booking.class, bookingId))
                .customer(entityManager.getReference(Customer.class, booking.getCustomerId()))
                .hotel(entityManager.getReference(Hotel.class, booking.getHotelId()))
                .rating(submission.getRating())
                .comment(submission.getComment().trim())
                .build();
        return mapToDto(reviewRepository.saveAndFlush(review));
    }

    private String findProblem(BookingDTO booking, boolean alreadyReviewed) {
        return reviewEligibility.findProblem(booking.getStatus(), booking.getCheckoutDate(), booking.getCheckedOutAt(),
                alreadyReviewed, LocalDate.now());
    }

    // A review without text is valid: its rating is still shown (UC-22 A6.1)
    private boolean isValidReview(Review review) {
        if (review == null
                || review.getRating() < 1
                || review.getRating() > 5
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
